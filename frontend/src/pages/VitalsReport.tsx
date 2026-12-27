import { useEffect, useMemo, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { api, MOMENT_LABELS, type BloodPressure, type Glucose, type UserSettings } from '../api';
import { useAuth } from '../auth';
import StatusTag from '../components/StatusTag';
import TrendChart, { type Point } from '../components/TrendChart';
import { addDays, longDate, shortDate, todayISO } from '../dates';
import {
  averageByMoment, avg, bpStatus, datePart, glucoseRefs, glucoseStatus, mediciones, outliers, pressureByTimeOfDay,
  pressureRefs, pressureTarget, RANGES, statusCounts, statusIcon, timePart, toMillis, whenLabel, type Status,
} from '../vitals';

const fullDate = (iso: string) => `${shortDate(iso)} ${iso.slice(0, 4)}`;
const dayTime = (measuredAt: string) => `${shortDate(datePart(measuredAt))} ${timePart(measuredAt)}`;
const MAX_OUTLIERS = 3;

/** Planilla CSV con ";" (la que Excel abre bien en español) y BOM para que respete los acentos. */
function downloadCsv(rows: (string | number)[][], filename: string) {
  const esc = (v: string | number) => {
    const s = String(v);
    return /[;"\n]/.test(s) ? `"${s.replace(/"/g, '""')}"` : s;
  };
  const csv = '\uFEFF' + rows.map((r) => r.map(esc).join(';')).join('\r\n');
  const url = URL.createObjectURL(new Blob([csv], { type: 'text/csv;charset=utf-8' }));
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  a.click();
  URL.revokeObjectURL(url);
}

/** Barra apilada: cuántas mediciones cayeron en cada estado. Cada tramo lleva ícono y cantidad debajo. */
function StatusBar({ statuses }: { statuses: Status[] }) {
  const counts = statusCounts(statuses);
  const total = statuses.length;
  return (
    <div className="status-bar">
      <div className="status-bar-track" role="img"
        aria-label={counts.map((c) => `${c.count} ${c.label}`).join(', ')}>
        {counts.map((c) => (
          <span key={c.level} className={`seg-${c.level}`} style={{ flexGrow: c.count }} />
        ))}
      </div>
      <ul className="status-bar-legend">
        {counts.map((c) => (
          <li key={c.level}>
            <i className={`key seg-${c.level}`} aria-hidden="true" />
            <span aria-hidden="true">{statusIcon(c)}</span> {c.label}{' '}
            <strong className="num">{c.count}</strong>
            <span className="muted pct"> ({Math.round((c.count / total) * 100)}%)</span>
          </li>
        ))}
      </ul>
    </div>
  );
}

function criteria(t?: UserSettings | null) {
  const parts: string[] = [];
  const bp = pressureTarget(t);
  if (bp) parts.push(`presión hasta ${bp.systolic}/${bp.diastolic}`);
  if (t?.targetGlucoseFasting) parts.push(`glucosa en ayunas hasta ${t.targetGlucoseFasting}`);
  if (t?.targetGlucoseAfterMeal) parts.push(`glucosa post-comida hasta ${t.targetGlucoseAfterMeal}`);
  return parts.length
    ? `Estados según los objetivos cargados por el paciente: ${parts.join(' · ')}.`
    : 'Estados según referencias orientativas para adultos (presión normal < 120/80; glucosa en ayunas < 100, post-comida < 140).';
}

export default function VitalsReport() {
  const { user } = useAuth();
  const targets = user?.settings;
  const [params, setParams] = useSearchParams();
  const days = Number(params.get('dias')) || 30;
  const to = todayISO();
  const from = addDays(to, -(days - 1));

  const [pressure, setPressure] = useState<BloodPressure[] | null>(null);
  const [glucose, setGlucose] = useState<Glucose[] | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    const qs = `?from=${from}&to=${to}`;
    Promise.all([
      api.get<BloodPressure[]>(`/api/vitals/blood-pressure${qs}`),
      api.get<Glucose[]>(`/api/vitals/glucose${qs}`),
    ])
      .then(([p, g]) => { setPressure(p); setGlucose(g); })
      .catch(() => setError('No se pudo cargar el informe'));
  }, [from, to]);

  const pressurePoints = useMemo<Point[]>(() => (pressure ?? []).slice().reverse().map((r) => ({
    t: toMillis(r.measuredAt), values: [r.systolic, r.diastolic], title: whenLabel(r.measuredAt),
  })), [pressure]);
  // Ayunas / antes de comer en un color, el resto en otro: cada grupo tiene su propia referencia
  const glucosePoints = useMemo<Point[]>(() => (glucose ?? []).slice().reverse().map((r) => {
    const fasting = r.moment === 'FASTING' || r.moment === 'BEFORE_MEAL';
    return {
      t: toMillis(r.measuredAt), values: fasting ? [r.value, null] : [null, r.value], title: whenLabel(r.measuredAt),
      sub: r.moment ? MOMENT_LABELS[r.moment] : 'Momento sin indicar',
    };
  }), [glucose]);

  if (error) return <p className="error">{error}</p>;
  if (!pressure || !glucose) return <p className="muted center">Cargando…</p>;

  const exportCsv = () => {
    const rows: (string | number)[][] = [['Tipo', 'Fecha', 'Hora', 'Valor', 'Mínima', 'Unidad', 'Momento', 'Nota', 'Estado']];
    for (const r of pressure.slice().reverse()) {
      rows.push(['Presión', datePart(r.measuredAt), timePart(r.measuredAt), r.systolic, r.diastolic, 'mmHg', '',
        r.notes ?? '', bpStatus(r, targets).label]);
    }
    for (const r of glucose.slice().reverse()) {
      rows.push(['Glucosa', datePart(r.measuredAt), timePart(r.measuredAt), r.value, '', 'mg/dL',
        r.moment ? MOMENT_LABELS[r.moment] : '', r.notes ?? '', glucoseStatus(r.value, r.moment, targets).label]);
    }
    downloadCsv(rows, `mediciones-${from}-al-${to}.csv`);
  };

  const gStatus = (r: Glucose) => glucoseStatus(r.value, r.moment, targets);
  const bpStatuses = pressure.map((r) => bpStatus(r, targets));
  const gStatuses = glucose.map(gStatus);

  // Rango real de las mediciones (puede ser más corto que el período elegido)
  const allDates = [...pressure, ...glucose].map((r) => datePart(r.measuredAt)).sort();
  const daysWith = (items: { measuredAt: string }[]) => new Set(items.map((r) => datePart(r.measuredAt))).size;

  const highest = pressure.reduce<BloodPressure | null>((m, r) => (!m || r.systolic > m.systolic ? r : m), null);
  const lowest = pressure.reduce<BloodPressure | null>((m, r) => (!m || r.systolic < m.systolic ? r : m), null);
  const timeOfDay = pressureByTimeOfDay(pressure);
  const gHigh = glucose.reduce<Glucose | null>((m, r) => (!m || r.value > m.value ? r : m), null);
  const gLow = glucose.reduce<Glucose | null>((m, r) => (!m || r.value < m.value ? r : m), null);

  // Para ordenar dentro de un mismo nivel: cuánto se aleja del límite (1,2 = 20 % por encima o por debajo)
  const bpScore = (r: BloodPressure, low: boolean) =>
    low ? Math.max(90 / r.systolic, 60 / r.diastolic) : Math.max(r.systolic / 140, r.diastolic / 90);
  const gScore = (r: Glucose, low: boolean) => {
    const fasting = r.moment === 'FASTING' || r.moment === 'BEFORE_MEAL';
    return low ? 70 / r.value : r.value / (fasting ? 126 : 200);
  };
  const flagged = [
    ...outliers(pressure, (r) => bpStatus(r, targets)).map(({ item, status }) => ({
      key: `p${item.id}`, kind: 'Presión', measuredAt: item.measuredAt, value: `${item.systolic}/${item.diastolic} mmHg`,
      status, notes: item.notes, score: bpScore(item, status.level === 'low'),
    })),
    ...outliers(glucose, gStatus).map(({ item, status }) => ({
      key: `g${item.id}`, kind: 'Glucosa', measuredAt: item.measuredAt,
      value: `${item.value} mg/dL${item.moment ? ` · ${MOMENT_LABELS[item.moment].toLowerCase()}` : ''}`, status, notes: item.notes,
      score: gScore(item, status.level === 'low'),
    })),
  ];
  const severity = { critical: 4, serious: 3, low: 2, warning: 1, good: 0 };
  flagged.sort((a, b) => severity[b.status.level] - severity[a.status.level] || b.score - a.score
    || b.measuredAt.localeCompare(a.measuredAt));
  const empty = !pressure.length && !glucose.length;

  return (
    <div className="stack report">
      <div className="no-print stack">
        <Link to={`/signos?dias=${days}`} className="small">← Volver a signos vitales</Link>
        <div className="chips" role="group" aria-label="Período">
          {RANGES.map((r) => (
            <button key={r.days} className={r.days === days ? 'seg small active' : 'seg small'}
              onClick={() => setParams({ dias: String(r.days) }, { replace: true })}>{r.label}</button>
          ))}
        </div>
        <div className="row">
          <button className="btn primary" onClick={() => window.print()} disabled={empty}>🖨️ Imprimir o guardar PDF</button>
          <button className="btn" onClick={exportCsv} disabled={empty}>⬇️ Descargar planilla</button>
        </div>
        <p className="muted small">
          La primera hoja es el resumen; el detalle de cada medición va en la siguiente. Para el PDF, en la ventana
          de impresión elegí "Guardar como PDF" como destino.
        </p>
      </div>

      <header className="report-header">
        <div>
          <h1 className="page-title">Presión arterial y glucosa</h1>
          <p className="report-patient">{user?.name}</p>
        </div>
        <dl className="report-meta">
          <div><dt>Período</dt><dd>{fullDate(from)} al {fullDate(to)}</dd></div>
          {allDates.length > 0 && (
            <div><dt>Con mediciones</dt><dd>{shortDate(allDates[0])} al {shortDate(allDates.at(-1)!)}</dd></div>
          )}
          <div><dt>Generado</dt><dd>{longDate(todayISO())}</dd></div>
        </dl>
        <p className="report-criteria muted small">
          {criteria(targets)} Registro hecho por el paciente en su casa; no reemplaza la evaluación médica.
        </p>
      </header>

      {empty ? <p className="card muted">Sin mediciones en el período.</p> : (
        <>
          <div className="report-summary">
            <section className="card summary-panel">
              <h2 className="section-title">Presión arterial <span className="muted small">mmHg</span></h2>
              {pressure.length === 0 ? <p className="muted">Sin mediciones en el período.</p> : (
                <>
                  <p className="hero">
                    <strong className="hero-num num">{avg(pressure.map((r) => r.systolic))}/{avg(pressure.map((r) => r.diastolic))}</strong>
                    <span className="muted">promedio · {mediciones(pressure.length)} en {daysWith(pressure)} {daysWith(pressure) === 1 ? 'día' : 'días'}</span>
                  </p>
                  <dl className="facts">
                    <div><dt>Más alta</dt><dd><strong className="num">{highest!.systolic}/{highest!.diastolic}</strong> · {dayTime(highest!.measuredAt)}</dd></div>
                    <div><dt>Más baja</dt><dd><strong className="num">{lowest!.systolic}/{lowest!.diastolic}</strong> · {dayTime(lowest!.measuredAt)}</dd></div>
                    {timeOfDay && (
                      <div><dt>Mañana / tarde</dt><dd>
                        <strong className="num">{timeOfDay.morning.systolic}/{timeOfDay.morning.diastolic}</strong>
                        {' · '}<strong className="num">{timeOfDay.later.systolic}/{timeOfDay.later.diastolic}</strong>
                        <span className="muted"> (promedios)</span>
                      </dd></div>
                    )}
                  </dl>
                  <StatusBar statuses={bpStatuses} />
                </>
              )}
            </section>

            <section className="card summary-panel">
              <h2 className="section-title">Glucosa <span className="muted small">mg/dL</span></h2>
              {glucose.length === 0 ? <p className="muted">Sin mediciones en el período.</p> : (
                <>
                  <div className="hero-row">
                    {averageByMoment(glucose).map((g) => (
                      <p key={g.label} className="hero">
                        <strong className="hero-num num">{g.avg}</strong>
                        <span className="muted">{g.label.toLowerCase()} · {mediciones(g.count)}</span>
                      </p>
                    ))}
                  </div>
                  <dl className="facts">
                    <div><dt>Más alta</dt><dd><strong className="num">{gHigh!.value}</strong> · {dayTime(gHigh!.measuredAt)}{gHigh!.moment ? ` · ${MOMENT_LABELS[gHigh!.moment].toLowerCase()}` : ''}</dd></div>
                    <div><dt>Más baja</dt><dd><strong className="num">{gLow!.value}</strong> · {dayTime(gLow!.measuredAt)}{gLow!.moment ? ` · ${MOMENT_LABELS[gLow!.moment].toLowerCase()}` : ''}</dd></div>
                  </dl>
                  <StatusBar statuses={gStatuses} />
                </>
              )}
            </section>
          </div>

          <section className="card report-flags">
            <h2 className="section-title">Valores a revisar</h2>
            {flagged.length === 0 ? (
              <p className="flags-ok"><span aria-hidden="true">✓</span> Ninguna medición baja, alta o muy alta en el período.</p>
            ) : (
              <>
                <table className="report-table">
                  <tbody>
                    {flagged.slice(0, MAX_OUTLIERS).map((f) => (
                      <tr key={f.key}>
                        <td><StatusTag status={f.status} /></td>
                        <td>{f.kind}</td>
                        <td className="num"><strong>{f.value}</strong></td>
                        <td>{dayTime(f.measuredAt)}</td>
                        <td className="muted">{f.notes}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
                {flagged.length > MAX_OUTLIERS && (
                  <p className="muted small">Y {flagged.length - MAX_OUTLIERS} más en el detalle.</p>
                )}
              </>
            )}
          </section>

          <section className="card report-charts">
            {pressure.length > 0 && (
              <div>
                <h3 className="small-title">Presión en el tiempo</h3>
                <TrendChart ariaLabel="Gráfico de presión arterial; los valores están en el detalle" unit="mmHg" height={150}
                  series={[
                    { label: 'Máxima (sistólica)', short: 'Máx', className: 'series-1' },
                    { label: 'Mínima (diastólica)', short: 'Mín', className: 'series-2' },
                  ]}
                  points={pressurePoints} refs={pressureRefs(targets)} />
              </div>
            )}
            {glucose.length > 0 && (
              <div>
                <h3 className="small-title">Glucosa en el tiempo</h3>
                <TrendChart ariaLabel="Gráfico de glucosa; los valores están en el detalle" unit="mg/dL" height={150}
                  connect={false}
                  series={[
                    { label: 'Ayunas o antes de comer', short: 'Ayunas', className: 'series-1' },
                    { label: 'Después de comer u otro momento', short: 'Otro', className: 'series-2' },
                  ]}
                  points={glucosePoints} refs={glucoseRefs(targets, true)} />
              </div>
            )}
          </section>

          <section className="report-detail stack">
            <h2 className="section-title">Detalle de mediciones</h2>
            {pressure.length > 0 && (
              <div className="card">
                <h3 className="small-title">Presión arterial <span className="muted small">mmHg</span></h3>
                <table className="report-table">
                  <thead><tr><th>Fecha</th><th>Hora</th><th>Máx/Mín</th><th>Estado</th><th>Nota</th></tr></thead>
                  <tbody>
                    {pressure.map((r) => (
                      <tr key={r.id}>
                        <td>{shortDate(datePart(r.measuredAt))}</td><td>{timePart(r.measuredAt)}</td>
                        <td className="num">{r.systolic}/{r.diastolic}</td>
                        <td><StatusTag status={bpStatus(r, targets)} /></td><td>{r.notes}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
            {glucose.length > 0 && (
              <div className="card">
                <h3 className="small-title">Glucosa <span className="muted small">mg/dL</span></h3>
                <table className="report-table">
                  <thead><tr><th>Fecha</th><th>Hora</th><th>Valor</th><th>Momento</th><th>Estado</th><th>Nota</th></tr></thead>
                  <tbody>
                    {glucose.map((r) => (
                      <tr key={r.id}>
                        <td>{shortDate(datePart(r.measuredAt))}</td><td>{timePart(r.measuredAt)}</td>
                        <td className="num">{r.value}</td><td>{r.moment ? MOMENT_LABELS[r.moment] : '—'}</td>
                        <td><StatusTag status={gStatus(r)} /></td><td>{r.notes}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>
        </>
      )}
    </div>
  );
}
