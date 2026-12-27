// Helpers de signos vitales: fechas con hora y referencias orientativas.
import { MOMENT_LABELS, type BloodPressure, type Glucose, type GlucoseMoment, type UserSettings } from './api';
import type { RefLine } from './components/TrendChart';
import { DAY_SHORT, addDays, nowDate, parseISO, parseLocalDateTime, shortDate, todayISO, toISO } from './dates';

const pad = (n: number) => String(n).padStart(2, '0');

/** 'YYYY-MM-DDTHH:mm' de ahora, para precargar <input type="datetime-local">. */
export const nowLocalInput = () => {
  const d = nowDate();
  return `${toISO(d)}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
};

/** Recorta '...:ss' para el input. */
export const toInputValue = (measuredAt: string) => measuredAt.slice(0, 16);

/** Milisegundos de una fecha-hora local sin zona. */
export const toMillis = (measuredAt: string) => parseLocalDateTime(measuredAt).getTime();

export const datePart = (measuredAt: string) => measuredAt.slice(0, 10);
export const timePart = (measuredAt: string) => measuredAt.slice(11, 16);

/** "Hoy", "Ayer" o "mié 16 dic" */
export const dayLabel = (iso: string) => {
  const today = todayISO();
  if (iso === today) return 'Hoy';
  if (iso === addDays(today, -1)) return 'Ayer';
  const d = parseISO(iso);
  return `${DAY_SHORT[(d.getDay() + 6) % 7].toLowerCase()} ${shortDate(iso)}`;
};

/** "Hoy 06:45", "Ayer 21:30", "mié 16 dic 08:00" */
export const whenLabel = (measuredAt: string) => `${dayLabel(datePart(measuredAt))} ${timePart(measuredAt)}`;

// ---------- Referencias ----------
// Si la persona cargó objetivos indicados por su médico, se usan esos. Si no, referencias
// orientativas para adultos. En ningún caso reemplazan la indicación médica.

export type Level = 'low' | 'good' | 'warning' | 'serious' | 'critical';
export interface Status { level: Level; label: string }

const ICON: Record<Level, string> = { low: '↓', good: '✓', warning: '!', serious: '!!', critical: '⚠' };
export const statusIcon = (s: Status) => ICON[s.level];

/** Objetivo de presión, si está completo. */
export const pressureTarget = (t?: UserSettings | null) =>
  t?.targetSystolic && t?.targetDiastolic ? { systolic: t.targetSystolic, diastolic: t.targetDiastolic } : null;

/** Objetivo de glucosa (máximo) según el momento: en ayunas / antes de comer, o el resto. */
export const glucoseTarget = (moment: Glucose['moment'], t?: UserSettings | null) => {
  const fasting = moment === 'FASTING' || moment === 'BEFORE_MEAL';
  return (fasting ? t?.targetGlucoseFasting : t?.targetGlucoseAfterMeal) ?? null;
};

export function pressureStatus(sys: number, dia: number, targets?: UserSettings | null): Status {
  // Valores de alarma: siempre se marcan, haya objetivo o no
  if (sys >= 180 || dia >= 110) return { level: 'critical', label: 'Muy alta' };
  if (sys < 90 || dia < 60) return { level: 'low', label: 'Baja' };
  // Alta (≥ 140/90) se marca siempre: un objetivo propio no la convierte en "sobre tu objetivo"
  if (sys >= 140 || dia >= 90) return { level: 'serious', label: 'Alta' };
  const target = pressureTarget(targets);
  if (target) {
    return sys > target.systolic || dia > target.diastolic
      ? { level: 'warning', label: 'Sobre tu objetivo' }
      : { level: 'good', label: 'En tu objetivo' };
  }
  if (sys >= 120 || dia >= 80) return { level: 'warning', label: 'Elevada' };
  return { level: 'good', label: 'Normal' };
}

export function glucoseStatus(value: number, moment?: Glucose['moment'], targets?: UserSettings | null): Status {
  if (value < 70) return { level: 'low', label: 'Baja' };
  if (value >= 300) return { level: 'critical', label: 'Muy alta' };
  const fasting = moment === 'FASTING' || moment === 'BEFORE_MEAL';
  const [elevated, high] = fasting ? [100, 126] : [140, 200];
  // Alta se marca siempre, haya objetivo o no
  if (value >= high) return { level: 'serious', label: 'Alta' };
  const target = glucoseTarget(moment ?? null, targets);
  if (target) {
    return value > target ? { level: 'warning', label: 'Sobre tu objetivo' } : { level: 'good', label: 'En tu objetivo' };
  }
  if (value >= elevated) return { level: 'warning', label: 'Elevada' };
  return { level: 'good', label: 'Normal' };
}

export const bpStatus = (r: BloodPressure, targets?: UserSettings | null) =>
  pressureStatus(r.systolic, r.diastolic, targets);

// ---------- Historial: períodos, promedios y agrupado ----------

export const RANGES = [
  { days: 7, label: '7 días', period: 'los últimos 7 días' },
  { days: 30, label: '30 días', period: 'los últimos 30 días' },
  { days: 90, label: '3 meses', period: 'los últimos 3 meses' },
  { days: 365, label: '1 año', period: 'el último año' },
];

const MOMENTS = Object.keys(MOMENT_LABELS) as GlucoseMoment[];

/** Promedio por momento del día: ayunas y post-comida no se comparan entre sí. */
export function averageByMoment(items: Glucose[]) {
  const groups = new Map<GlucoseMoment | null, number[]>();
  for (const r of items) {
    const k = r.moment ?? null;
    groups.set(k, [...(groups.get(k) ?? []), r.value]);
  }
  return [...MOMENTS, null]
    .filter((m) => groups.has(m))
    .map((m) => ({ moment: m, label: m ? MOMENT_LABELS[m] : 'Sin indicar', avg: avg(groups.get(m)!), count: groups.get(m)!.length }));
}

/** Líneas de referencia de glucosa: los objetivos propios o las referencias generales. */
/** Líneas de referencia de presión: el objetivo propio o las referencias generales. */
export function pressureRefs(t?: UserSettings | null): RefLine[] {
  const target = pressureTarget(t);
  return target
    ? [{ value: target.systolic, label: 'Tu objetivo máx' }, { value: target.diastolic, label: 'Tu objetivo mín' }]
    : [{ value: 120, label: 'Ref. máx' }, { value: 80, label: 'Ref. mín' }];
}

/** `byMoment`: sin objetivos, muestra las referencias de ayunas (100) y post-comida (140) por separado. */
export function glucoseRefs(t?: UserSettings | null, byMoment = false): RefLine[] {
  const refs: RefLine[] = [{ value: 70, label: 'Ref. baja' }];
  if (t?.targetGlucoseFasting) refs.push({ value: t.targetGlucoseFasting, label: 'Objetivo ayunas' });
  else if (byMoment) refs.push({ value: 100, label: 'Ref. ayunas' });
  if (t?.targetGlucoseAfterMeal) refs.push({ value: t.targetGlucoseAfterMeal, label: 'Objetivo post-comida' });
  else if (byMoment) refs.push({ value: 140, label: 'Ref. post-comida' });
  if (refs.length === 1) refs.push({ value: 140, label: 'Ref. alta' });
  return refs;
}

export const mediciones = (n: number) => `${n} ${n === 1 ? 'medición' : 'mediciones'}`;

export const avg = (xs: number[]) => Math.round(xs.reduce((a, b) => a + b, 0) / xs.length);

/** Agrupa por día manteniendo el orden (más reciente primero). */
export function byDay<T extends { measuredAt: string }>(items: T[]) {
  const groups: { date: string; items: T[] }[] = [];
  for (const it of items) {
    const d = datePart(it.measuredAt);
    if (groups.at(-1)?.date !== d) groups.push({ date: d, items: [] });
    groups.at(-1)!.items.push(it);
  }
  return groups;
}

// ---------- Resumen para el informe ----------

const LEVEL_ORDER: Level[] = ['low', 'good', 'warning', 'serious', 'critical'];
const SEVERITY: Record<Level, number> = { critical: 4, serious: 3, low: 2, warning: 1, good: 0 };

/** Cuántas mediciones cayeron en cada estado, de baja a muy alta (solo los estados presentes). */
export function statusCounts(statuses: Status[]) {
  return LEVEL_ORDER
    .map((level) => {
      const items = statuses.filter((s) => s.level === level);
      return { level, label: items[0]?.label ?? '', count: items.length };
    })
    .filter((c) => c.count > 0);
}

/** Mediciones fuera de rango (bajas, altas o muy altas), de la más grave a la menos; a igual gravedad, la más reciente. */
export function outliers<T extends { measuredAt: string }>(items: T[], status: (x: T) => Status) {
  return items
    .map((item) => ({ item, status: status(item) }))
    .filter(({ status: s }) => s.level === 'low' || s.level === 'serious' || s.level === 'critical')
    .sort((a, b) => SEVERITY[b.status.level] - SEVERITY[a.status.level] || b.item.measuredAt.localeCompare(a.item.measuredAt));
}

/** Promedio de presión por franja: mañana (antes de las 12) y tarde/noche. Solo si hay de las dos. */
export function pressureByTimeOfDay(items: BloodPressure[]) {
  const morning = items.filter((r) => Number(timePart(r.measuredAt).slice(0, 2)) < 12);
  const later = items.filter((r) => Number(timePart(r.measuredAt).slice(0, 2)) >= 12);
  if (!morning.length || !later.length) return null;
  const summary = (xs: BloodPressure[]) => ({
    systolic: avg(xs.map((r) => r.systolic)), diastolic: avg(xs.map((r) => r.diastolic)), count: xs.length,
  });
  return { morning: summary(morning), later: summary(later) };
}
