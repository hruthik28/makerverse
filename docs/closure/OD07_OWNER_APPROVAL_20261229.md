# OD-07 numerical policy approval

The product owner explicitly approved all ten candidates in this ChatGPT conversation on 2026-12-29. This records the instruction as provided. No cryptographic signature or independent identity attestation was supplied. No target capacity or release approval follows.

| Limit | Choice | Approved policy value | Rationale and intended workflow effect |
|---|---|---|---|
| Page default | APPROVE | 20 | Bound initial response size |
| Page maximum | APPROVE | 100 | Permit larger pages while bounding queries |
| JSON body | APPROVE | 2 MiB | Bound parsing and reject oversized requests |
| Studio configuration | APPROVE | 1 MiB | Bound individual configuration size |
| Brick placements | APPROVE | 2,000 | Preserve editing and validation through the boundary |
| Completed export | APPROVE | 50 MiB | Bound output size across approved export workflows |
| Brick guard | APPROVE | 10 MiB | Retain narrower Brick guard |
| Export deadline | APPROVE | 30 seconds | Bound generation time |
| Concurrent exports | APPROVE | 2 per instance | Limit simultaneous work |
| Peak RSS | APPROVE | Below 70% of container memory | Reserve headroom subject to measured accounting |

Candidate and environment measurement identity remain pending. Target capacity, latency, memory and workflow compatibility require authenticated measurements. No Paper runtime, public cursor listing, deployment or release is authorized.
