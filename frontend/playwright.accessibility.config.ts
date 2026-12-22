import { defineConfig, devices } from '@playwright/test';
import base from './playwright.config';

// Opt-in, standalone prototype checks. Live authenticated journeys require the disposable stack.
export default defineConfig(base, {
  testMatch: ['**/accessibility.spec.ts', '**/accessibility-preferences.spec.ts'],
  projects: [
    { name: 'chromium', use: { ...devices['Desktop Chrome'], browserName: 'chromium' } },
    { name: 'firefox', use: { ...devices['Desktop Firefox'], browserName: 'firefox' } },
    { name: 'webkit', use: { ...devices['Desktop Safari'], browserName: 'webkit' } },
  ],
});
