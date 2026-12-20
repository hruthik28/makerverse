# Privacy Policy draft

**Unapproved draft. Do not publish.** The operator, jurisdiction, hosting, contact channel, and retention schedule for a public service remain unconfirmed. Qualified counsel must review this draft against the deployed service.

## Scope

MAKERVERSE currently runs as a local prototype and as separately configured disposable integrations. The default project room keeps temporary changes in browser memory. Refreshing the app discards those changes. The sample screens do not save an account project.

For any public service, **[operator legal name and address]** would be the responsible organization. Contact **[privacy contact]** for privacy requests. **[Confirm controller identity and applicable representative or data protection officer.]**

## Information handled by the local integration

The account workflow processes an email address and a password. The service stores a password hash, account status, and authentication records. Verification and reset flows use time-limited tokens. The email outbox can hold encrypted delivery secrets when dispatch is configured.

Authenticated local editors process project configurations, revisions, calculated results, and operation records. Project ownership controls access. A user can enter personal information in project content, so avoid putting sensitive information in a design.

The service uses opaque session cookies and request protection. The session cookie is named `__Host-MAKERSESSION`. The pre-authentication flow uses `__Host-MAKERVERSE-PREAUTH`. These cookies use Secure, HttpOnly, and SameSite=Lax attributes. Rate limiting uses keyed digests of identifiers, including source addresses. Infrastructure logs may also record request information depending on hosting.

The repository does not establish a public hosting provider, analytics service, advertising program, or production log configuration. **[Confirm all processors, logs, cookies, transfers, and sharing before publication.]**

## Purposes and retention

The local integration uses account data to authenticate users, send configured verification or reset messages, protect sessions, and limit abuse. It uses project data to calculate, save, reopen, and export supported designs.

Local code gives verification tokens a 24-hour lifetime and reset tokens a 30-minute lifetime. Sessions have a 60-minute idle limit and a 24-hour absolute limit. Cleanup processes expired identity records in bounded batches. Some terminal identity records are retained for up to the configured cleanup window, including 30-day intervals in the migrations. Terminal email envelopes have a seven-day cleanup threshold.

The revision cleanup contract uses a 365-day or 100-revision limit for historical revisions and preserves the current revision. Age cleanup depends on trusted clock authority. Project deletion hard-deletes content in the private integration, while limited replay metadata can remain for 30 days. These are local implementation rules. **[Verify actual cleanup, backups, exceptions, and retention periods in the target environment.]**

## Your choices and rights

**[Insert a working contact and request procedure.]** Depending on applicable law, you may have rights to access, correct, delete, restrict, or receive personal information, or to object to some processing. You may have the right to complain to a supervisory authority. The operator must verify requests proportionately and explain applicable exceptions.

The local project tools support certain project operations. They do not establish a complete public account deletion or privacy request process. **[Define and test account deletion and rights handling before launch.]**

## Publication review

The operator must establish its location, target markets, purposes and legal bases, recipients, retention schedule, international transfers, and request procedures. Assess rules for children and cookies in the intended markets. Set the effective date and provide a change-notice process after legal review.
