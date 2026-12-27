import { useCallback, useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { api, MEAL_LABELS, MOMENT_LABELS, setDoseTaken, type Dashboard as DashboardData } from '../api';
import { useAuth } from '../auth';
import Check from '../components/Check';
import StatusTag from '../components/StatusTag';
import { useAutoRefresh } from '../components/useAutoRefresh';
import { BloodPressureForm, GlucoseForm } from '../components/VitalsForms';
import { DAY_SHORT, hhmm, longDate, parseISO, relativeDay } from '../dates';
import { bpStatus, glucoseStatus, whenLabel } from '../vitals';

/** Resume en una frase lo que no hay: "Sin turnos ni estudios pendientes esta semana. No cargaste comidas para hoy." */
function emptySummary(noAppointments: boolean, noStudies: boolean, noDiet: boolean) {
  const weekly = [noAppointments && 'turnos', noStudies && 'estudios pendientes'].filter(Boolean).join(' ni ');
  return [weekly && `Sin ${weekly} esta semana.`, noDiet && 'No cargaste comidas para hoy.'].filter(Boolean).join(' ');
}

export default function Dashboard() {
  const { user } = useAuth();
  const targets = user?.settings;
  const [data, setData] = useState<DashboardData | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [adding, setAdding] = useState<'presion' | 'glucosa' | null>(null);

  const loaded = useRef(false);

  const load = useCallback(() => {
    api.get<DashboardData>('/api/dashboard')
      .then((d) => { loaded.current = true; setError(null); setData(d); })
      // Si falla una actualización en segundo plano, se mantiene lo que ya se ve
      .catch(() => { if (!loaded.current) setError('No se pudo cargar el resumen'); });
  }, []);
  useEffect(load, [load]);
  useAutoRefresh(load);

  if (error) return <p className="error">{error}</p>;
  if (!data) return <p className="muted center">Cargando…</p>;

  const today = data.todayView;
  const todayIdx = (parseISO(data.today).getDay() + 6) % 7;
  const pct = data.dosesTotal ? Math.round((data.dosesTaken / data.dosesTotal) * 100) : 0;
  const bp = data.latestBloodPressure;
  const gl = data.latestGlucose;
  const onSaved = () => { setAdding(null); load(); };
  const hasAppointments = data.upcomingAppointments.length > 0;
  const hasStudies = data.pendingStudies.length > 0;
  const hasDiet = today.diet.length > 0;
  const anyEmpty = !hasAppointments || !hasStudies || !hasDiet;

  return (
    <div className="stack">
      <div>
        <p className="muted small">¡Hola, {user?.name.split(' ')[0]}!</p>
        <h1 className="page-title capitalize">{longDate(data.today)}</h1>
      </div>

      {/* Indicador del día de la semana */}
      <div className="week-dots" aria-label="Días de la semana">
        {DAY_SHORT.map((d, i) => (
          <span key={d} className={i === todayIdx ? 'dot today' : i < todayIdx ? 'dot past' : 'dot'}>
            {d[0]}
          </span>
        ))}
      </div>

      {!data.telegramLinked && (
        <Link to="/telegram" className="banner">
          🔔 Vinculá Telegram para recibir los recordatorios en tu celular →
        </Link>
      )}

      <section className="card">
        <div className="card-header">
          <h3>💊 Medicación de hoy</h3>
          {data.dosesTotal > 0 && <span className="pill">{data.dosesTaken}/{data.dosesTotal}</span>}
        </div>
        {data.dosesTotal > 0 && (
          <div className="progress" aria-label={`${pct}% tomado`}>
            <div style={{ width: `${pct}%` }} />
          </div>
        )}
        {today.medications.length === 0 ? (
          <p className="muted small">No tenés tomas para hoy. <Link to="/medicacion">Cargar medicación</Link></p>
        ) : (
          <ul className="list">
            {today.medications.map((d) => (
              <li key={`${d.medicationId}-${d.time}`} className={d.taken ? 'item done' : 'item'}>
                <Check checked={d.taken} label={`Tomé ${d.name}`}
                  onChange={(v) => setDoseTaken(d, v).then(load)} />
                <div className="item-body">
                  <strong>{d.name}</strong>
                  <span className="muted small">{d.dose}</span>
                </div>
                <span className="time">{hhmm(d.time)}</span>
              </li>
            ))}
          </ul>
        )}
      </section>

      <section className="card">
        <div className="card-header">
          <h3>❤️ Signos vitales</h3>
          <Link to="/signos" className="small">Historial →</Link>
        </div>
        <div className="vitals-tiles">
          <div className="vital-tile">
            <span className="muted small">Presión</span>
            {bp ? (
              <>
                <strong className="vital-value">{bp.systolic}/{bp.diastolic} <span className="muted small">mmHg</span></strong>
                <StatusTag status={bpStatus(bp, targets)} />
                <span className="muted small">{whenLabel(bp.measuredAt)}</span>
              </>
            ) : <span className="muted small">Sin mediciones</span>}
            <button className="btn small" onClick={() => setAdding('presion')}>＋ Presión</button>
          </div>
          <div className="vital-tile">
            <span className="muted small">Glucosa</span>
            {gl ? (
              <>
                <strong className="vital-value">{gl.value} <span className="muted small">mg/dL</span></strong>
                <StatusTag status={glucoseStatus(gl.value, gl.moment, targets)} />
                <span className="muted small">
                  {whenLabel(gl.measuredAt)}{gl.moment && ` · ${MOMENT_LABELS[gl.moment]}`}
                </span>
              </>
            ) : <span className="muted small">Sin mediciones</span>}
            <button className="btn small" onClick={() => setAdding('glucosa')}>＋ Glucosa</button>
          </div>
        </div>
      </section>

      {data.upcomingAppointments.length > 0 && (
        <section className="card">
          <div className="card-header"><h3>🩺 Próximos turnos</h3></div>
          <ul className="list">
            {data.upcomingAppointments.map((a) => (
              <li key={a.id} className="item">
                <div className="when">
                  <span>{relativeDay(a.date, data.today)}</span>
                  <strong>{hhmm(a.time)}</strong>
                </div>
                <div className="item-body">
                  <strong>{a.doctor}</strong>
                  {a.specialty && <span className="muted small">{a.specialty}</span>}
                  {a.location && <span className="muted small">📍 {a.location}</span>}
                </div>
              </li>
            ))}
          </ul>
        </section>
      )}

      {data.pendingStudies.length > 0 && (
        <section className="card">
          <div className="card-header"><h3>🧪 Estudios pendientes</h3></div>
          <ul className="list">
            {data.pendingStudies.map((s) => (
              <li key={s.id} className="item">
                <div className="when">
                  <span>{relativeDay(s.date, data.today)}</span>
                  <strong>{hhmm(s.time)}</strong>
                </div>
                <div className="item-body">
                  <strong>{s.name}</strong>
                  {s.notes && <span className="muted small">📝 {s.notes}</span>}
                </div>
              </li>
            ))}
          </ul>
        </section>
      )}

      {today.diet.length > 0 && (
        <section className="card">
          <div className="card-header"><h3>🥗 Comidas de hoy</h3></div>
          <ul className="list">
            {today.diet.map((m) => (
              <li key={m.id} className={m.completed ? 'item done' : 'item'}>
                <Check checked={m.completed} label="Comida cumplida"
                  onChange={(v) => api.patch(`/api/diet/${m.id}/completed`, { completed: v }).then(load)} />
                <div className="item-body">
                  <span className="tag">{MEAL_LABELS[m.mealType]}</span>
                  <span>{m.description}</span>
                </div>
              </li>
            ))}
          </ul>
        </section>
      )}

      {/* Lo que no tiene nada se resume en una sola tarjeta, en vez de varias vacías */}
      {anyEmpty && (
        <section className="card compact-empty">
          <p className="muted small">📭 {emptySummary(!hasAppointments, !hasStudies, !hasDiet)}</p>
          <div className="chips">
            {!hasDiet && <Link to={`/semana?dia=${data.today}`} className="seg small">＋ Comida</Link>}
            {!hasAppointments && <Link to={`/semana?dia=${data.today}`} className="seg small">＋ Turno</Link>}
            {!hasStudies && <Link to={`/semana?dia=${data.today}`} className="seg small">＋ Estudio</Link>}
          </div>
        </section>
      )}

      <Link to="/semana" className="btn block">Ver y editar la semana completa →</Link>

      {adding === 'presion' && <BloodPressureForm onClose={() => setAdding(null)} onSaved={onSaved} />}
      {adding === 'glucosa' && <GlucoseForm onClose={() => setAdding(null)} onSaved={onSaved} />}
    </div>
  );
}
