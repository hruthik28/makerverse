# V1 final closure decision record

## OD-07 numerical limits — pending owner decision

The approved decision permits feasibility evaluation. It leaves production limits open until representative deployment measurements establish capacity. The local evidence in the [resource dossier](closure/V1_RESOURCE_CLOSURE_DOSSIER.md) supports testing the candidates, including the narrower 10 MiB Brick guard. It cannot establish a production envelope.

Recommend evaluating pages of 20 default and 100 maximum, 2 MiB JSON bodies, 1 MiB studio configurations, 2,000 Brick placements, and synchronous exports up to 50 MiB, 30 seconds and two concurrent jobs per instance with peak RSS below 70% of container memory. Evaluate the 10 MiB Brick guard separately. Preserve approved workflows and increase a candidate if it excludes one. Approve numerical values only after representative measurements and proxy limits agree.

Lower limits reduce resource exposure and may reject supported designs or exports. Higher limits increase memory and availability risk. Deferring the decision leaves production capacity acceptance blocked. Studio validation and endpoint rate limits remain independent.

The owner may complete and sign the following statement after target evaluation.

> I approve OD-07 production limits for environment [identity] and artifact [digest] based on evidence [hashes]. Page limits are [values], body and configuration limits are [values], placement limit is [value], and export size, deadline, concurrency and memory limits are [values and accounting method]. The accepted workflow effects and exceptions are [details]. Decision identity [identity], timestamp [UTC], signature [signature reference].

No signature or approval is recorded here. The [owner decisions](OWNER_DECISIONS.md) remain authoritative.
