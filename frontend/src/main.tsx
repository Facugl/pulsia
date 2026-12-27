import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter } from 'react-router-dom';
import App from './App';
import { syncServerClock } from './api';
import { AuthProvider } from './auth';
import { applyTheme } from './theme';
import './styles.css';

applyTheme();

// Antes de dibujar, alinear "hoy" con la hora del servidor (máx. 1,5 s de espera)
syncServerClock().finally(() => {
  createRoot(document.getElementById('root')!).render(
    <StrictMode>
      <BrowserRouter>
        <AuthProvider>
          <App />
        </AuthProvider>
      </BrowserRouter>
    </StrictMode>,
  );
});
