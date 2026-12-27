import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { useAuth } from '../auth';
import { api, MOMENT_LABELS, type BloodPressure, type Glucose } from '../api';
import StatusTag from '../components/StatusTag';
import TrendChart, { type Point } from '../components/TrendChart';
import { BloodPressureForm, GlucoseForm } from '../components/VitalsForms';
import { addDays, todayISO } from '../dates';
import {
  averageByMoment, avg, bpStatus, byDay, dayLabel, glucoseRefs, glucoseStatus, mediciones, pressureRefs, pressureTarget,
  RANGES, timePart, toMillis, whenLabel,
} from '../vitals';

type Kind = 'presion' | 'glucosa';

export default function Vitals() {
  const [params, setParams] = useSearchParams();
  const targets = useAuth().user?.settings;
  const bpTarget = pressureTarget(targets);
  const kind: Kind = params.get('tipo') === 'glucosa' ? 'glucosa' : 'presion';
  const days = Number(params.get('dias')) || 30;

  const [pressure, setPressure] = useState<BloodPressure[] | null>(null);
  const [glucose, setGlucose] = useState<Glucose[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [editing, setEditing] = useState<{ kind: Kind; item?: BloodPressure | Glucose } | null>(null);

  const setParam = (key: string, value: string) => {
    const next = new URLSearchParams(params);
    next.set(key, value);
    setParams(next, { replace: true });
  };

  const load = useCallback(() => {
    const to = todayISO();
    const from = addDays(to, -(days - 1));
    const qs = `?from=${from}&to=${to}`;
    setError(null);
    Promise.all([
      api.get<BloodPressure[]>(`/api/vitals/blood-pressure${qs}`),
      api.get<Glucose[]>(`/api/vitals/glucose${qs}`),
    ])
      .then(([p, g]) => { setPressure(p); setGlucose(g); })
      .catch(() => setError('No se pudo cargar el historial'));
  }, [days]);
  useEffect(load, [load]);

  const pressurePoints = useMemo<Point[]>(() => (pressure ?? []).slice().reverse().map((r) => ({
    t: toMillis(r.measuredAt),
    values: [r.systolic, r.diastolic],
    title: whenLabel(r.measuredAt),
    sub: r.notes ?? undefined,
  })), [pressure]);

  const glucosePoints = useMemo<Point[]>(() => (glucose ?? []).slice().reverse().map((r) => ({
    t: toMillis(r.measuredAt),
    values: [r.value],
    title: whenLabel(r.measuredAt),
    sub: [r.moment && MOMENT_LABELS[r.moment], r.notes].filter(Boolean).join(' · ') || undefined,
  })), [glucose]);

  const onSaved = () => { setEditing(null); load(); };
  const period = RANGES.find((r) => r.days === days)?.period ?? `los últimos ${days} días`;

  return (
    <div className="stack">
      <div className="title-row">
        <h1 className="page-title">❤️ Signos vitales</h1>
        <button className="btn primary small" onClick={() => setEditing({ kind })}>＋ Registrar</button>
      </div>
      <Link to={`/signos/informe?dias=${days}`} className="banner">📄 Informe para el médico: imprimir, PDF o planilla →</Link>

      <div className="segmented wide" role="tablist">
        <button role="tab" aria-selected={kind === 'presion'} className={kind === 'presion' ? 'seg active' : 'seg'}
          onClick={() => setParam('tipo', 'presion')}>Presión</button>
        <button role="tab" aria-selected={kind === 'glucosa'} className={kind === 'glucosa' ? 'seg active' : 'seg'}
          onClick={() => setParam('tipo', 'glucosa')}>Glucosa</button>
      </div>

      <div className="chips" role="group" aria-label="Período">
        {RANGES.map((r) => (
          <button key={r.days} className={r.days === days ? 'seg small active' : 'seg small'}
            onClick={() => setParam('dias', String(r.days))}>{r.label}</button>
        ))}
      </div>

      {error && <p className="error">{error}</p>}
      {!error && (pressure === null || glucose === null) && <p className="muted center">Cargando…</p>}

      {kind === 'presion' && pressure && (
        pressure.length === 0 ? (
          <Empty text={`No hay mediciones de presión en ${period}.`} onAdd={() => setEditing({ kind })} />
        ) : (
          <>
            <section className="card">
              <h3>Presión arterial <span className="muted small">mmHg</span></h3>
              <p className="muted small">
                Promedio de {period}:{' '}
                <strong className="num text">{avg(pressure.map((r) => r.systolic))}/{avg(pressure.map((r) => r.diastolic))} mmHg</strong>
                {' · '}{mediciones(pressure.length)}
              </p>
              <TrendChart
                ariaLabel={`Presión arterial de ${period}; el detalle está en la lista de abajo`}
                unit="mmHg"
                series={[
                  { label: 'Máxima (sistólica)', short: 'Máx', className: 'series-1' },
                  { label: 'Mínima (diastólica)', short: 'Mín', className: 'series-2' },
                ]}
                points={pressurePoints}
                refs={pressureRefs(targets)}
              />
            </section>
            <section className="card">
              <h3>Historial</h3>
              {byDay(pressure).map((g) => (
                <div key={g.date}>
                  <p className="day-heading">{dayLabel(g.date)}</p>
                  <ul className="list">
                    {g.items.map((r) => (
                      <li key={r.id} className="item clickable" onClick={() => setEditing({ kind: 'presion', item: r })}>
                        <span className="time">{timePart(r.measuredAt)}</span>
                        <div className="item-body">
                          <strong className="reading">{r.systolic}/{r.diastolic} <span className="muted small">mmHg</span></strong>
                          {r.notes && <span className="muted small">📝 {r.notes}</span>}
                        </div>
                        <StatusTag status={bpStatus(r, targets)} />
                      </li>
                    ))}
                  </ul>
                </div>
              ))}
            </section>
          </>
        )
      )}

      {kind === 'glucosa' && glucose && (
        glucose.length === 0 ? (
          <Empty text={`No hay mediciones de glucosa en ${period}.`} onAdd={() => setEditing({ kind })} />
        ) : (
          <>
            <section className="card">
              <h3>Glucosa <span className="muted small">mg/dL</span></h3>
              <div className="averages">
                <span className="muted small">Promedio de {period}, según el momento del día:</span>
                <ul className="avg-list">
                  {averageByMoment(glucose).map((g) => (
                    <li key={g.label}>
                      <span>{g.label}</span>
                      <strong className="num">{g.avg} mg/dL</strong>
                      <span className="muted small">{mediciones(g.count)}</span>
                    </li>
                  ))}
                </ul>
              </div>
              <TrendChart
                ariaLabel={`Glucosa de ${period}; el detalle está en la lista de abajo`}
                unit="mg/dL"
                series={[{ label: 'Glucosa', short: 'mg/dL', className: 'series-1' }]}
                points={glucosePoints}
                refs={glucoseRefs(targets)}
              />
            </section>
            <section className="card">
              <h3>Historial</h3>
              {byDay(glucose).map((g) => (
                <div key={g.date}>
                  <p className="day-heading">{dayLabel(g.date)}</p>
                  <ul className="list">
                    {g.items.map((r) => (
                      <li key={r.id} className="item clickable" onClick={() => setEditing({ kind: 'glucosa', item: r })}>
                        <span className="time">{timePart(r.measuredAt)}</span>
                        <div className="item-body">
                          <strong className="reading">{r.value} <span className="muted small">mg/dL</span></strong>
                          {r.moment && <span className="tag">{MOMENT_LABELS[r.moment]}</span>}
                          {r.notes && <span className="muted small">📝 {r.notes}</span>}
                        </div>
                        <StatusTag status={glucoseStatus(r.value, r.moment, targets)} />
                      </li>
                    ))}
                  </ul>
                </div>
              ))}
            </section>
          </>
        )
      )}

      <p className="muted small">
        {bpTarget || targets?.targetGlucoseFasting || targets?.targetGlucoseAfterMeal
          ? 'Se usan los objetivos que cargaste en Cuenta. Los valores muy altos o bajos se marcan siempre.'
          : 'Las referencias (Normal, Elevada, Alta) son orientativas para adultos.'}{' '}
        <Link to="/cuenta">Cargá los objetivos que te indicó tu médico</Link>.
      </p>

      {editing?.kind === 'presion' && (
        <BloodPressureForm item={editing.item as BloodPressure | undefined} onClose={() => setEditing(null)} onSaved={onSaved} />
      )}
      {editing?.kind === 'glucosa' && (
        <GlucoseForm item={editing.item as Glucose | undefined} onClose={() => setEditing(null)} onSaved={onSaved} />
      )}
    </div>
  );
}

function Empty({ text, onAdd }: { text: string; onAdd: () => void }) {
  return (
    <div className="card empty">
      <p>{text}</p>
      <button className="btn primary" onClick={onAdd}>＋ Registrar la primera</button>
    </div>
  );
}
