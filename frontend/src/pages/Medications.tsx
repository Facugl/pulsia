import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { api, type Medication } from '../api';
import AdherenceCard from '../components/AdherenceCard';
import DeleteButton from '../components/DeleteButton';
import Field from '../components/Field';
import Sheet from '../components/Sheet';
import { useSubmit } from '../components/useSubmit';
import { hhmm, shortDate, todayISO } from '../dates';

function MedicationForm({ item, onClose, onSaved }: { item?: Medication; onClose: () => void; onSaved: () => void }) {
  const [name, setName] = useState(item?.name ?? '');
  const [dose, setDose] = useState(item?.dose ?? '');
  const [times, setTimes] = useState<string[]>(item?.times.map(hhmm) ?? ['08:00']);
  const [startDate, setStartDate] = useState(item?.startDate ?? todayISO());
  const [endDate, setEndDate] = useState(item?.endDate ?? '');
  const [active, setActive] = useState(item?.active ?? true);
  const [notes, setNotes] = useState(item?.notes ?? '');
  const { busy, error, fieldErrors, run } = useSubmit();

  const setTime = (i: number, v: string) => setTimes(times.map((t, j) => (j === i ? v : t)));

  const submit = (e: FormEvent) => {
    e.preventDefault();
    run(async () => {
      const body = {
        name, dose, active, notes,
        times: [...new Set(times.filter(Boolean))],
        startDate,
        endDate: endDate || null,
      };
      if (item) await api.put(`/api/medications/${item.id}`, body);
      else await api.post('/api/medications', body);
      onSaved();
    });
  };
  const remove = () => run(async () => {
    await api.del(`/api/medications/${item!.id}`);
    onSaved();
  });

  return (
    <Sheet title={item ? 'Editar medicación' : 'Nueva medicación'} onClose={onClose}>
      <form onSubmit={submit} className="form">
        <Field label="Medicamento" error={fieldErrors.name}>
          <input value={name} onChange={(e) => setName(e.target.value)} required autoFocus maxLength={150}
            placeholder="Ej: Siderblut" />
        </Field>
        <Field label="Dosis" error={fieldErrors.dose}>
          <input value={dose} onChange={(e) => setDose(e.target.value)} required maxLength={100}
            placeholder="Ej: 1 comprimido" />
        </Field>
        <Field label="Horarios de toma" error={fieldErrors.times}>
          <div className="times">
            {times.map((t, i) => (
              <div key={i} className="time-input">
                <input type="time" value={t} onChange={(e) => setTime(i, e.target.value)} required />
                {times.length > 1 && (
                  <button type="button" className="icon-btn" aria-label="Quitar horario"
                    onClick={() => setTimes(times.filter((_, j) => j !== i))}>✕</button>
                )}
              </div>
            ))}
            <button type="button" className="btn small" onClick={() => setTimes([...times, '20:00'])}>
              ＋ Agregar horario
            </button>
          </div>
        </Field>
        <div className="row">
          <Field label="Desde">
            <input type="date" value={startDate} onChange={(e) => setStartDate(e.target.value)} required />
          </Field>
          <Field label="Hasta (opcional)">
            <input type="date" value={endDate} onChange={(e) => setEndDate(e.target.value)} min={startDate} />
          </Field>
        </div>
        <Field label="Notas (opcional)">
          <input value={notes} onChange={(e) => setNotes(e.target.value)} maxLength={500}
            placeholder="Ej: con el desayuno" />
        </Field>
        <label className="switch">
          <input type="checkbox" checked={active} onChange={(e) => setActive(e.target.checked)} />
          <span>Activa (recibir recordatorios y mostrar en la semana)</span>
        </label>
        {error && <p className="error">{error}</p>}
        <div className="form-actions">
          {item && <DeleteButton onConfirm={remove} disabled={busy} />}
          <button className="btn primary" disabled={busy}>{busy ? 'Guardando…' : 'Guardar'}</button>
        </div>
      </form>
    </Sheet>
  );
}

export default function Medications() {
  const [meds, setMeds] = useState<Medication[] | null>(null);
  const [editing, setEditing] = useState<{ item?: Medication } | null>(null);
  const [reloadKey, setReloadKey] = useState(0);

  const load = useCallback(() => {
    api.get<Medication[]>('/api/medications').then(setMeds);
    setReloadKey((k) => k + 1);
  }, []);
  useEffect(load, [load]);

  return (
    <div className="stack">
      <div className="title-row">
        <h1 className="page-title">Medicación</h1>
        <button className="btn primary small" onClick={() => setEditing({})}>＋ Nueva</button>
      </div>
      <p className="muted small">
        Cargá cada medicamento una vez con sus horarios: aparece todos los días en tu semana y te llega el recordatorio
        por Telegram a cada hora.
      </p>

      {!meds ? (
        <p className="muted center">Cargando…</p>
      ) : meds.length === 0 ? (
        <div className="card empty">
          <p>Todavía no cargaste medicación.</p>
        </div>
      ) : (
        <ul className="list cards">
          {meds.map((m) => (
            <li key={m.id} className={m.active ? 'card clickable' : 'card clickable inactive'} onClick={() => setEditing({ item: m })}>
              <div className="card-header">
                <h3>💊 {m.name}</h3>
                {!m.active && <span className="pill muted-pill">Pausada</span>}
              </div>
              <p className="muted small">{m.dose}{m.notes ? ` · ${m.notes}` : ''}</p>
              <div className="chips">
                {m.times.map((t) => <span key={t} className="chip">{hhmm(t)}</span>)}
              </div>
              <p className="muted small">
                Desde {shortDate(m.startDate)}{m.endDate ? ` hasta ${shortDate(m.endDate)}` : ' · sin fecha de fin'}
              </p>
            </li>
          ))}
        </ul>
      )}

      <AdherenceCard reloadKey={reloadKey} />

      {editing && (
        <MedicationForm item={editing.item} onClose={() => setEditing(null)}
          onSaved={() => { setEditing(null); load(); }} />
      )}
    </div>
  );
}
