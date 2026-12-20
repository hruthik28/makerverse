# Legacy-data applicability evidence request

**Gate:** P7-G08 / OR-06  
**Status:** Request prepared; no custodian response or legacy database evidence is recorded.  
**Decision boundary:** This request does not declare OR-06 applicable or not applicable and does not authorize access to a live user database.

## Request to the data custodian

Identify whether any MAKERVERSE deployment, customer, pilot, or prior environment contains account, project, revision, resource-pin, recovery, or other data that must be upgraded or retained by the current V1 schema.

Return one of these evidence-backed outcomes:

1. **Applicable data exists.** Identify the system and custodian. Provide a non-sensitive schema/version inventory and an approved, isolated, restorable copy for preflight. Do not send production credentials or raw personal data through ordinary email or this repository.
2. **No applicable data exists.** Provide a dated, attributable statement from the person responsible for all relevant environments. State which systems, backups, pilots, and customer environments were checked, the search date, and any exclusions. A repository filename search alone is not sufficient.
3. **Unknown or inaccessible.** Name the missing systems or records and the person who can resolve the gap. OR-06 remains conditional.

## Required evidence for an isolated preflight

Before any preflight, the owner or custodian must approve a read-only source and a disposable restored copy. Record:

- Source environment identifier and custodian, held in the restricted evidence store.
- Schema version, migration history, database engine/version, extensions, and relevant constraints.
- Copy method, source backup identifier, byte size, SHA-256, encryption state, transfer path, and restore verification.
- Data classes present and whether personal or sensitive data was excluded or safely minimized.
- Isolation check showing the target cannot connect to or mutate the source environment.
- Test database identity, credentials-handling method, access list, retention/deletion instruction, and cleanup evidence.
- Exact migration/preflight command, source revision, tool versions, logs, row/constraint checks, discrepancies, and final disposition.

Use only the current supported migration plan and fail-closed constraints. Do not auto-correct inconsistent legacy rows or weaken migration checks. Preserve the source backup and record any corrected dataset as a new version.

## Current repository evidence

The repository search found migration SQL but no legacy database dump or backup. That result does not establish whether an external database exists. A named custodian and verifiable applicability statement remain required before OR-06 can close.
