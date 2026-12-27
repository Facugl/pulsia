import { useState } from 'react';
import { ApiError } from '../api';

/** Maneja estado de envío y errores de la API para formularios. */
export function useSubmit() {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});

  const run = async (fn: () => Promise<void>) => {
    setBusy(true);
    setError(null);
    setFieldErrors({});
    try {
      await fn();
    } catch (e) {
      if (e instanceof ApiError) {
        setError(e.message);
        setFieldErrors(e.fieldErrors ?? {});
      } else {
        setError('No se pudo conectar con el servidor');
      }
    } finally {
      setBusy(false);
    }
  };

  return { busy, error, fieldErrors, run };
}
