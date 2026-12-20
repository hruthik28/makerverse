import { expect, test } from '@playwright/test';
import { createAuthPacer } from './auth-pacing';

test('shared auth pacing separates concurrent contexts without mixing scopes', async () => {
  let clock = 0;
  const pace = createAuthPacer(() => clock, async ms => { clock += ms; });
  const registrationTimes: number[] = [];
  await Promise.all(Array.from({ length: 31 }, async () => {
    await pace('registrations');
    registrationTimes.push(clock);
  }));
  expect(registrationTimes).toHaveLength(31);
  expect(registrationTimes.at(-1)! - registrationTimes[0]).toBeGreaterThanOrEqual(63_000);
  const before = clock;
  await pace('csrf');
  expect(clock).toBe(before);
  await pace('csrf');
  expect(clock - before).toBeGreaterThanOrEqual(2100);
});
