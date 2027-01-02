# Mailjet Free acceptance email

## Eligibility and current status

Mailjet publishes a $0/month Free plan with Send API and SMTP relay, 200
emails per day, 6,000 per month and 1,000 stored contacts. The Free signup
in the browser showed email and password fields with no payment field on
that step. Mailjet subsequently confirmed the owner account's Free plan and
active sender. The application uses the Send API over HTTPS because Render
Free blocks the standard SMTP ports.
[Free plan](https://www.mailjet.com/pricing/) · [Free limits](https://documentation.mailjet.com/hc/en-us/articles/19154256993051)
· [Render blocked ports](https://render.com/docs/outbound-connections#blocked-ports)

Mailjet supports confirming an individual sender by an email link, scoped to
the API key that sends the message. Free-webmail sender addresses can pass
sender confirmation and still fail recipient delivery because of the sending
domain's authentication policy. Mailjet can also apply an account Test Mode
limit of 10 per hour until it reviews account information. Pay no fees and
keep the account Free.
[Individual sender confirmation](https://documentation.mailjet.com/hc/en-us/articles/360042759253)
· [Free-webmail deliverability](https://documentation.mailjet.com/hc/en-us/articles/19308800104091)
· [Account sending restrictions](https://documentation.mailjet.com/hc/en-us/articles/360042624754)

## Stage and verify

1. Sign into Mailjet or complete the Free signup and its email confirmation
   using the owner's controlled address. In the Mailjet account, confirm
   **Free** and check for Test Mode or other sending restrictions. Mailjet
   documents that introductory Premium features can appear for 30 days and
   leave the underlying Free plan and limits in place. Use only Free features.
   [Mailjet introductory trial terms](https://documentation.mailjet.com/hc/en-us/articles/36284024209051)
   Under
   **Sender domains & addresses**, require the individual address to show
   verified for the same API key used by MAKERVERSE. Complete sender
   confirmation through the owner's mailbox. Gmail account permissions
   are unnecessary.
2. Stage the settings directly on the [Render acceptance service](https://dashboard.render.com/web/srv-dcnrkh0ae00c73fk19hg/env)
   using **Save only**. Preserve the isolated Supabase configuration.
   Confirm the two API credential fields by key name without reading values
   into evidence. The production and acceptance Spring profiles must both
   be active to select Mailjet.

| Runtime setting | Purpose |
| --- | --- |
| `MAKERVERSE_EMAIL_TRANSPORT` | Select the Mailjet Send API. |
| `MAKERVERSE_MAILJET_API_KEY` | Mailjet API identifier paired with the verified sender. |
| `MAKERVERSE_MAILJET_API_SECRET` | Mailjet API credential in Render secret settings. |
| `MAKERVERSE_EMAIL_FROM` | Individual sender confirmed by Mailjet. |
| `MAKERVERSE_EMAIL_DISPATCH_ENABLED` | Existing encrypted outbox dispatcher switch. |
| `SPRING_PROFILES_ACTIVE` | The candidate requires both hosted acceptance profiles. |

3. Deploy the acceptance candidate only after checking the Free plan, sender,
   credentials and isolated database settings. Record the deploy ID and
   commit. Register through the HTTPS acceptance URL with an owner-controlled
   recipient, verify mailbox receipt and redeem the link. Repeat for password
   reset and verify revocation and login with the replacement password. Use
   a second controlled address if permitted by the account. Public signup
   requires evidence that normal recipients outside the sender account are
   supported. Redact addresses, tokens and message bodies from outputs.

The adapter submits one plain-text message per outbox record and disables
click and open tracking per message. The UUID is both the provider correlation
ID and the name of a deduplicated campaign. Retries reuse the same values.
The existing outbox `DELIVERED` status records transport acceptance. Mailjet's
API must report success for the intended recipient and return a message
identifier to reach that status. Sandbox acknowledgments, API failures and
recipient rejections remain retryable under the existing outbox behavior.
The Mailjet activity record and controlled inbox confirm actual delivery.
The Free limits are enforced by Mailjet. At the daily cap Mailjet may queue
mail, which can outlast a verification or reset link.
[Send API](https://dev.mailjet.com/docs/email-api/send-api-v31/send-basic-email)
· [Deduplication](https://dev.mailjet.com/docs/email-api/send-api-v31/group-campaign)
· [Mailjet email statuses](https://documentation.mailjet.com/hc/en-us/articles/360048398994)

## Verification evidence

The focused Java suite passed 20 tests, including 11 Mailjet cases. Cases
cover accepted recipients, per-message rejection, rate limits,
authentication, outages, ambiguous responses and stable retry identity.
The local log `.local/acceptance-mailjet-adapter.log` has SHA-256
`da43466a00a9898c8aaa9a74bbc28383a3843ab2cc2b880e68bdc47195cb160b`.
The combined application image built locally with image ID
`sha256:ca7ed42805826e5046f658e2e22b13b577504fe11a938a63ff87ad5ef5a58a2a`.
Its local build log `.local/acceptance-mailjet-image.log` has SHA-256
`b5030f17085cb32ccb76784dfb19096b11c599adb1bbda97c21f98549c8eef23`.
Both disposable PostgreSQL/Mailpit encrypted outbox integration tests passed,
including delivery after a simulated transport failure. One local Chromium
journey passed through registration, verification, login, logout, password
reset and session revocation with cursor listing disabled. The integration
and browser log `.local/acceptance-mailjet-postgres-playwright.log` has SHA-256
`250e996cb57bb69937b686d7b3ad679dd74ae19127cc20839ccacb14d06fb14f`.
On 2026-12-30, the Mailjet account showed **Free**, with 200 daily and 6,000
monthly sends. The owner-controlled individual sender showed **Active**.
The API credentials were staged in Render with **Save only**. The staged
Supabase database key names remained present. [Redacted staging evidence](evidence/mailjet-acceptance-staging-20261230.json)

Staging evidence SHA-256
`66e6537a835d1fd848fc7f384f03a96c060d63b4d791a1559cb8fb18b4c21319`.

The focused source candidate `5b4af16331458748cac53af009ebe8d3c904abeb`
includes the restored workbench and Mailjet transport. Its 21 migration
checksums match the isolated project's Flyway history. Render accepted
deployment `dep-dcq7o2d9el5s73852900` for that commit. The build failed
because the pinned Ubuntu curl packages were superseded. Commit
`710640ad3cf771552db2f1e4613b111329952702` uses the replacement versions.
[Ubuntu security notice](https://ubuntu.com/security/notices/USN-9929-1)

Deploy `dep-dcq7osvlot8c73fe4ja0` built successfully but failed startup
with the previous hosted profile. After correcting the Spring profile
setting and verifying the saved sender address, Render started deploy
`dep-dcq7qd88v5cc738a0bkg` for the same corrected commit. The intended
profiles loaded, but the non-root process could not read the Supabase CA.
Commit `13087744a1eef39a4cdfe7f99357d9d34b22acf1` creates the CA directory
with explicit permissions and checks CA readability as the runtime user.
Render accepted deployment `dep-dcq7ri142hec73aqqtgg` for that commit.
The CA became readable and the connection reached Supabase, which rejected
the staged runtime password. The existing Vault credential was re-staged after
validating the pending field. No credential was rotated. Render accepted retry
`dep-dcq7suo473hc73a68lk0` for the same source commit. It became live
at 03:47:42 UTC. Anonymous Playwright returned HTTP 200 from public
health and HTTP 401 from the session endpoint. Supabase observed the
dedicated runtime connected to V21 with no migrator sessions.

The hosted form accepted the controlled registration. The outbox recorded
transport acceptance and cleared the encrypted delivery secret. Mailjet
showed the registration email as **Delivered**. Mailbox-owner confirmation,
link redemption and the password-reset journey are pending.
[Redacted hosted registration evidence](evidence/mailjet-hosted-registration-20261230.json)

Hosted registration evidence SHA-256
`3e0e7cffda61229e0b08d4d54984bfe1b6a6553355dc34ae3d485ebfde7ebc3f`.

The owner reported that the verification message was missing from the
mailbox. Mailjet's event detail confirms that the recorded sender and
recipient were the same owner-controlled address. It shows **Message
delivered** with no additional event detail. This proves recipient-server
acceptance only. The mailbox delivery, verification-link redemption and
password-reset criteria remain open. A second controlled recipient distinct
from the sender would let the acceptance test distinguish a same-address
send from delivery to another account.
[Mailjet delivery status semantics](https://documentation.mailjet.com/hc/en-us/articles/360048398994)


## Controlled delivery observation

The existing browser observer requires an authorized controlled recipient.
Its local regression check is

```powershell
node --test frontend/scripts/observe-controlled-mail.test.mjs
```

For a hosted test, obtain recipient authorization first. Observe the registration,
verification, reset request, redemption and subsequent login in order. The
operator must separately confirm receipt and token behavior. Provider acceptance
or a successful HTTP response alone does not establish mailbox delivery.
Do not retain tokens or mailbox contents in evidence.

The observer also records the sanitized reset rejection code and session
endpoint status when the operator exercises replay and old-session checks in
the observed browser context. A 400 alone is insufficient to identify token
rejection. The observer never records response bodies, tokens, addresses or
headers. If the operator uses a different browser context, these responses
are not observed and must be independently evidenced. Provider acceptance,
mailbox receipt and token redemption remain distinct observations.
