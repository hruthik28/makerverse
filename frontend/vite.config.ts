import { defineConfig, loadEnv } from 'vite';
import react from '@vitejs/plugin-react';
import { disposableBrickExportUiEnabled, disposableListingUiEnabled } from './src/projects/listingFeature.ts';

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, '.', 'MAKERVERSE_');
  const productionStudiosUi = process.env.MAKERVERSE_PRODUCTION_STUDIOS_UI === 'true';
  if (productionStudiosUi && process.env.MAKERVERSE_PERSISTENT_ACCEPTANCE_UI === 'true') {
    throw new Error('Select only one studio UI environment.');
  }
  const guestUiEnabled = process.env.MAKERVERSE_GUEST_UI_ENABLED === 'true';
  if (productionStudiosUi && guestUiEnabled) throw new Error('Guest UI is limited to local demonstration.');
  const persistentAcceptanceUi = productionStudiosUi || process.env.MAKERVERSE_PERSISTENT_ACCEPTANCE_UI === 'true';
  const listingUiEnabled = persistentAcceptanceUi || disposableListingUiEnabled(
    process.env.MAKERVERSE_E2E_PROJECT,
    process.env.MAKERVERSE_PROJECT_LISTING_UI_ENABLED,
  );
  const brickExportUiEnabled = persistentAcceptanceUi || disposableBrickExportUiEnabled(
    process.env.MAKERVERSE_E2E_PROJECT,
    process.env.MAKERVERSE_BRICK_SAVED_EXPORT_UI_ENABLED,
  );
  const requestedPageSize = Number.parseInt(process.env.MAKERVERSE_PROJECT_LISTING_TEST_PAGE_SIZE ?? '20', 10);
  const projectListingPageSize = listingUiEnabled && Number.isInteger(requestedPageSize)
    && requestedPageSize >= 1 && requestedPageSize <= 100 ? requestedPageSize : 20;
  return {
    plugins: [react()],
    define: {
      __MAKERVERSE_GUEST_UI_ENABLED__: JSON.stringify(guestUiEnabled),
      __MAKERVERSE_PERSISTENT_ACCEPTANCE_UI__: JSON.stringify(persistentAcceptanceUi),
      __MAKERVERSE_PRODUCTION_STUDIOS_UI__: JSON.stringify(productionStudiosUi),
      __MAKERVERSE_DISPOSABLE_LISTING_UI_ENABLED__: JSON.stringify(listingUiEnabled),
      __MAKERVERSE_DISPOSABLE_BRICK_EXPORT_UI_ENABLED__: JSON.stringify(brickExportUiEnabled),
      __MAKERVERSE_PROJECT_LIST_PAGE_SIZE__: JSON.stringify(projectListingPageSize),
    },
    server: {
      proxy: {
        '/api/v1': {
          target: env.MAKERVERSE_API_TARGET ?? 'http://127.0.0.1:8080',
          changeOrigin: false,
        },
      },
    },
  };
});
