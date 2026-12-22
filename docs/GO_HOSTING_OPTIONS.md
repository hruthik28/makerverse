# Hosting options and cost model

Planning review, 22 December 2026. No provider, region, capacity, budget or
production account has been approved. Reconfirm prices and regional service
availability before a decision. Figures are USD planning allowances, not
quotations or measurements of MAKERVERSE capacity.

## Options

| Architecture | Operational considerations |
| --- | --- |
| Render Frankfurt | Docker web service serving the packaged frontend and API, paid managed PostgreSQL in the same region, managed HTTPS and private networking. Managed secrets via environment configuration require access controls and rotation. Paid PostgreSQL offers PITR with a plan-dependent window. Lower operational burden, less control over ingress and network enforcement. Confirm trusted peers, direct-path denial, secret custody and restore objectives before selection. |
| DigitalOcean Frankfurt | App Platform container with managed PostgreSQL in a compatible datacenter, managed HTTPS, app metrics and log forwarding. Managed database backups and PITR are available. Use separate Spaces storage if independent retained exports are required. Confirm private networking, database edition, standby availability and secret rotation. Moderate platform dependency. |
| AWS Frankfurt | ECS Fargate behind an ALB, private RDS PostgreSQL, Secrets Manager, CloudWatch, S3 for controlled backup exports, and regional TLS certificates. Supports multi-AZ design and detailed network policy at higher operational cost. Requires VPC, routing, IAM, certificate, monitoring and incident ownership. Region and data transfer must be approved. |

Prefer Render for initial evaluation if its ingress, custody, recovery and
region controls satisfy the mandatory gates. Choose AWS if those controls
require dedicated network and IAM ownership. DigitalOcean is a viable
middle option subject to database edition and network verification. Keep
container images, PostgreSQL migrations and portable recovery procedures
independent of the provider. Provider selection requires owner approval.

## Illustrative monthly and annual budgets

Assume two continuously running application instances, one single-primary
PostgreSQL service and modest traffic. These are planning inputs and do not
approve replica counts or resource limits. The same illustrative workload
is not guaranteed to fit these sizes. A high-availability standby, staging,
large egress, support, taxes, mail and incident staffing are extra.

| Option | Monthly assumptions | Monthly | Annual |
| --- | --- | ---: | ---: |
| Render | 2 × $25 compute, $55 database, $10 storage, $25 workspace, $35 monitoring and backup allowance | $175 | $2,100 |
| DigitalOcean | 2 × $25 compute, $130 database allowance, $11.50 storage, $35 monitoring and backup allowance | $226.50 | $2,718 |
| AWS | 2 × $40 compute, $90 database, $20 storage, $30 load balancer, $45 NAT, $50 secrets, logs and backups | $315 | $3,780 |

Annual totals multiply the monthly estimates by 12. The DigitalOcean total
is corrected to match its listed components. The [cost model](../ops/external-acceptance/hosting-model.json)
and [decision worksheet](../ops/external-acceptance/hosting-decision.template.json)
support sensitivity review. Run `python -B ops/external-acceptance/hosting_cost.py --instances 2 --extra-monthly-usd 0`
for the illustrative baseline. Vary instance count and add estimated standby,
egress, support, monitoring and retention costs with the extra monthly input.
Obtain provider-specific quotes for actual tiers and regions. Render paid
Postgres PITR retains three days on Hobby and seven on Pro or higher according
to the provider recovery documentation. Confirm this window against approved
retention and independent backup requirements. Confirm regional rates,
storage minimums, workspace tiers, provisioned versus consumed resources,
egress and restore-instance charges in each calculator. DigitalOcean
Advanced database pricing starts at $130 per month plus storage according to
its documentation. A standby adds node and storage costs. AWS line items are
unquoted allowances and can vary substantially with availability zones and
network traffic. Obtain a priced bill of materials before procurement.

## Deployment prerequisites

Approve residency, service tier, numerical capacity after target measurements,
RPO/RTO, retention and operational ownership. Verify private connectivity,
verified database TLS, restricted runtime and migration identities, secret
references, DNS and HTTPS, ingress header replacement and direct-path denial.
Require independent restore testing, alert routing and an authorized rollback
operator. Keep the existing protected deployment and release approvals.
No provider resources or credentials were created for this assessment.

The [Render planning template](../ops/go-campaign/hosting/render.yaml.example)
is an inert starting point. It omits migration execution, external monitoring,
mail and independent backup storage. Complete and validate those controls
before any authorized provisioning. It must never be synced automatically.

## Sources

- [Render pricing](https://render.com/pricing)
- [Render regions](https://render.com/docs/regions)
- [Render PostgreSQL recovery](https://render.com/docs/postgresql-backups)
- [Render Blueprint specification](https://render.com/docs/blueprint-spec)
- [DigitalOcean App Platform pricing](https://www.digitalocean.com/pricing/app-platform)
- [DigitalOcean PostgreSQL pricing and recovery](https://docs.digitalocean.com/products/databases/postgresql/details/pricing/)
- [DigitalOcean regional availability](https://docs.digitalocean.com/platform/regional-availability/)
- [AWS Fargate pricing](https://aws.amazon.com/fargate/pricing/)
- [AWS PostgreSQL pricing](https://aws.amazon.com/rds/postgresql/pricing/)
- [AWS RDS regions](https://docs.aws.amazon.com/general/latest/gr/rds-service.html)
- [AWS automated backups](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/USER_WorkingWithAutomatedBackups.html)
