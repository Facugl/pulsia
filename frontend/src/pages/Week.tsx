import { useCallback, useEffect, useRef, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { api, type WeekView } from '../api';
import DayPanels from '../components/DayPanels';
import { addDays, DAY_SHORT, longDate, parseISO, shortDate } from '../dates';
import { useAutoRefresh } from '../components/useAutoRefresh';

export default function Week() {
  const [params, setParams] = useSearchParams();
  // El hook llama a la versión más reciente de load; devuelve "hoy", que cambia a medianoche
  const loadRef = useRef(() => {});
  const today = useAutoRefresh(() => loadRef.current());
  const selected = params.get('dia') ?? today;
  const [week, setWeek] = useState<WeekView | null>(null);
  const [error, setError] = useState<string | null>(null);
  const loaded = useRef(false);
  const [copyMsg, setCopyMsg] = useState<string | null>(null);
  const [copying, setCopying] = useState(false);

  const load = useCallback(() => {
    api.get<WeekView>(`/api/week?date=${selected}`)
      .then((w) => { loaded.current = true; setError(null); setWeek(w); })
      // Si falla una actualización en segundo plano, se mantiene lo que ya se ve
      .catch(() => { if (!loaded.current) setError('No se pudo cargar la semana'); });
  }, [selected]);
  loadRef.current = load;
  useEffect(load, [load]);

  const select = (iso: string) => { setCopyMsg(null); setParams({ dia: iso }, { replace: true }); };

  const copyPreviousWeek = async () => {
    if (!week) return;
    setCopying(true);
    try {
      const r = await api.post<{ copied: number; skipped: number }>('/api/diet/copy-week',
        { from: addDays(week.weekStart, -7), to: week.weekStart });
      setCopyMsg(r.copied === 0 && r.skipped === 0
        ? 'La semana anterior no tiene comidas cargadas.'
        : `Se copiaron ${r.copied} ${r.copied === 1 ? 'comida' : 'comidas'}` +
          (r.skipped ? ` (${r.skipped} ya estaban).` : '.'));
      load();
    } catch {
      setCopyMsg('No se pudo copiar. Probá de nuevo.');
    } finally {
      setCopying(false);
    }
  };

  if (error) return <p className="error">{error}</p>;
  if (!week) return <p className="muted center">Cargando…</p>;

  const day = week.days.find((d) => d.date === selected) ?? week.days[0];
  const isCurrentWeek = week.days.some((d) => d.today);
  // Al cambiar de semana se mantiene el mismo día de la semana
  const offset = (parseISO(day.date).getDay() + 6) % 7;

  return (
    <div className="stack">
      <div className="week-nav">
        <button className="icon-btn" onClick={() => select(addDays(week.weekStart, -7 + offset))} aria-label="Semana anterior">
          ‹
        </button>
        <div className="center">
          <strong>{shortDate(week.weekStart)} – {shortDate(week.weekEnd)}</strong>
          {!isCurrentWeek && (
            <button className="link small" onClick={() => select(today)}>Volver a hoy</button>
          )}
        </div>
        <button className="icon-btn" onClick={() => select(addDays(week.weekStart, 7 + offset))} aria-label="Semana siguiente">
          ›
        </button>
      </div>

      <div className="day-strip" role="tablist">
        {week.days.map((d, i) => {
          const count = d.diet.length + d.studies.length + d.appointments.length;
          const cls = ['day-chip', d.date === day.date && 'selected', d.today && 'today'].filter(Boolean).join(' ');
          return (
            <button key={d.date} role="tab" aria-selected={d.date === day.date} className={cls} onClick={() => select(d.date)}>
              <span className="day-name">{DAY_SHORT[i]}</span>
              <span className="day-num">{parseISO(d.date).getDate()}</span>
              <span className="day-marks">{count > 0 ? '•'.repeat(Math.min(count, 3)) : ' '}</span>
            </button>
          );
        })}
      </div>

      <div className="copy-row">
        <button className="link small" onClick={copyPreviousWeek} disabled={copying}>
          {copying ? 'Copiando…' : '⧉ Copiar las comidas de la semana anterior'}
        </button>
        {copyMsg && <span className="muted small" role="status">{copyMsg}</span>}
      </div>

      <h2 className="page-title capitalize">
        {longDate(day.date)} {day.today && <span className="pill">Hoy</span>}
      </h2>

      <DayPanels day={day} onChange={load} />
    </div>
  );
}
