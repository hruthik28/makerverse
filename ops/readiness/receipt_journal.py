"""Local, operator-owned atomic receipt journal. Never operates on hosted systems."""
from contextlib import closing
import hashlib
import json
import sqlite3
import time


def canonical(value):
    return json.dumps(value, sort_keys=True, separators=(",", ":"), ensure_ascii=False,
                      allow_nan=False).encode("utf-8")


def hash_bytes(data):
    return hashlib.sha256(data).hexdigest()


def read_chain(db):
    previous, entries = "0" * 64, []
    for sequence, parent, payload, digest in db.execute(
            "SELECT sequence, parent, payload, digest FROM journal ORDER BY sequence"):
        if sequence != len(entries) + 1 or parent != previous:
            raise ValueError("Receipt journal sequence or parent mismatch")
        value = json.loads(payload)
        if canonical(value).decode("utf-8") != payload or hash_bytes(
                canonical([sequence, parent, value])) != digest:
            raise ValueError("Receipt journal integrity mismatch")
        entries.append(value)
        previous = digest
    expected = [tuple(row) for entry in entries for row in entry["receipts"]]
    actual = list(db.execute("SELECT id_hash, record_hash, nonce_hash FROM receipts"))
    if sorted(expected) != sorted(actual):
        raise ValueError("Receipt index differs from journal")
    return previous, entries


def append_receipt(database, receipts, transitions, context, deadline_ns, expected_head):
    """Commit all receipt IDs, nonces, transitions and clock watermark together."""
    with closing(sqlite3.connect(database, timeout=15)) as db, db:
        db.execute("BEGIN IMMEDIATE")
        db.execute("CREATE TABLE IF NOT EXISTS receipts (id_hash TEXT PRIMARY KEY, "
                   "record_hash TEXT UNIQUE NOT NULL, nonce_hash TEXT UNIQUE NOT NULL)")
        db.execute("CREATE TABLE IF NOT EXISTS journal (sequence INTEGER PRIMARY KEY, "
                   "parent TEXT NOT NULL, payload TEXT NOT NULL, digest TEXT UNIQUE NOT NULL)")
        parent, history = read_chain(db)
        if parent != expected_head:
            raise ValueError("Receipt journal differs from independently retained checkpoint")
        if not history and db.execute("SELECT count(*) FROM receipts").fetchone()[0]:
            raise ValueError("Legacy receipt store requires independent reconciliation")
        if history and context["earliestUtc"] < history[-1]["context"]["earliestUtc"]:
            raise ValueError("Trusted clock moved backwards")
        # A previously recorded gate cannot be overwritten using a stale baseline.
        def gate_key(ctx, gate):
            return tuple(ctx[k] for k in ("registrySha256", "sourceIdentity", "sourceCommit", "environmentId", "imageDigest")) + (gate,)
        states = {}
        for entry in history:
            for transition in entry["transitions"]:
                if transition.get("transitionType", "RECEIPT") != "RECEIPT":
                    continue
                states[gate_key(entry["context"], transition["gate"])] = transition["receiptIdentity"]
        for key, receipt in states.items():
            if key[:-1] == gate_key(context, key[-1])[:-1] and context.get("baselineReceipts", {}).get(key[-1]) != receipt:
                raise ValueError("Baseline omits or replaces a journaled gate")
        for transition in transitions:
            if transition.get("transitionType", "RECEIPT") != "RECEIPT":
                continue
            key = gate_key(context, transition["gate"])
            if key in states and states[key] != transition["priorReceiptIdentity"]:
                raise ValueError("Stale gate baseline")
        try:
            db.executemany("INSERT INTO receipts VALUES (?, ?, ?)", receipts)
        except sqlite3.IntegrityError as error:
            raise ValueError("Replayed authority record or signer nonce") from error
        payload = {"schemaVersion": 1, "context": context, "receipts": receipts,
                   "transitions": transitions}
        sequence = len(history) + 1
        digest = hash_bytes(canonical([sequence, parent, payload]))
        db.execute("INSERT INTO journal VALUES (?, ?, ?, ?)",
                   (sequence, parent, canonical(payload).decode("utf-8"), digest))
        if time.monotonic_ns() > deadline_ns:
            raise ValueError("Trusted time challenge expired before commit")
        return {"sequence": sequence, "sha256": digest, "previousSha256": parent}


def known_receipts(database):
    from pathlib import Path
    if not Path(database).is_file():
        return set()
    with closing(sqlite3.connect(Path(database).resolve().as_uri() + "?mode=ro",
                                 uri=True, timeout=15)) as db:
        # Opening an old receipt-only store must not silently establish history.
        _, history = read_chain(db)
        return {(a, b) for entry in history for a, b, _ in entry["receipts"]}


if __name__ == "__main__":
    import argparse
    from pathlib import Path
    parser = argparse.ArgumentParser(description="Read and verify a protected local receipt journal")
    parser.add_argument("--database", required=True)
    args = parser.parse_args()
    uri = Path(args.database).resolve().as_uri() + "?mode=ro"
    with closing(sqlite3.connect(uri, uri=True)) as db:
        head, entries = read_chain(db)
    print(json.dumps({"headSha256": head, "entries": entries}, indent=2, sort_keys=True))
