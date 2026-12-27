import { useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { api, type AuthResponse, type User, type UserSettings } from '../api';
import { useAuth } from '../auth';
import DeleteButton from '../components/DeleteButton';
import Field from '../components/Field';
import { useSubmit } from '../components/useSubmit';
import { hhmm } from '../dates';
import { getThemePref, setThemePref, type ThemePref } from '../theme';

const THEMES: { value: ThemePref; label: string }[] = [
  { value: 'auto', label: 'Automático' },
  { value: 'light', label: 'Claro' },
  { value: 'dark', label: 'Oscuro' },
];

const numOrNull = (s: string) => (s.trim() === '' ? null : Number(s));
const str = (n?: number | null) => (n == null ? '' : String(n));

/** Mensaje "Guardado ✓" que se va solo. */
function useSaved() {
  const [saved, setSaved] = useState(false);
  return { saved, flash: () => { setSaved(true); setTimeout(() => setSaved(false), 2500); } };
}

function Profile({ user }: { user: User }) {
  const { setUser } = useAuth();
  const [name, setName] = useState(user.name);
  const { busy, error, fieldErrors, run } = useSubmit();
  const { saved, flash } = useSaved();

  const submit = (e: FormEvent) => {
    e.preventDefault();
    run(async () => { setUser(await api.put<User>('/api/account/profile', { name })); flash(); });
  };

  return (
    <section className="card">
      <h3>👤 Perfil</h3>
      <form className="form" onSubmit={submit}>
        <Field label="Nombre" error={fieldErrors.name}>
          <input value={name} onChange={(e) => setName(e.target.value)} required maxLength={100} autoComplete="name" />
        </Field>
        <p className="muted small">Email: {user.email}</p>
        {error && <p className="error">{error}</p>}
        <button className="btn primary" disabled={busy || name.trim() === user.name}>{saved ? 'Guardado ✓' : 'Guardar'}</button>
      </form>
    </section>
  );
}

function Appearance() {
  const [theme, setTheme] = useState<ThemePref>(getThemePref);
  const choose = (t: ThemePref) => { setTheme(t); setThemePref(t); };
  return (
    <section className="card">
      <h3>🎨 Apariencia</h3>
      <div className="segmented wide" role="radiogroup" aria-label="Tema">
        {THEMES.map((t) => (
          <button key={t.value} type="button" role="radio" aria-checked={theme === t.value}
            className={theme === t.value ? 'seg active' : 'seg'} onClick={() => choose(t.value)}>
            {t.label}
          </button>
        ))}
      </div>
      <p className="muted small">"Automático" sigue el modo claro u oscuro de tu celular o computadora.</p>
    </section>
  );
}

function Settings({ user }: { user: User }) {
  const { setUser } = useAuth();
  const s: UserSettings = user.settings ?? {};
  const [bpOn, setBpOn] = useState(!!s.bpReminderTime);
  const [bpTime, setBpTime] = useState(s.bpReminderTime ? hhmm(s.bpReminderTime) : '08:00');
  const [glOn, setGlOn] = useState(!!s.glucoseReminderTime);
  const [glTime, setGlTime] = useState(s.glucoseReminderTime ? hhmm(s.glucoseReminderTime) : '07:30');
  const [sys, setSys] = useState(str(s.targetSystolic));
  const [dia, setDia] = useState(str(s.targetDiastolic));
  const [fasting, setFasting] = useState(str(s.targetGlucoseFasting));
  const [afterMeal, setAfterMeal] = useState(str(s.targetGlucoseAfterMeal));
  const { busy, error, fieldErrors, run } = useSubmit();
  const { saved, flash } = useSaved();

  const submit = (e: FormEvent) => {
    e.preventDefault();
    run(async () => {
      setUser(await api.put<User>('/api/account/settings', {
        bpReminderTime: bpOn ? bpTime : null,
        glucoseReminderTime: glOn ? glTime : null,
        targetSystolic: numOrNull(sys), targetDiastolic: numOrNull(dia),
        targetGlucoseFasting: numOrNull(fasting), targetGlucoseAfterMeal: numOrNull(afterMeal),
      }));
      flash();
    });
  };

  return (
    <form className="stack" onSubmit={submit}>
      <section className="card">
        <h3>⏰ Recordatorios de medición</h3>
        <p className="muted small">
          Todos los días a la hora elegida te escribo por Telegram, salvo que ese día ya hayas cargado la medición.
          Podés responder con los valores (por ejemplo, <code>120/80</code> o <code>95 ayunas</code>) y quedan registrados.
        </p>
        {!user.telegramLinked && (
          <Link to="/telegram" className="banner warn">🔔 Primero vinculá Telegram para recibir estos avisos →</Link>
        )}
        <div className="setting-row">
          <label className="switch">
            <input type="checkbox" checked={bpOn} onChange={(e) => setBpOn(e.target.checked)} />
            <span>Presión arterial</span>
          </label>
          <input type="time" value={bpTime} onChange={(e) => setBpTime(e.target.value)} disabled={!bpOn} required={bpOn}
            aria-label="Hora del recordatorio de presión" />
        </div>
        <div className="setting-row">
          <label className="switch">
            <input type="checkbox" checked={glOn} onChange={(e) => setGlOn(e.target.checked)} />
            <span>Glucosa</span>
          </label>
          <input type="time" value={glTime} onChange={(e) => setGlTime(e.target.value)} disabled={!glOn} required={glOn}
            aria-label="Hora del recordatorio de glucosa" />
        </div>
      </section>

      <section className="card">
        <h3>🎯 Mis objetivos</h3>
        <p className="muted small">
          Los valores que te indicó tu médico. Las mediciones se marcan como "En tu objetivo" o "Sobre tu objetivo".
          Dejalos vacíos para usar las referencias generales.
        </p>
        <div className="row">
          <Field label="Presión máxima" error={fieldErrors.targetSystolic}>
            <input type="number" inputMode="numeric" min={70} max={250} value={sys} placeholder="130"
              onChange={(e) => setSys(e.target.value)} />
          </Field>
          <Field label="Presión mínima" error={fieldErrors.targetDiastolic}>
            <input type="number" inputMode="numeric" min={40} max={150} value={dia} placeholder="80"
              onChange={(e) => setDia(e.target.value)} />
          </Field>
        </div>
        <div className="row">
          <Field label="Glucosa en ayunas (máx.)" error={fieldErrors.targetGlucoseFasting}>
            <input type="number" inputMode="numeric" min={50} max={400} value={fasting} placeholder="100"
              onChange={(e) => setFasting(e.target.value)} />
          </Field>
          <Field label="Glucosa post-comida (máx.)" error={fieldErrors.targetGlucoseAfterMeal}>
            <input type="number" inputMode="numeric" min={50} max={400} value={afterMeal} placeholder="140"
              onChange={(e) => setAfterMeal(e.target.value)} />
          </Field>
        </div>
        <p className="muted small">En mmHg y mg/dL. Los valores muy altos o muy bajos se marcan siempre.</p>
      </section>

      {error && <p className="error">{error}</p>}
      <button className="btn primary block" disabled={busy}>
        {busy ? 'Guardando…' : saved ? 'Guardado ✓' : 'Guardar recordatorios y objetivos'}
      </button>
    </form>
  );
}

function Password() {
  const { setSession } = useAuth();
  const [current, setCurrent] = useState('');
  const [next, setNext] = useState('');
  const { busy, error, fieldErrors, run } = useSubmit();
  const { saved, flash } = useSaved();

  const submit = (e: FormEvent) => {
    e.preventDefault();
    run(async () => {
      setSession(await api.put<AuthResponse>('/api/account/password', { currentPassword: current, newPassword: next }));
      setCurrent('');
      setNext('');
      flash();
    });
  };

  return (
    <section className="card">
      <h3>🔑 Contraseña</h3>
      <form className="form" onSubmit={submit}>
        <Field label="Contraseña actual" error={fieldErrors.currentPassword}>
          <input type="password" value={current} onChange={(e) => setCurrent(e.target.value)} required
            autoComplete="current-password" />
        </Field>
        <Field label="Contraseña nueva" error={fieldErrors.newPassword}>
          <input type="password" value={next} onChange={(e) => setNext(e.target.value)} required minLength={8}
            autoComplete="new-password" />
        </Field>
        <p className="muted small">Al cambiarla se cierra la sesión en tus otros dispositivos.</p>
        {error && <p className="error">{error}</p>}
        <button className="btn primary" disabled={busy}>{saved ? 'Contraseña cambiada ✓' : 'Cambiar contraseña'}</button>
      </form>
    </section>
  );
}

function DangerZone() {
  const { logout } = useAuth();
  const [password, setPassword] = useState('');
  const { busy, error, run } = useSubmit();

  const remove = () => run(async () => {
    await api.post('/api/account/delete', { password });
    logout();
  });

  return (
    <section className="card danger-zone">
      <h3>🗑️ Eliminar mi cuenta</h3>
      <p className="muted small">
        Se borran para siempre tu cuenta y todos tus datos: comidas, medicación, estudios, turnos y mediciones.
        No se puede deshacer.
      </p>
      <Field label="Tu contraseña, para confirmar">
        <input type="password" value={password} onChange={(e) => setPassword(e.target.value)} autoComplete="current-password" />
      </Field>
      {error && <p className="error">{error}</p>}
      <DeleteButton onConfirm={remove} disabled={busy || !password} label="Eliminar mi cuenta" />
    </section>
  );
}

export default function Account() {
  const { user, logout } = useAuth();
  if (!user) return null;
  return (
    <div className="stack">
      <h1 className="page-title">Cuenta</h1>
      <Profile user={user} />
      <Appearance />
      <Settings user={user} />
      <Password />
      <button className="btn block" onClick={logout}>Cerrar sesión</button>
      <DangerZone />
    </div>
  );
}
