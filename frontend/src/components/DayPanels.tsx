import { useState, type ReactNode } from 'react';
import { Link } from 'react-router-dom';
import { api, MEAL_LABELS, setDoseTaken, type Appointment, type DayView, type DietEntry, type Study } from '../api';
import { hhmm } from '../dates';
import Check from './Check';
import { AppointmentForm, DietForm, StudyForm } from './EntryForms';

type Editing =
  | { kind: 'diet'; item?: DietEntry }
  | { kind: 'study'; item?: Study }
  | { kind: 'appointment'; item?: Appointment }
  | null;

function Section({ title, icon, onAdd, children, empty }: {
  title: string; icon: string; onAdd?: () => void; children: ReactNode; empty: boolean;
}) {
  return (
    <section className="card">
      <div className="card-header">
        <h3>
          <span aria-hidden>{icon}</span> {title}
        </h3>
        {onAdd && (
          <button className="add-btn" onClick={onAdd} aria-label={`Agregar ${title.toLowerCase()}`}>
            ＋
          </button>
        )}
      </div>
      {empty ? <p className="muted small">Nada cargado.</p> : <ul className="list">{children}</ul>}
    </section>
  );
}

/** Las 4 secciones de un día (medicación, turnos, estudios, dieta) con alta/edición y checks. */
export default function DayPanels({ day, onChange }: { day: DayView; onChange: () => void }) {
  const [editing, setEditing] = useState<Editing>(null);
  const close = () => setEditing(null);
  const saved = () => {
    setEditing(null);
    onChange();
  };

  const toggle = async (fn: () => Promise<unknown>) => {
    await fn();
    onChange();
  };

  return (
    <>
      <Section title="Medicación" icon="💊" empty={day.medications.length === 0}>
        {day.medications.map((d) => (
          <li key={`${d.medicationId}-${d.time}`} className={d.taken ? 'item done' : 'item'}>
            <Check checked={d.taken} label={`Tomé ${d.name}`} onChange={(v) => toggle(() => setDoseTaken(d, v))} />
            <div className="item-body">
              <strong>{d.name}</strong>
              <span className="muted small">{d.dose}</span>
            </div>
            <span className="time">{hhmm(d.time)}</span>
          </li>
        ))}
      </Section>
      {day.medications.length === 0 && (
        <p className="muted small hint">
          Las pastillas se cargan una sola vez en <Link to="/medicacion">Medicación</Link> y aparecen todos los días.
        </p>
      )}

      <Section title="Turnos" icon="🩺" empty={day.appointments.length === 0}
        onAdd={() => setEditing({ kind: 'appointment' })}>
        {day.appointments.map((a) => (
          <li key={a.id} className={a.completed ? 'item done clickable' : 'item clickable'}
            onClick={() => setEditing({ kind: 'appointment', item: a })}>
            <Check checked={a.completed} label="Turno realizado"
              onChange={(v) => toggle(() => api.patch(`/api/appointments/${a.id}/completed`, { completed: v }))} />
            <div className="item-body">
              <strong>{a.doctor}</strong>
              {a.specialty && <span className="muted small">{a.specialty}</span>}
              {a.location && <span className="muted small">📍 {a.location}</span>}
            </div>
            <span className="time">{hhmm(a.time)}</span>
          </li>
        ))}
      </Section>

      <Section title="Estudios" icon="🧪" empty={day.studies.length === 0} onAdd={() => setEditing({ kind: 'study' })}>
        {day.studies.map((s) => (
          <li key={s.id} className={s.completed ? 'item done clickable' : 'item clickable'}
            onClick={() => setEditing({ kind: 'study', item: s })}>
            <Check checked={s.completed} label="Estudio realizado"
              onChange={(v) => toggle(() => api.patch(`/api/studies/${s.id}/completed`, { completed: v }))} />
            <div className="item-body">
              <strong>{s.name}</strong>
              {s.notes && <span className="muted small">📝 {s.notes}</span>}
            </div>
            <span className="time">{hhmm(s.time)}</span>
          </li>
        ))}
      </Section>

      <Section title="Dieta" icon="🥗" empty={day.diet.length === 0} onAdd={() => setEditing({ kind: 'diet' })}>
        {day.diet.map((m) => (
          <li key={m.id} className={m.completed ? 'item done clickable' : 'item clickable'}
            onClick={() => setEditing({ kind: 'diet', item: m })}>
            <Check checked={m.completed} label="Comida cumplida"
              onChange={(v) => toggle(() => api.patch(`/api/diet/${m.id}/completed`, { completed: v }))} />
            <div className="item-body">
              <span className="tag">{MEAL_LABELS[m.mealType]}</span>
              <span>{m.description}</span>
            </div>
          </li>
        ))}
      </Section>

      {editing?.kind === 'diet' && <DietForm date={day.date} item={editing.item} onClose={close} onSaved={saved} />}
      {editing?.kind === 'study' && <StudyForm date={day.date} item={editing.item} onClose={close} onSaved={saved} />}
      {editing?.kind === 'appointment' && (
        <AppointmentForm date={day.date} item={editing.item} onClose={close} onSaved={saved} />
      )}
    </>
  );
}
