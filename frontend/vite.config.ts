import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// Tipado mínimo del evento del proxy (evita sumar @types/node solo para esto)
type ProxyEvents = { on(event: 'proxyReq', cb: (req: { removeHeader(name: string): void }) => void): void };

// En desarrollo, /api se redirige al backend en localhost:8080 (sin problemas de CORS).
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    host: true,
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        // Mismo origen vía proxy: sin Origin, el backend acepta también http://<IP-de-tu-PC>:5173
        configure: (proxy) => (proxy as unknown as ProxyEvents).on('proxyReq', (req) => req.removeHeader('origin')),
      },
    },
  },
});
