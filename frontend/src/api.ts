// Cliente de la API + tipos compartidos con el backend.
import { parseLocalDateTime, setServerOffset } from './dates';

const BASE = (import.meta.env.VITE_API_URL ?? '').replace(/\/+$/, '');
const TOKEN_KEY = 'pulsia.token';

export const tokenStore = {
  get: () => localStorage.getItem(TOKEN_KEY),
  set: (t: string) => localStorage.setItem(TOKEN_KEY, t),
  clear: () => localStorage.removeItem(TOKEN_KEY),
};

export class ApiError extends Error {
  constructor(public status: number, message: string, public fieldErrors?: Record<string, string>) {
    super(message);
  }
}

let onUnauthorized: () => void = () => {};
export const setUnauthorizedHandler = (fn: () => void) => (onUnauthorized = fn);

async function request<T>(method: string, path: string, body?: unknown): Promise<T> {
  const headers: Record<string, string> = {};
  const token = tokenStore.get();
  if (token) headers.Authorization = `Bearer ${token}`;
  if (body !== undefined) headers['Content-Type'] = 'application/json';

  const res = await fetch(`${BASE}${path}`, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
  });

  if (res.status === 401 && token) onUnauthorized();
  if (!res.ok) {
    let message = `Error ${res.status}`;
    let fieldErrors: Record<string, string> | undefined;
    try {
      const data = await res.json();
      message = data.detail ?? message;
      fieldErrors = data.errors;
    } catch {
      /* sin cuerpo */
    }
    throw new ApiError(res.status, message, fieldErrors);
  }
  return res.status === 204 ? (undefined as T) : res.json();
}

export const api = {
  get: <T>(p: string) => request<T>('GET', p),
  post: <T>(p: string, b?: unknown) => request<T>('POST', p, b),
  put: <T>(p: string, b?: unknown) => request<T>('PUT', p, b),
  patch: <T>(p: string, b?: unknown) => request<T>('PATCH', p, b),
  del: (p: string) => request<void>('DELETE', p),
};

/** Sincroniza "hoy" y "ahora" con la hora del servidor (no bloquea si falla). */
export async function syncServerClock(timeoutMs = 1500) {
  const ctrl = new AbortController();
  const timer = setTimeout(() => ctrl.abort(), timeoutMs);
  try {
    const t0 = Date.now();
    const res = await fetch(`${BASE}/api/time`, { signal: ctrl.signal });
    const t1 = Date.now();
    if (!res.ok) return;
    const { now } = (await res.json()) as { now: string };
    setServerOffset(parseLocalDateTime(now).getTime() - (t0 + t1) / 2);
  } catch {
    /* sin conexión: se usa la hora del dispositivo */
  } finally {
    clearTimeout(timer);
  }
}

// ---------- Tipos ----------
export type MealType = 'BREAKFAST' | 'LUNCH' | 'SNACK' | 'DINNER' | 'COLLATION';

export const MEAL_LABELS: Record<MealType, string> = {
  BREAKFAST: 'Desayuno',
  LUNCH: 'Almuerzo',
  SNACK: 'Merienda',
  DINNER: 'Cena',
  COLLATION: 'Colación',
};

export interface UserSettings {
  bpReminderTime?: string | null; glucoseReminderTime?: string | null;
  targetSystolic?: number | null; targetDiastolic?: number | null;
  targetGlucoseFasting?: number | null; targetGlucoseAfterMeal?: number | null;
}
export interface User { id: number; email: string; name: string; telegramLinked: boolean; settings?: UserSettings }
export interface AuthResponse { token: string; user: User }

export interface DietEntry { id: number; date: string; mealType: MealType; description: string; completed: boolean }
export interface Study { id: number; date: string; time: string; name: string; notes?: string | null; completed: boolean }
export interface Appointment {
  id: number; date: string; time: string; doctor: string;
  specialty?: string | null; location?: string | null; notes?: string | null; completed: boolean;
}
export interface Medication {
  id: number; name: string; dose: string; times: string[];
  startDate: string; endDate?: string | null; active: boolean; notes?: string | null;
}
export interface DayAdherence { date: string; taken: number; due: number; missed: Dose[] }
export interface Dose {
  medicationId: number; name: string; dose: string; date: string; time: string;
  taken: boolean; takenAt?: string | null;
}
export interface DayView {
  date: string; dayOfWeek: string; today: boolean;
  diet: DietEntry[]; studies: Study[]; appointments: Appointment[]; medications: Dose[];
}
export interface WeekView { weekStart: string; weekEnd: string; today: string; days: DayView[] }
export interface Dashboard {
  today: string; weekStart: string; weekEnd: string; todayView: DayView;
  upcomingAppointments: Appointment[]; pendingStudies: Study[];
  dosesTaken: number; dosesTotal: number; telegramLinked: boolean;
  latestBloodPressure?: BloodPressure | null; latestGlucose?: Glucose | null;
}

export type GlucoseMoment = 'FASTING' | 'BEFORE_MEAL' | 'AFTER_MEAL' | 'BEDTIME' | 'OTHER';

export const MOMENT_LABELS: Record<GlucoseMoment, string> = {
  FASTING: 'Ayunas',
  BEFORE_MEAL: 'Pre-comida',
  AFTER_MEAL: 'Post-comida',
  BEDTIME: 'Antes de dormir',
  OTHER: 'Otro',
};

/** measuredAt: fecha y hora local 'YYYY-MM-DDTHH:mm:ss' */
export interface BloodPressure { id: number; systolic: number; diastolic: number; measuredAt: string; notes?: string | null }
export interface Glucose { id: number; value: number; measuredAt: string; moment?: GlucoseMoment | null; notes?: string | null }
export interface TelegramStatus { linked: boolean; botConfigured: boolean; botUsername?: string | null }

// ---------- Acciones frecuentes ----------
export const setDoseTaken = (d: Dose, taken: boolean) =>
  api.put<Dose>(`/api/medications/${d.medicationId}/doses`, { date: d.date, time: d.time, taken });
