import { useEffect, useState, type CSSProperties } from 'react';
import { api, type DayAdherence } from '../api';
import { addDays, DAY_SHORT, hhmm, parseISO, shortDate, todayISO } from '../dates';
import { dayLabel } from '../vitals';

const WEEKS = 4;

const mondayOf = (iso: string) => addDays(iso, -((parseISO(iso).getDay() + 6) % 7));
const pct = (taken: number, due: number) => (due ? Math.round((taken / due) * 100) : null);

/** Cumplimiento de las últimas 4 semanas: una fila por semana, una celda por día. */
export default function AdherenceCard({ reloadKey }: { reloadKey: number }) {
  const [days, setDays] = useState<DayAdherence[] | null>(null);
  const today = todayISO();
  const from = addDays(mondayOf(today), -7 * (WEEKS - 1));
  const to = addDays(from, 7 * WEEKS - 1);

  useEffect(() => {
    api.get<DayAdherence[]>(`/api/medications/adherence?from=${from}&to=${to}`).then(setDays).catch(() => setDays([]));
  }, [from, to, reloadKey]);

  if (!days) return null;
  const totalDue = days.reduce((a, d) => a + d.due, 0);
  if (totalDue === 0) return null;
  const totalTaken = days.reduce((a, d) => a + d.taken, 0);

  const weeks = Array.from({ length: WEEKS }, (_, w) => days.slice(w * 7, w * 7 + 7)).reverse(); // la actual arriba
  const recentMissed = days
    .filter((d) => d.date >= addDays(today, -6))
    .flatMap((d) => d.missed)
    .reverse()
    .slice(0, 6);

  return (
    <section className="card">
      <div className="card-header">
        <h3>📊 Cumplimiento</h3>
        <span className="pill">{pct(totalTaken, totalDue)}% en 4 semanas</span>
      </div>
      <table className="adherence">
        <thead>
          <tr><th><span className="sr-only">Semana</span></th>{DAY_SHORT.map((d) => <th key={d}>{d[0]}</th>)}<th>%</th></tr>
        </thead>
        <tbody>
          {weeks.map((week) => {
            const due = week.reduce((a, d) => a + d.due, 0);
            const taken = week.reduce((a, d) => a + d.taken, 0);
            return (
              <tr key={week[0].date}>
                <th scope="row" className="muted small">{shortDate(week[0].date)}</th>
                {week.map((d) => {
                  const p = pct(d.taken, d.due);
                  const label = `${dayLabel(d.date)}: ${d.due ? `${d.taken} de ${d.due} tomas` : 'sin tomas'}`;
                  return (
                    <td key={d.date}>
                      <span className={p == null ? 'adh-cell none' : p === 0 ? 'adh-cell zero' : 'adh-cell'}
                        style={p ? { '--p': `${p}%` } as CSSProperties : undefined}
                        title={label} aria-label={label}>
                        {p === 100 ? '✓' : p === 0 ? '✕' : ''}
                      </span>
                    </td>
                  );
                })}
                <td className="num small">{due ? `${pct(taken, due)}%` : '—'}</td>
              </tr>
            );
          })}
        </tbody>
      </table>
      <p className="muted small">Cada cuadradito es un día: más intenso, más tomas cumplidas. ✓ todas · ✕ ninguna.</p>
      {recentMissed.length > 0 && (
        <div>
          <p className="day-heading">Tomas sin marcar en los últimos 7 días</p>
          <ul className="list">
            {recentMissed.map((m) => (
              <li key={`${m.medicationId}-${m.date}-${m.time}`} className="item">
                <span className="time">{hhmm(m.time)}</span>
                <div className="item-body">
                  <strong>{m.name}</strong>
                  <span className="muted small">{dayLabel(m.date)} · {m.dose}</span>
                </div>
              </li>
            ))}
          </ul>
        </div>
      )}
    </section>
  );
}
