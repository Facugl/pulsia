import { useEffect, useRef, useState } from 'react';
import { todayISO } from '../dates';

const PERIODIC_MS = 5 * 60_000;
const DAY_CHECK_MS = 60_000;
const MIN_GAP_MS = 2_000;

/**
 * Vuelve a cargar los datos cuando la pestaña o la app vuelve a primer plano, cada 5 minutos
 * mientras está visible, y apenas cambia el día. Devuelve la fecha de hoy (YYYY-MM-DD), que se
 * actualiza a medianoche para que la pantalla se vuelva a dibujar con el día nuevo.
 */
export function useAutoRefresh(load: () => void) {
  const [today, setToday] = useState(todayISO);
  const loadRef = useRef(load);
  loadRef.current = load;
  const last = useRef(Date.now());

  useEffect(() => {
    const refresh = () => {
      if (document.visibilityState !== 'visible' || Date.now() - last.current < MIN_GAP_MS) return;
      last.current = Date.now();
      setToday(todayISO()); // si cambió el día, el componente se redibuja
      loadRef.current();
    };
    const onVisible = () => document.visibilityState === 'visible' && refresh();

    document.addEventListener('visibilitychange', onVisible);
    window.addEventListener('focus', refresh);
    const periodic = setInterval(refresh, PERIODIC_MS);
    const dayCheck = setInterval(() => {
      if (todayISO() !== today) refresh();
    }, DAY_CHECK_MS);

    return () => {
      document.removeEventListener('visibilitychange', onVisible);
      window.removeEventListener('focus', refresh);
      clearInterval(periodic);
      clearInterval(dayCheck);
    };
  }, [today]);

  return today;
}
