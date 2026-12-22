import { defineConfig, devices } from '@playwright/test';

// Serve the already-built frontend on loopback for synthetic visual review.
export default defineConfig({
  testDir: './visual-prototype',
  outputDir: './test-results/go-visual-preview-results',
  workers: 1,
  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'], browserName: 'chromium' } }],
  use: { baseURL: 'http://127.0.0.1:5173' },
  webServer: {
    command: 'npm run preview -- --host 127.0.0.1 --port 5173 --strictPort',
    url: 'http://127.0.0.1:5173',
    reuseExistingServer: false,
    timeout: 30_000,
  },
});
