import { useState, type FormEvent } from 'react';
import { api } from '../api';
import { useAuth } from '../auth';
import Field from '../components/Field';
import { useSubmit } from '../components/useSubmit';

type Mode = 'login' | 'register' | 'reset';

/** Recuperar la contraseña con un código que llega al Telegram vinculado. */
function ResetPassword({ initialEmail, onDone }: { initialEmail: string; onDone: () => void }) {
  const { login } = useAuth();
  const [step, setStep] = useState<'email' | 'code'>('email');
  const [email, setEmail] = useState(initialEmail);
  const [code, setCode] = useState('');
  const [password, setPassword] = useState('');
  const { busy, error, fieldErrors, run } = useSubmit();

  const requestCode = (e: FormEvent) => {
    e.preventDefault();
    run(async () => {
      await api.post('/api/auth/password-reset/request', { email });
      setStep('code');
    });
  };

  const confirm = (e: FormEvent) => {
    e.preventDefault();
    run(async () => {
      await api.post('/api/auth/password-reset/confirm', { email, code: code.trim(), newPassword: password });
      await login(email, password);
    });
  };

  return step === 'email' ? (
    <form onSubmit={requestCode} className="form">
      <p className="muted small">
        Te mandamos un código de 6 números al Telegram vinculado a tu cuenta.
      </p>
      <Field label="Email" error={fieldErrors.email}>
        <input type="email" value={email} onChange={(e) => setEmail(e.target.value)} required autoComplete="email" autoFocus />
      </Field>
      {error && <p className="error">{error}</p>}
      <button className="btn primary block" disabled={busy}>{busy ? 'Un momento…' : 'Enviarme el código'}</button>
      <button type="button" className="link" onClick={onDone}>Volver a ingresar</button>
    </form>
  ) : (
    <form onSubmit={confirm} className="form">
      <p className="banner">
        Si la cuenta existe y tiene Telegram vinculado, ya te llegó el código. Vence en 15 minutos.
      </p>
      <Field label="Código" error={fieldErrors.code}>
        <input className="code-input" value={code} onChange={(e) => setCode(e.target.value)} required inputMode="numeric"
          pattern="\d{6}" maxLength={6} autoComplete="one-time-code" autoFocus />
      </Field>
      <Field label="Contraseña nueva" error={fieldErrors.newPassword}>
        <input type="password" value={password} onChange={(e) => setPassword(e.target.value)} required minLength={8}
          autoComplete="new-password" />
      </Field>
      {error && <p className="error">{error}</p>}
      <button className="btn primary block" disabled={busy}>{busy ? 'Un momento…' : 'Cambiar contraseña e ingresar'}</button>
      <p className="muted small">
        ¿No te llegó? Si nunca vinculaste Telegram, pedile a quien administra la app que te ayude.
      </p>
      <button type="button" className="link" onClick={() => setStep('email')}>Pedir otro código</button>
    </form>
  );
}

export default function Login() {
  const { login, register } = useAuth();
  const [mode, setMode] = useState<Mode>('login');
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const { busy, error, fieldErrors, run } = useSubmit();

  const submit = (e: FormEvent) => {
    e.preventDefault();
    run(() => (mode === 'login' ? login(email, password) : register(name, email, password)));
  };

  return (
    <div className="auth-page">
      <div className="auth-card">
        <div className="auth-logo">❤️</div>
        <h1>Pulsia</h1>
        <p className="muted">Tu dieta, medicación, estudios, turnos y mediciones, con recordatorios por Telegram.</p>

        {mode === 'reset' ? (
          <>
            <h2 className="small-title">Recuperar contraseña</h2>
            <ResetPassword initialEmail={email} onDone={() => setMode('login')} />
          </>
        ) : (
          <>
            <div className="segmented wide">
              <button type="button" className={mode === 'login' ? 'seg active' : 'seg'} onClick={() => setMode('login')}>
                Ingresar
              </button>
              <button type="button" className={mode === 'register' ? 'seg active' : 'seg'} onClick={() => setMode('register')}>
                Crear cuenta
              </button>
            </div>

            <form onSubmit={submit} className="form">
              {mode === 'register' && (
                <Field label="Nombre" error={fieldErrors.name}>
                  <input value={name} onChange={(e) => setName(e.target.value)} required autoComplete="name" />
                </Field>
              )}
              <Field label="Email" error={fieldErrors.email}>
                <input type="email" value={email} onChange={(e) => setEmail(e.target.value)} required autoComplete="email" />
              </Field>
              <Field label="Contraseña" error={fieldErrors.password}>
                <input type="password" value={password} onChange={(e) => setPassword(e.target.value)} required
                  minLength={mode === 'register' ? 8 : undefined}
                  autoComplete={mode === 'login' ? 'current-password' : 'new-password'} />
              </Field>
              {error && <p className="error">{error}</p>}
              <button className="btn primary block" disabled={busy}>
                {busy ? 'Un momento…' : mode === 'login' ? 'Ingresar' : 'Crear cuenta'}
              </button>
              {mode === 'login' && (
                <button type="button" className="link" onClick={() => setMode('reset')}>¿Olvidaste tu contraseña?</button>
              )}
            </form>
          </>
        )}
      </div>
    </div>
  );
}
