import { createHash } from 'node:crypto';

export const sha256 = value => createHash('sha256').update(value).digest('hex');
export const accountHash = email => sha256(email.trim().toLowerCase());

// This checks the scope of an independently reviewed approval record. It cannot
// establish the identity or authority of its author.
export function validateScope(record, env, now = Date.now()) {
  const fail = () => { throw new Error('Hosted execution scope is missing or invalid'); };
  if (env.MAKERVERSE_HOSTED_STUDIOS_EXECUTE !== 'YES' ||
      !record || record.schemaVersion !== 1 ||
      record.origin !== 'https://makerverse-acceptance-tls.onrender.com' ||
      record.serviceId !== 'srv-dcnrkh0ae00c73fk19hg' ||
      !/^dep-[a-z0-9]+$/.test(record.deploymentId ?? '') ||
      !/^[0-9a-f]{40}$/.test(record.commit ?? '') ||
      typeof record.approvalReference !== 'string' || !record.approvalReference.trim() ||
      record.tlsAndClockVerified !== true || record.scopedWritesVerified !== true ||
      record.retention !== 'retain-test-projects' ||
      !Array.isArray(record.scopes) || record.scopes.length !== 2 ||
      !record.scopes.includes('BOOK') || !record.scopes.includes('BRICK')) fail();
  const start = Date.parse(record.startsAt), end = Date.parse(record.endsAt);
  if (!Number.isFinite(start) || !Number.isFinite(end) || now < start || now >= end ||
      end - start > 4 * 60 * 60 * 1000) fail();
  const emails = [env.MAKERVERSE_TEST_OWNER_EMAIL, env.MAKERVERSE_TEST_OTHER_EMAIL];
  if (emails.some(e => !e || !e.includes('@')) || accountHash(emails[0]) === accountHash(emails[1]) ||
      !Array.isArray(record.accountHashes) || record.accountHashes.length !== 2 ||
      !emails.every(e => record.accountHashes.includes(accountHash(e))) ||
      !env.MAKERVERSE_TEST_OWNER_PASSWORD || !env.MAKERVERSE_TEST_OTHER_PASSWORD) fail();
  return { origin: record.origin, endsAt: end };
}
