import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter } from 'react-router-dom';
import { App } from './App';
import { AuthProvider } from './hooks/useAuth';
import { CompanyProvider } from './hooks/useCompany';
import { ErrorBoundary } from './components/ErrorBoundary';
import { acordarServidor } from './api/acordarServidor';
import { iniciarMonitoramento } from './lib/monitoramento';
import './index.css';

acordarServidor();
iniciarMonitoramento();

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <ErrorBoundary>
      <BrowserRouter>
        <AuthProvider>
          <CompanyProvider>
            <App />
          </CompanyProvider>
        </AuthProvider>
      </BrowserRouter>
    </ErrorBoundary>
  </StrictMode>,
);
