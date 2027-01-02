"""Compare two recorded gate evaluations by ID without changing either record."""
import argparse
import hashlib
import json
from pathlib import Path

from evaluate import STATES


def index_gates(report):
    gates = report.get('gates')
    if not isinstance(gates, list) or len(gates) != 43:
        raise ValueError('Expected exactly 43 gates')
    result = {}
    for gate in gates:
        if (not isinstance(gate, dict) or not isinstance(gate.get('id'), str)
                or not gate['id'] or gate['id'] in result or gate.get('status') not in STATES):
            raise ValueError('Invalid or duplicate gate')
        result[gate['id']] = gate
    return result


def compare(previous, current):
    before, after = index_gates(previous), index_gates(current)
    if before.keys() != after.keys():
        raise ValueError('Gate IDs differ between evaluations')
    return [{'id': gid, 'previous': before[gid]['status'], 'current': after[gid]['status'],
             'changed': before[gid]['status'] != after[gid]['status'],
             'previousChecks': before[gid].get('checks', []), 'currentChecks': after[gid].get('checks', []),
             'currentClosure': after[gid].get('closure')}
            for gid in sorted(before)]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--previous', type=Path, required=True)
    parser.add_argument('--current', type=Path, required=True)
    args = parser.parse_args()
    try:
        data = [path.read_bytes() for path in (args.previous, args.current)]
        rows = compare(*(json.loads(item.decode('utf-8-sig')) for item in data))
        print(json.dumps({'previousSha256': hashlib.sha256(data[0]).hexdigest(),
                          'currentSha256': hashlib.sha256(data[1]).hexdigest(),
                          'changedCount': sum(r['changed'] for r in rows), 'gates': rows}, indent=2))
        return 0
    except (OSError, ValueError, TypeError, AttributeError) as error:
        parser.error(str(error))


if __name__ == '__main__':
    raise SystemExit(main())
