import { useEffect, useState } from 'react';

const ARMED_MS = 4000;

/**
 * Botón "Eliminar" en dos pasos: el primer toque pide confirmación y el segundo borra.
 * Si no se confirma en unos segundos, vuelve al estado normal.
 */
export default function DeleteButton({ onConfirm, disabled, label = 'Eliminar' }:
  { onConfirm: () => void; disabled?: boolean; label?: string }) {
  const [armed, setArmed] = useState(false);

  useEffect(() => {
    if (!armed) return;
    const id = setTimeout(() => setArmed(false), ARMED_MS);
    return () => clearTimeout(id);
  }, [armed]);

  return (
    <button type="button" className={armed ? 'btn danger armed' : 'btn danger'} disabled={disabled}
      aria-live="polite"
      onClick={() => (armed ? onConfirm() : setArmed(true))}>
      {armed ? '¿Seguro? Tocá de nuevo' : label}
    </button>
  );
}
