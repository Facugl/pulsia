// Fechas como strings 'YYYY-MM-DD' (sin zona horaria) para evitar corrimientos.

const pad = (n: number) => String(n).padStart(2, '0');

export const toISO = (d: Date) => `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;

export const parseISO = (s: string) => {
  const [y, m, d] = s.split('-').map(Number);
  return new Date(y, m - 1, d);
};

export const addDays = (iso: string, days: number) => {
  const d = parseISO(iso);
  d.setDate(d.getDate() + days);
  return toISO(d);
};

// ---------- Hora del servidor ----------
// "Hoy" y "ahora" siguen la zona de la app (APP_TIMEZONE), la misma que usan los recordatorios,
// aunque el celular esté en otra zona o con el reloj corrido. El desfase se calcula al iniciar.
let serverOffsetMs = 0;

export const setServerOffset = (ms: number) => {
  // Diferencias de segundos no importan; así evitamos saltos por la latencia de la red
  serverOffsetMs = Math.abs(ms) < 60_000 ? 0 : ms;
};

/** Fecha/hora actual expresada como "hora de pared" de la zona de la app. */
export const nowDate = () => new Date(Date.now() + serverOffsetMs);

/** Interpreta 'YYYY-MM-DDTHH:mm[:ss]' como hora local, sin zona. */
export const parseLocalDateTime = (s: string) => {
  const [date, time = '00:00:00'] = s.split('T');
  const d = parseISO(date);
  const [h, m, sec = 0] = time.split(':').map(Number);
  d.setHours(h, m, sec, 0);
  return d;
};

export const todayISO = () => toISO(nowDate());

export const hhmm = (t: string) => t.slice(0, 5);

export const DAY_SHORT = ['Lun', 'Mar', 'Mié', 'Jue', 'Vie', 'Sáb', 'Dom'];
const DAY_LONG = ['domingo', 'lunes', 'martes', 'miércoles', 'jueves', 'viernes', 'sábado'];
const MONTHS = ['enero', 'febrero', 'marzo', 'abril', 'mayo', 'junio', 'julio', 'agosto', 'septiembre',
  'octubre', 'noviembre', 'diciembre'];
const MONTHS_SHORT = ['ene', 'feb', 'mar', 'abr', 'may', 'jun', 'jul', 'ago', 'sep', 'oct', 'nov', 'dic'];

/** "miércoles 16 de diciembre" */
export const longDate = (iso: string) => {
  const d = parseISO(iso);
  return `${DAY_LONG[d.getDay()]} ${d.getDate()} de ${MONTHS[d.getMonth()]}`;
};

/** "16 dic" */
export const shortDate = (iso: string) => {
  const d = parseISO(iso);
  return `${d.getDate()} ${MONTHS_SHORT[d.getMonth()]}`;
};

/** "Hoy", "Mañana" o "vie 18 dic" */
export const relativeDay = (iso: string, today: string) => {
  if (iso === today) return 'Hoy';
  if (iso === addDays(today, 1)) return 'Mañana';
  const d = parseISO(iso);
  return `${DAY_SHORT[(d.getDay() + 6) % 7].toLowerCase()} ${shortDate(iso)}`;
};
