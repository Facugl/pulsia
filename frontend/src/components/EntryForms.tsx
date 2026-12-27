import { useState, type FormEvent } from 'react';
import { api, MEAL_LABELS, type Appointment, type DietEntry, type MealType, type Study } from '../api';
import DeleteButton from './DeleteButton';
import Field from './Field';
import Sheet from './Sheet';
import { useSubmit } from './useSubmit';

interface FormProps<T> {
  date: string;
  item?: T;
  onClose: () => void;
  onSaved: () => void;
}

export function FormActions({ busy, onDelete, error }: { busy: boolean; onDelete?: () => void; error: string | null }) {
  return (
    <>
      {error && <p className="error">{error}</p>}
      <div className="form-actions">
        {onDelete && (
          <DeleteButton onConfirm={onDelete} disabled={busy} />
        )}
        <button type="submit" className="btn primary" disabled={busy}>
          {busy ? 'Guardando…' : 'Guardar'}
        </button>
      </div>
    </>
  );
}

export function DietForm({ date, item, onClose, onSaved }: FormProps<DietEntry>) {
  const [mealType, setMealType] = useState<MealType>(item?.mealType ?? 'BREAKFAST');
  const [description, setDescription] = useState(item?.description ?? '');
  const [day, setDay] = useState(item?.date ?? date);
  const { busy, error, fieldErrors, run } = useSubmit();

  const submit = (e: FormEvent) => {
    e.preventDefault();
    run(async () => {
      const body = { date: day, mealType, description, completed: item?.completed ?? false };
      if (item) await api.put(`/api/diet/${item.id}`, body);
      else await api.post('/api/diet', body);
      onSaved();
    });
  };
  const remove = () => run(async () => { await api.del(`/api/diet/${item!.id}`); onSaved(); });

  return (
    <Sheet title={item ? 'Editar comida' : 'Nueva comida'} onClose={onClose}>
      <form onSubmit={submit} className="form">
        <Field label="Comida">
          <div className="segmented">
            {(Object.keys(MEAL_LABELS) as MealType[]).map((m) => (
              <button type="button" key={m} className={m === mealType ? 'seg active' : 'seg'} onClick={() => setMealType(m)}>
                {MEAL_LABELS[m]}
              </button>
            ))}
          </div>
        </Field>
        <Field label="¿Qué vas a comer?" error={fieldErrors.description}>
          <textarea value={description} onChange={(e) => setDescription(e.target.value)} rows={3} required autoFocus
            placeholder="Ej: avena con banana y un café" maxLength={500} />
        </Field>
        <Field label="Día" error={fieldErrors.date}>
          <input type="date" value={day} onChange={(e) => setDay(e.target.value)} required />
        </Field>
        <FormActions busy={busy} error={error} onDelete={item ? remove : undefined} />
      </form>
    </Sheet>
  );
}

export function StudyForm({ date, item, onClose, onSaved }: FormProps<Study>) {
  const [name, setName] = useState(item?.name ?? '');
  const [time, setTime] = useState(item?.time.slice(0, 5) ?? '08:00');
  const [day, setDay] = useState(item?.date ?? date);
  const [notes, setNotes] = useState(item?.notes ?? '');
  const { busy, error, fieldErrors, run } = useSubmit();

  const submit = (e: FormEvent) => {
    e.preventDefault();
    run(async () => {
      const body = { date: day, time, name, notes, completed: item?.completed ?? false };
      if (item) await api.put(`/api/studies/${item.id}`, body);
      else await api.post('/api/studies', body);
      onSaved();
    });
  };
  const remove = () => run(async () => { await api.del(`/api/studies/${item!.id}`); onSaved(); });

  return (
    <Sheet title={item ? 'Editar estudio' : 'Nuevo estudio'} onClose={onClose}>
      <form onSubmit={submit} className="form">
        <Field label="Estudio" error={fieldErrors.name}>
          <input value={name} onChange={(e) => setName(e.target.value)} required autoFocus maxLength={150}
            placeholder="Ej: análisis de sangre, ecografía" />
        </Field>
        <div className="row">
          <Field label="Día" error={fieldErrors.date}>
            <input type="date" value={day} onChange={(e) => setDay(e.target.value)} required />
          </Field>
          <Field label="Hora" error={fieldErrors.time}>
            <input type="time" value={time} onChange={(e) => setTime(e.target.value)} required />
          </Field>
        </div>
        <Field label="Notas (opcional)" error={fieldErrors.notes}>
          <input value={notes} onChange={(e) => setNotes(e.target.value)} maxLength={500}
            placeholder="Ej: en ayunas, llevar orden" />
        </Field>
        <FormActions busy={busy} error={error} onDelete={item ? remove : undefined} />
      </form>
    </Sheet>
  );
}

export function AppointmentForm({ date, item, onClose, onSaved }: FormProps<Appointment>) {
  const [doctor, setDoctor] = useState(item?.doctor ?? '');
  const [specialty, setSpecialty] = useState(item?.specialty ?? '');
  const [time, setTime] = useState(item?.time.slice(0, 5) ?? '09:00');
  const [day, setDay] = useState(item?.date ?? date);
  const [location, setLocation] = useState(item?.location ?? '');
  const [notes, setNotes] = useState(item?.notes ?? '');
  const { busy, error, fieldErrors, run } = useSubmit();

  const submit = (e: FormEvent) => {
    e.preventDefault();
    run(async () => {
      const body = { date: day, time, doctor, specialty, location, notes, completed: item?.completed ?? false };
      if (item) await api.put(`/api/appointments/${item.id}`, body);
      else await api.post('/api/appointments', body);
      onSaved();
    });
  };
  const remove = () => run(async () => { await api.del(`/api/appointments/${item!.id}`); onSaved(); });

  return (
    <Sheet title={item ? 'Editar turno' : 'Nuevo turno'} onClose={onClose}>
      <form onSubmit={submit} className="form">
        <Field label="Doctor/a" error={fieldErrors.doctor}>
          <input value={doctor} onChange={(e) => setDoctor(e.target.value)} required autoFocus maxLength={150}
            placeholder="Ej: Dra. Pérez" />
        </Field>
        <Field label="Especialidad (opcional)" error={fieldErrors.specialty}>
          <input value={specialty} onChange={(e) => setSpecialty(e.target.value)} maxLength={100}
            placeholder="Ej: Cardiología" />
        </Field>
        <div className="row">
          <Field label="Día" error={fieldErrors.date}>
            <input type="date" value={day} onChange={(e) => setDay(e.target.value)} required />
          </Field>
          <Field label="Hora" error={fieldErrors.time}>
            <input type="time" value={time} onChange={(e) => setTime(e.target.value)} required />
          </Field>
        </div>
        <Field label="Lugar / dirección (opcional)" error={fieldErrors.location}>
          <input value={location} onChange={(e) => setLocation(e.target.value)} maxLength={255}
            placeholder="Ej: Av. Belgrano 123, consultorio 4" />
        </Field>
        <Field label="Notas (opcional)" error={fieldErrors.notes}>
          <input value={notes} onChange={(e) => setNotes(e.target.value)} maxLength={500} />
        </Field>
        <FormActions busy={busy} error={error} onDelete={item ? remove : undefined} />
      </form>
    </Sheet>
  );
}
