# Paper historical provenance — unsigned decision request

The pinned snapshot matches SHA-256
`3075b2afc8a33a025a6129580f00b79d461bfebf1d2c153e6825dc5d863f65` and Git blob
`7909a59be06d8545f607603c247215f5ea52f406`. Original execution custody is
unverified. Matching bytes alone cannot establish which execution used them.

The evidence custodian may supply the original execution association and
custody statement. If unavailable, the product owner may independently decide
whether to approve a formal exception. The decision may be declined. Preserve
the original records in either case.

For an approved exception, the product owner must supply the actual attributable
decision, review time, registry reconciliation reference, exception reference,
rationale, risk and compensating controls. The disposition must follow
`validate_provenance` in `ops/readiness/evaluate.py`. Its companion document
must use kind `paper-provenance-exception`. Bind both to the current source and
registry identities and the pinned historical hash. The independent authority
must sign the scoped receipt through the managed intake process. No signature
or decision has been supplied by this request.

See [the product-owner packet](../paper-authority-packets-20270102/roles/product-owner.md)
and [protected intake](../paper-authority-packets-20270102/INTAKE.md).
A provenance decision cannot authorize Paper activation. The deployment owner
must separately authorize activation after all mandatory gates pass.
