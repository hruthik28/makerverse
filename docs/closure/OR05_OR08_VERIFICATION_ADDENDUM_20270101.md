# OR-05 and OR-08 verification addendum

The existing historical handoffs remain unchanged. Neither gate has target approval.

## Cursor authority

The HTTPS status request includes a fresh 256-bit random base64url
`X-Makerverse-Status-Challenge`. The authenticated authority must return
exactly one matching challenge with the requested key ID and current status.
Missing, duplicate and stale challenges fail closed. This prevents replay of
a captured response, but the custodian must still substantiate current policy
and actual revocation propagation. No authority has been provisioned.

## Resource comparison

The owner-attested limits file uses schema version 2 and `approvedValues`
with all ten exact values in `APPROVED_VALUES` in
`ops/readiness/evaluate_resource_limits.py`. The target-attested manifest
records `observedPolicyValues` with the same values and its reviewed
configuration reference. The operator must substantiate that reference with
actual deployed settings. Each run and its measurement record must include jvmRssBytes and
containerLimitBytes. Record application-process peak RSS as the maximum of
VmRSS and process-lifetime VmHWM, matching the runtime budget. Compare it
strictly against 70% of the effective container limit. Retain cgroup usage
and container peak separately as supplementary observations. The measurement
record must document the process identity and accounting method. Set the
manifest memoryAccountingMethod to `process-vmrss-vmhwm-effective-cgroup-limit`
only when the retained evidence supports it. The Brick workload must also meet
its 10 MiB output guard,
30-second deadline, 2,000-placement ceiling and two-export concurrency limit.
These checks validate supplied evidence and do not authenticate telemetry or
grant target execution.
