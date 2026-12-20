# V1 follow-up operations

Run from the repository root with Python. The tool uses local files and has no email, messaging or target connection capability. It records authorized communications that an operator has already sent through the approved channel.

## Read the tracker

```powershell
python -B ops/external-intake/followup.py list
python -B ops/external-intake/followup.py owners
python -B ops/external-intake/followup.py overdue
python -B ops/external-intake/followup.py report
python -B ops/external-intake/followup.py --as-of 2026-12-19 report --output .local/followup-report.json
python -B ops/external-intake/followup.py generate-drafts --output .local/followup-drafts-new
```

The date in the report example is an observation date. Reports replay the journal through the requested UTC date. Output files and draft directories must be new. Draft generation never sends messages.

## Record activity

Use actual timestamps and controlled, nonsecret references. The examples contain placeholders. Record a send only after the authorized communication occurred. A separate authorization reference is required for sends and reminders.

```powershell
python -B ops/external-intake/followup.py ready visual-owner --at <recorded-utc-time> --reference <draft-reference>
python -B ops/external-intake/followup.py sent visual-owner --at <recorded-utc-time> --occurred-at <actual-send-time> --reference <communication-reference> --authorization-reference <authorization-reference>
python -B ops/external-intake/followup.py acknowledge visual-owner --at <recorded-utc-time> --occurred-at <actual-acknowledgement-time> --reference <acknowledgement-reference>
python -B ops/external-intake/followup.py in-progress visual-owner --at <recorded-utc-time> --reference <progress-reference>
python -B ops/external-intake/followup.py follow-up visual-owner --at <recorded-utc-time> --reference <sent-reminder-reference> --authorization-reference <authorization-reference>
python -B ops/external-intake/followup.py pause visual-owner --at <recorded-utc-time> --reference <pause-reason>
python -B ops/external-intake/followup.py reschedule visual-owner --at <recorded-utc-time> --date <yyyy-mm-dd> --reference <schedule-decision>
python -B ops/external-intake/followup.py resume visual-owner --at <recorded-utc-time> --reference <resume-reference>
```

Events are recorded in chronological order. Use `--occurred-at` for a communication recorded later. The journal retains both times. Keep sensitive message content in controlled custody and record only its reference.

The proposed schedule uses weekdays and excludes only explicitly configured holidays. First and second reminders fall 5 and 10 business days after the original send. Escalation becomes a candidate after 15 business days. These dates are operational suggestions. Paused requests do not appear in overdue or escalation lists. An unsent request has no follow-up date.

For a different schedule, supply a local JSON file with `firstBusinessDays`, `secondBusinessDays`, `escalationBusinessDays` and a `holidays` array of ISO dates. Use `--schedule <path>` before the command. The schedule is captured when the send is recorded. Existing requests can be rescheduled explicitly.

## Receive and validate

Follow the [closure-watch handoff](V1_CLOSURE_WATCH_HANDOFF.md). Place only approved redacted bundles in the designated inbox. Obtain independent intake and trust policy pins through the controlled authority channel.

```powershell
python -B ops/external-intake/followup.py register-submission visual-owner --at <recorded-utc-time> --bundle <repo-relative-bundle> --manifest-sha256 <received-manifest-digest>
python -B ops/external-intake/followup.py validate-submission visual-owner --at <recorded-utc-time> --manifest-sha256 <received-manifest-digest> --intake-policy <repo-relative-policy> --intake-sha256 <independent-policy-digest> --trust-policy <repo-relative-trust-policy> --trust-sha256 <independent-trust-digest>
```

Validation creates a fresh offline closure-watch package, verifies its inventory and records the matching submission result. The journal retains source and environment references, roles, criterion checks, dependencies, rejection reasons and supersession information. A missing trust policy leaves otherwise valid evidence unauthenticated. Historical Paper bytes use the separate hash and custody checks. Preserve earlier bundles and record replacements with the predecessor manifest hash.

An administrative close requires the same fresh validation and an explicit decision reference matching the verified authority record.

```powershell
python -B ops/external-intake/followup.py close visual-owner --at <recorded-utc-time> --manifest-sha256 <received-manifest-digest> --intake-policy <repo-relative-policy> --intake-sha256 <independent-policy-digest> --trust-policy <repo-relative-trust-policy> --trust-sha256 <independent-trust-digest> --decision-reference <verified-authority-reference>
python -B ops/external-intake/followup.py watch
```

The command never writes acceptance gates. A gate must already pass in the fresh authenticated evaluation before the tracker records closure. The operator must establish the provenance of policy pins independently. A locally calculated digest alone provides no authority.

## Journal integrity

The baseline is pinned by canonical JSON hash. Each event links to the previous event and is appended under an exclusive local lock. The command rejects altered chains, duplicate submissions and unsupported transitions. The hash chain detects changes against a retained digest. Retain journal checkpoints in controlled custody to detect truncation or wholesale replacement. The journal is not a digital signature system.

If a process terminates while holding the lock, confirm no writer is running before removing the stale lock. Preserve the journal and investigate any integrity failure before recording further activity. Use `--events <path>` before the command for a separate test journal under `.local`. Never edit historical evidence or journal entries in place.
