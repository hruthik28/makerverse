import test from 'node:test';
import assert from 'node:assert/strict';
import { accountHash, restoreInput, validateScope } from './guard.mjs';

const now = Date.parse('2027-01-01T12:00:00Z');
const env = {
  MAKERVERSE_HOSTED_STUDIOS_EXECUTE: 'YES',
  MAKERVERSE_TEST_OWNER_EMAIL: 'owner@example.invalid',
  MAKERVERSE_TEST_OTHER_EMAIL: 'other@example.invalid',
  MAKERVERSE_TEST_OWNER_PASSWORD: 'test-only',
  MAKERVERSE_TEST_OTHER_PASSWORD: 'test-only',
};
const scope = {
  schemaVersion: 1, origin: 'https://makerverse-acceptance-tls.onrender.com',
  serviceId: 'srv-dcnrkh0ae00c73fk19hg', deploymentId: 'dep-abc123',
  commit: 'a'.repeat(40), approvalReference: 'test-only-reference',
  tlsAndClockVerified: true, scopedWritesVerified: true,
  retention: 'retain-test-projects', scopes: ['BOOK', 'BRICK'],
  startsAt: '2027-01-01T11:00:00Z', endsAt: '2027-01-01T13:00:00Z',
  accountHashes: [accountHash(env.MAKERVERSE_TEST_OWNER_EMAIL), accountHash(env.MAKERVERSE_TEST_OTHER_EMAIL)],
};

test('requires explicit bounded scope and distinct designated accounts', () => {
  assert.equal(validateScope(scope, env, now).origin, scope.origin);
  for (const change of [
    { origin: 'https://makerverse-demo.onrender.com' }, { serviceId: 'other' },
    { commit: 'abc' }, { deploymentId: '' }, { approvalReference: '' },
    { tlsAndClockVerified: false }, { scopedWritesVerified: false },
    { scopes: ['BOOK', 'PAPER'] }, { retention: 'delete' },
    { endsAt: '2027-01-01T12:00:00Z' }, { startsAt: '2027-01-01T12:30:00Z' },
    { endsAt: '2027-01-02T13:00:00Z' }, { accountHashes: [] },
  ]) assert.throws(() => validateScope({ ...scope, ...change }, env, now));
  assert.throws(() => validateScope(scope, { ...env, MAKERVERSE_HOSTED_STUDIOS_EXECUTE: '' }, now));
  assert.throws(() => validateScope(scope, { ...env, MAKERVERSE_TEST_OTHER_EMAIL: env.MAKERVERSE_TEST_OWNER_EMAIL }, now));
  assert.throws(() => validateScope(scope, { ...env, MAKERVERSE_TEST_OWNER_PASSWORD: '' }, now));
});

test('restores historical inputs while dropping read-only catalogue metadata', () => {
  const book = {
    bindingType: 'SADDLE_STITCH', printedPageCount: 24, signatureCapacity: 24,
    trimWidthMm: '148', trimHeightMm: '210', sheetWidthMm: '320', sheetHeightMm: '230',
    margins: { topMm: '0', rightMm: '0', bottomMm: '0', leftMm: '0' },
    stockThicknessMm: '0.10', pageOrder: [1, 2, 3, 4],
  };
  assert.deepEqual(restoreInput('book', { ...book, readOnly: true }), book);
  const brick = { studio: 'BRICK', catalogueVersion: 1,
    placements: [{ placementId: 'part', partCode: 'unit', color: 'red', x: 0, y: 0, z: 0, rotationCode: '0' }],
    inventory: [] };
  assert.deepEqual(restoreInput('brick', { ...brick, catalogueRelease: 'RELEASE', gridUnit: null }), brick);
  assert.throws(() => restoreInput('brick', { ...brick, studio: 'PAPER' }));
  assert.throws(() => restoreInput('book', {}));
  assert.throws(() => restoreInput('paper', brick));
});
