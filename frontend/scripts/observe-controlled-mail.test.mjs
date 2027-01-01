import test from 'node:test';
import assert from 'node:assert/strict';
import { classifyResponse } from './observe-controlled-mail.mjs';

test('records only known acceptance POST routes and status', () => {
  const url = 'https://makerverse-acceptance-tls.onrender.com/api/v1/auth/registrations/verify?token=secret';
  assert.deepEqual(classifyResponse(url, 'POST', 200), { route: 'verification', status: 200 });
  assert.equal(classifyResponse(url, 'GET', 200), null);
  assert.equal(classifyResponse(url.replace('makerverse-acceptance-tls.onrender.com', 'example.test'), 'POST', 200), null);
  assert.equal(classifyResponse('not a URL', 'POST', 500), null);
  assert.equal(classifyResponse(url.replace('/verify?', '/unknown?'), 'POST', 200), null);
});
