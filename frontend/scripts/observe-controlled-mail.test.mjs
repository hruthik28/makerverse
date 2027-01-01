import test from 'node:test';
import assert from 'node:assert/strict';
import { assessObservation, classifyResponse } from './observe-controlled-mail.mjs';

test('records only known acceptance POST routes and status', () => {
  const url = 'https://makerverse-acceptance-tls.onrender.com/api/v1/auth/registrations/verify?token=secret';
  assert.deepEqual(classifyResponse(url, 'POST', 200), { route: 'verification', status: 200 });
  assert.equal(classifyResponse(url, 'GET', 200), null);
  assert.equal(classifyResponse(url.replace('makerverse-acceptance-tls.onrender.com', 'example.test'), 'POST', 200), null);
  assert.equal(classifyResponse('not a URL', 'POST', 500), null);
  assert.equal(classifyResponse(url.replace('/verify?', '/unknown?'), 'POST', 200), null);
  assert.equal(classifyResponse(url, 'POST', 0), null);
});

test('requires ordered successful responses and separate operator confirmations', () => {
  const events = [
    { route: 'registration', status: 202 }, { route: 'verification', status: 200 },
    { route: 'reset-request', status: 202 }, { route: 'reset-redemption', status: 204 },
    { route: 'login', status: 200 },
  ];
  const confirmations = { verificationReceipt: true, resetReceipt: true,
    resetReplayRejected: true, oldSessionRevoked: true };
  assert.deepEqual(assessObservation(events, confirmations), {
    workflowResponsesObserved: true, operatorConfirmationsComplete: true,
    deliveryIndependentlyVerified: false,
  });
  assert.equal(assessObservation(events.slice(0, -1), confirmations).workflowResponsesObserved, false);
  assert.equal(assessObservation([...events].reverse(), confirmations).workflowResponsesObserved, false);
  assert.equal(assessObservation(events.map(e => e.route === 'verification'
    ? { ...e, status: 400 } : e), confirmations).workflowResponsesObserved, false);
  assert.equal(assessObservation(events, { ...confirmations, oldSessionRevoked: false })
    .operatorConfirmationsComplete, false);
});
