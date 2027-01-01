import { readFile } from 'node:fs/promises';
import { randomUUID } from 'node:crypto';
import { createRequire } from 'node:module';
import { isDeepStrictEqual } from 'node:util';
import { validateScope, sha256, restoreInput } from './guard.mjs';

let stage = 'scope preflight';
const results = [];
const require = createRequire(new URL('../../frontend/package.json', import.meta.url));
const env = process.env;
const check = condition => { if (!condition) throw new Error('Acceptance check failed'); };
const record = (name, details = {}) => results.push({ name, ...details });
const deadline = end => new Date(Math.min(Date.now() + 120000, end)).toISOString()
  .replace(/\.(\d{3})Z$/, (_, ms) => `.${ms}000Z`);

async function main() {
  const args = process.argv.slice(2);
  check(args.length === 2 && args[0] === '--approved-scope');
  const scope = JSON.parse(await readFile(args[1], 'utf8'));
  const approved = validateScope(scope, env);
  // The operator must independently verify these identities in the provider.
  check(env.MAKERVERSE_VERIFIED_DEPLOYMENT_ID === scope.deploymentId);
  check(env.MAKERVERSE_VERIFIED_APPLICATION_COMMIT === scope.commit);
  // Playwright debug logging can include request bodies and cookie headers.
  delete env.DEBUG;
  delete env.DEBUG_FILE;
  delete env.PWDEBUG;
  const { chromium } = require('playwright');
  const browser = await chromium.launch();
  const contexts = [];
  const sessions = [];
  try {
    for (let i = 0; i < 2; i++) contexts.push(await browser.newContext({ baseURL: approved.origin }));
    const active = () => check(Date.now() < approved.endsAt);
    async function request(context, method, path, body, token, until) {
      active();
      check(path.startsWith('/api/v1/') && !path.includes('://'));
      const remaining = approved.endsAt - Date.now();
      check(remaining > 0);
      const headers = { Origin: approved.origin, Accept: 'application/json' };
      if (token) headers['X-CSRF-TOKEN'] = token;
      if (until) headers['Mutation-Not-After'] = until;
      return context.request.fetch(path, { method, data: body, headers, maxRedirects: 0, timeout: Math.min(30000, remaining) });
    }
    async function json(context, method, path, body, token, until, allowed = [200]) {
      const response = await request(context, method, path, body, token, until);
      check(allowed.includes(response.status()));
      return response.json();
    }
    async function csrf(context) {
      const body = await json(context, 'GET', '/api/v1/auth/csrf');
      check(typeof body.csrfToken === 'string' && /^[A-Za-z0-9_-]{43}$/.test(body.csrfToken));
      return body.csrfToken;
    }
    async function login(context, email, password) {
      const token = await csrf(context);
      const session = await json(context, 'POST', '/api/v1/auth/login', { email, password }, token);
      check(session.user && session.csrfToken);
      return session.csrfToken;
    }
    async function logout(context, token) {
      const response = await request(context, 'POST', '/api/v1/auth/logout', undefined, token);
      check(response.status() === 204);
      check((await request(context, 'GET', '/api/v1/auth/session')).status() === 401);
    }
    stage = 'controlled account login';
    const [owner, other] = contexts;
    let ownerToken = await login(owner, env.MAKERVERSE_TEST_OWNER_EMAIL, env.MAKERVERSE_TEST_OWNER_PASSWORD);
    sessions[0] = ownerToken;
    const otherToken = await login(other, env.MAKERVERSE_TEST_OTHER_EMAIL, env.MAKERVERSE_TEST_OTHER_PASSWORD);
    sessions[1] = otherToken;
    const page = await owner.newPage();
    const navigation = await page.goto(approved.origin, { waitUntil: 'domcontentloaded', timeout: 30000 });
    check(navigation?.ok() && new URL(page.url()).origin === approved.origin);
    record('two distinct controlled sessions');

    const book = {
      bindingType: 'SADDLE_STITCH', printedPageCount: 24, signatureCapacity: 24,
      trimWidthMm: '148', trimHeightMm: '210', sheetWidthMm: '320', sheetHeightMm: '230',
      margins: { topMm: '0', rightMm: '0', bottomMm: '0', leftMm: '0' },
    };
    const brick = {
      studio: 'BRICK', catalogueVersion: 1, inventory: [],
      placements: [{ placementId: randomUUID(), partCode: 'unit', color: 'red', x: 0, y: 0, z: 0, rotationCode: '0' }],
    };
    for (const [studio, initial, edited, formats] of [
      ['book', book, { ...book, printedPageCount: 20 }, ['PDF', 'SVG', 'CSV']],
      ['brick', brick, { ...brick, placements: [{ ...brick.placements[0], x: 1 }] }, ['PDF', 'CSV']],
    ]) {
      stage = `${studio} create and replay`;
      const base = `/api/v1/${studio}/saved-configurations`;
      const create = { operationId: randomUUID(), configuration: initial };
      const createDeadline = deadline(approved.endsAt);
      const first = await json(owner, 'POST', base, create, ownerToken, createDeadline, [201]);
      check(first.projectId && first.revisionId && first.revisionVersion === 1);
      const replay = await json(owner, 'POST', base, create, ownerToken, createDeadline, [200, 201]);
      check(replay.projectId === first.projectId && replay.revisionId === first.revisionId);
      const project = first.projectId;
      stage = `${studio} save and replay`;
      const change = { requestId: randomUUID(), expectedVersion: 1, configuration: edited };
      const saveDeadline = deadline(approved.endsAt);
      const [saved, concurrentReplay] = await Promise.all([
        json(owner, 'POST', `${base}/${project}/revisions`, change, ownerToken, saveDeadline),
        json(owner, 'POST', `${base}/${project}/revisions`, change, ownerToken, saveDeadline),
      ]);
      check(saved.revisionVersion === 2);
      check(concurrentReplay.revisionId === saved.revisionId);
      if (studio === 'book') check(saved.configuration.printedPageCount === edited.printedPageCount);
      else check(saved.configuration.placements[0].x === edited.placements[0].x);
      const repeated = await json(owner, 'POST', `${base}/${project}/revisions`, change, ownerToken, saveDeadline);
      check(repeated.revisionId === saved.revisionId && repeated.revisionVersion === 2);
      const conflict = await request(owner, 'POST', `${base}/${project}/revisions`,
        { ...change, configuration: initial }, ownerToken, saveDeadline);
      check([400, 409, 422].includes(conflict.status()));
      stage = `${studio} isolation and restoration`;
      const denied = await request(other, 'GET', `${base}/${project}/revisions/1`);
      check([403, 404].includes(denied.status()));
      const foreignWrite = await request(other, 'POST', `${base}/${project}/revisions`,
        { requestId: randomUUID(), expectedVersion: 2, configuration: initial }, otherToken, deadline(approved.endsAt));
      check([403, 404].includes(foreignWrite.status()));
      const missingCsrf = await request(owner, 'POST', `${base}/${project}/revisions`,
        { requestId: randomUUID(), expectedVersion: 2, configuration: initial }, undefined, deadline(approved.endsAt));
      check([403, 401].includes(missingCsrf.status()));
      const historical = await json(owner, 'GET', `${base}/${project}/revisions/1`);
      check(historical.revisionId === first.revisionId && historical.currentVersion === 2);
      const originalInput = restoreInput(studio, first.configuration);
      const historicalInput = restoreInput(studio, historical.configuration);
      check(isDeepStrictEqual(originalInput, historicalInput));
      const restored = await json(owner, 'POST', `${base}/${project}/revisions`,
        { requestId: randomUUID(), expectedVersion: 2, configuration: historicalInput }, ownerToken, deadline(approved.endsAt));
      check(restored.revisionVersion === 3);
      check(isDeepStrictEqual(restoreInput(studio, restored.configuration), historicalInput));
      const history = await json(owner, 'GET', `${base}/${project}/revisions`);
      check(history.currentVersion === 3 && history.revisions.map(r => r.version).join(',') === '3,2,1');
      stage = `${studio} login persistence and exports`;
      await logout(owner, ownerToken);
      sessions[0] = undefined;
      ownerToken = await login(owner, env.MAKERVERSE_TEST_OWNER_EMAIL, env.MAKERVERSE_TEST_OWNER_PASSWORD);
      sessions[0] = ownerToken;
      await page.reload({ waitUntil: 'domcontentloaded', timeout: 30000 });
      check((await request(owner, 'GET', '/api/v1/auth/session')).status() === 200);
      const reopened = await json(owner, 'GET', `${base}/${project}/revisions/1`);
      check(reopened.revisionId === first.revisionId && reopened.currentVersion === 3);
      check(isDeepStrictEqual(restoreInput(studio, reopened.configuration), historicalInput));
      const current = await json(owner, 'GET', `${base}/${project}/revisions/3`);
      check(current.revisionId === restored.revisionId &&
        isDeepStrictEqual(restoreInput(studio, current.configuration), historicalInput));
      const artifacts = [];
      for (const format of formats) {
        const path = `/api/v1/projects/${project}/exports`;
        const payload = { revisionId: restored.revisionId, format };
        const deniedExport = await request(other, 'POST', path, payload, otherToken);
        check([403, 404].includes(deniedExport.status()));
        const response = await request(owner, 'POST', path, payload, ownerToken);
        check(response.status() === 200);
        const bytes = await response.body();
        check(bytes.length > 0);
        if (format === 'PDF') check(bytes.subarray(0, 4).toString() === '%PDF');
        if (format === 'SVG') check(bytes.subarray(0, 2).toString() === 'PK');
        artifacts.push({ format, bytes: bytes.length, sha256: sha256(bytes) });
      }
      record(studio, { revisions: 3, replay: 'verified', isolation: 'verified', artifacts });
    }
    stage = 'session cleanup';
    await logout(owner, ownerToken);
    sessions[0] = undefined;
    await logout(other, otherToken);
    sessions[1] = undefined;
    record('sessions revoked; test projects retained as approved');
    console.log(JSON.stringify({ status: 'PASS_HOSTED', deploymentId: scope.deploymentId, commit: scope.commit, results }, null, 2));
  } finally {
    // Best effort revocation on failure, only within the approved window.
    if (Date.now() < approved.endsAt) {
      await Promise.all(sessions.map(async (token, i) => {
        if (!token || !contexts[i]) return;
        await contexts[i].request.post('/api/v1/auth/logout', {
          headers: { Origin: approved.origin, 'X-CSRF-TOKEN': token }, maxRedirects: 0, timeout: 10000,
        }).catch(() => {});
      }));
    }
    for (const context of contexts) await context.close().catch(() => {});
    await browser.close();
  }
}

main().catch(() => {
  // Never emit Playwright errors, response bodies, credentials, tokens or URLs.
  console.error(JSON.stringify({ status: 'STOPPED', stage, completed: results.map(r => r.name),
    action: 'Review the authorized window and retained test data before retrying.' }));
  process.exitCode = 1;
});
