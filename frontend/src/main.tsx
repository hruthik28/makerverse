import React from 'react';
import { createRoot } from 'react-dom/client';
import App from './App';
import { AppSessionProvider } from './auth/AppSession';
import './styles.css';
import './studio-workbench.css';

createRoot(document.getElementById('root')!).render(
  <React.StrictMode>
    <AppSessionProvider><App /></AppSessionProvider>
  </React.StrictMode>,
);
