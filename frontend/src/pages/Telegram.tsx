import { Link } from 'react-router-dom';
import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { api, type TelegramStatus } from '../api';
import { useAuth } from '../auth';
import Field from '../components/Field';
import { useSubmit } from '../components/useSubmit';

export default function Telegram() {
  const { refresh } = useAuth();
  const [status, setStatus] = useState<TelegramStatus | null>(null);
  const [code, setCode] = useState('');
  const { busy, error, run } = useSubmit();

  const load = useCallback(() => {
    api.get<TelegramStatus>('/api/telegram/status').then(setStatus);
  }, []);
  useEffect(load, [load]);

  const link = (e: FormEvent) => {
    e.preventDefault();
    run(async () => {
      setStatus(await api.post<TelegramStatus>('/api/telegram/link', { code }));
      setCode('');
      refresh();
    });
  };

  const unlink = () =>
    run(async () => {
      await api.del('/api/telegram/link');
      load();
      refresh();
    });

  if (!status) return <p className="muted center">Cargando…</p>;

  const botUrl = status.botUsername ? `https://t.me/${status.botUsername}` : null;

  return (
    <div className="stack">
      <h1 className="page-title">Recordatorios por Telegram</h1>

      {!status.botConfigured && (
        <p className="banner warn">
          El bot está apagado en el servidor (falta TELEGRAM_BOT_TOKEN o TELEGRAM_MODE está en disabled). Podés
          vincular igual, pero no vas a recibir mensajes hasta que se active.
        </p>
      )}

      {status.linked ? (
        <section className="card">
          <h3>✅ Tu cuenta está vinculada</h3>
          <p className="muted small">
            Te llegan avisos de cada toma de medicación y de tus estudios y turnos (1 hora antes). Cada mensaje tiene un
            botón “✅ Hecho” para marcarlo sin abrir la app.
          </p>
          <button className="btn danger" onClick={unlink} disabled={busy}>Desvincular</button>
        </section>
      ) : null}

      {status.linked ? (
        <section className="card">
          <h3>🩺 Cargá tus mediciones escribiéndole al bot</h3>
          <p className="muted small">Mandale un mensaje con el valor y queda registrado con la fecha y hora de ese momento:</p>
          <ul className="examples">
            <li><code>120/80</code> presión</li>
            <li><code>118/92 en reposo</code> presión con nota</li>
            <li><code>95 ayunas</code> glucosa en ayunas</li>
            <li><code>140 post comida</code> glucosa después de comer</li>
          </ul>
          <p className="muted small">
            También podés pedirle que te recuerde medirte todos los días, desde <Link to="/cuenta">Cuenta</Link>.
          </p>
        </section>
      ) : (
        <section className="card">
          <ol className="steps">
            <li>
              Abrí el bot en Telegram
              {botUrl ? (
                <a className="btn primary small" href={botUrl} target="_blank" rel="noreferrer">
                  Abrir @{status.botUsername}
                </a>
              ) : (
                <span className="muted small"> (pedile el nombre del bot a quien administra la app)</span>
              )}
            </li>
            <li>Tocá <strong>Iniciar</strong> o escribile <code>/start</code>.</li>
            <li>El bot te responde con un código de 6 caracteres. Pegalo acá:</li>
          </ol>
          <form onSubmit={link} className="form">
            <Field label="Código">
              <input value={code} onChange={(e) => setCode(e.target.value.toUpperCase())} required maxLength={12}
                placeholder="Ej: K7P2QX" className="code-input" autoCapitalize="characters" autoComplete="one-time-code" />
            </Field>
            {error && <p className="error">{error}</p>}
            <button className="btn primary block" disabled={busy || code.trim().length < 4}>
              {busy ? 'Vinculando…' : 'Vincular'}
            </button>
          </form>
        </section>
      )}
    </div>
  );
}
