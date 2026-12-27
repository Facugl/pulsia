import { useState, type FormEvent } from 'react';
import { useAuth } from '../auth';
import { api, MOMENT_LABELS, type BloodPressure, type Glucose, type GlucoseMoment } from '../api';
import { glucoseStatus, nowLocalInput, pressureStatus, toInputValue } from '../vitals';
import { FormActions } from './EntryForms';
import Field from './Field';
import Sheet from './Sheet';
import StatusTag from './StatusTag';
import { useSubmit } from './useSubmit';

interface Props<T> {
  item?: T;
  onClose: () => void;
  onSaved: () => void;
}

const BP_NOTES = ['En reposo', 'Al despertar', 'Después de caminar', 'Después de la medicación'];
const GLUCOSE_NOTES = ['Después del desayuno', 'Después del almuerzo', 'Después de la cena', 'Después de hacer ejercicio'];

const num = (s: string) => (s.trim() === '' ? null : Number(s));

function NoteField({ value, onChange, suggestions, error }:
  { value: string; onChange: (v: string) => void; suggestions: string[]; error?: string }) {
  return (
    <Field label="Nota (opcional)" error={error}>
      <input value={value} onChange={(e) => onChange(e.target.value)} maxLength={255} placeholder="Ej: en reposo" />
      <div className="chips">
        {suggestions.map((s) => (
          <button type="button" key={s} className={value === s ? 'seg small active' : 'seg small'}
            onClick={() => onChange(value === s ? '' : s)}>
            {s}
          </button>
        ))}
      </div>
    </Field>
  );
}

function WhenField({ value, onChange, error }: { value: string; onChange: (v: string) => void; error?: string }) {
  return (
    <Field label="Fecha y hora de la medición" error={error}>
      <input type="datetime-local" value={value} max={nowLocalInput()} required
        onChange={(e) => onChange(e.target.value)} />
    </Field>
  );
}

export function BloodPressureForm({ item, onClose, onSaved }: Props<BloodPressure>) {
  const [systolic, setSystolic] = useState(item ? String(item.systolic) : '');
  const [diastolic, setDiastolic] = useState(item ? String(item.diastolic) : '');
  const [measuredAt, setMeasuredAt] = useState(item ? toInputValue(item.measuredAt) : nowLocalInput());
  const [notes, setNotes] = useState(item?.notes ?? '');
  const { busy, error, fieldErrors, run } = useSubmit();

  const targets = useAuth().user?.settings;
  const sys = num(systolic);
  const dia = num(diastolic);
  const preview = sys && dia && sys > dia ? pressureStatus(sys, dia, targets) : null;

  const submit = (e: FormEvent) => {
    e.preventDefault();
    run(async () => {
      const body = { systolic: sys, diastolic: dia, measuredAt, notes };
      if (item) await api.put(`/api/vitals/blood-pressure/${item.id}`, body);
      else await api.post('/api/vitals/blood-pressure', body);
      onSaved();
    });
  };
  const remove = () => run(async () => {
    await api.del(`/api/vitals/blood-pressure/${item!.id}`);
    onSaved();
  });

  return (
    <Sheet title={item ? 'Editar presión' : 'Registrar presión'} onClose={onClose}>
      <form onSubmit={submit} className="form">
        <div className="row">
          <Field label="Máxima (sistólica)" error={fieldErrors.systolic}>
            <input className="big-number" type="number" inputMode="numeric" min={40} max={300} required autoFocus
              value={systolic} onChange={(e) => setSystolic(e.target.value)} placeholder="120" />
          </Field>
          <span className="bp-slash" aria-hidden="true">/</span>
          <Field label="Mínima (diastólica)" error={fieldErrors.diastolic}>
            <input className="big-number" type="number" inputMode="numeric" min={20} max={200} required
              value={diastolic} onChange={(e) => setDiastolic(e.target.value)} placeholder="80" />
          </Field>
        </div>
        <p className="muted small preview">
          mmHg {preview && <StatusTag status={preview} />}
        </p>
        <WhenField value={measuredAt} onChange={setMeasuredAt} error={fieldErrors.measuredAt} />
        <NoteField value={notes} onChange={setNotes} suggestions={BP_NOTES} error={fieldErrors.notes} />
        <FormActions busy={busy} error={error} onDelete={item ? remove : undefined} />
      </form>
    </Sheet>
  );
}

export function GlucoseForm({ item, onClose, onSaved }: Props<Glucose>) {
  const [value, setValue] = useState(item ? String(item.value) : '');
  const [moment, setMoment] = useState<GlucoseMoment | null>(item?.moment ?? null);
  const [measuredAt, setMeasuredAt] = useState(item ? toInputValue(item.measuredAt) : nowLocalInput());
  const [notes, setNotes] = useState(item?.notes ?? '');
  const { busy, error, fieldErrors, run } = useSubmit();

  const targets = useAuth().user?.settings;
  const v = num(value);
  const preview = v && v >= 10 ? glucoseStatus(v, moment, targets) : null;

  const submit = (e: FormEvent) => {
    e.preventDefault();
    run(async () => {
      const body = { value: v, moment, measuredAt, notes };
      if (item) await api.put(`/api/vitals/glucose/${item.id}`, body);
      else await api.post('/api/vitals/glucose', body);
      onSaved();
    });
  };
  const remove = () => run(async () => {
    await api.del(`/api/vitals/glucose/${item!.id}`);
    onSaved();
  });

  return (
    <Sheet title={item ? 'Editar glucosa' : 'Registrar glucosa'} onClose={onClose}>
      <form onSubmit={submit} className="form">
        <Field label="Glucosa (mg/dL)" error={fieldErrors.value}>
          <input className="big-number" type="number" inputMode="numeric" min={10} max={1000} required autoFocus
            value={value} onChange={(e) => setValue(e.target.value)} placeholder="95" />
        </Field>
        <Field label="Momento del día (opcional)" error={fieldErrors.moment}>
          <div className="segmented">
            {(Object.keys(MOMENT_LABELS) as GlucoseMoment[]).map((m) => (
              <button type="button" key={m} className={m === moment ? 'seg active' : 'seg'}
                aria-pressed={m === moment} onClick={() => setMoment(m === moment ? null : m)}>
                {MOMENT_LABELS[m]}
              </button>
            ))}
          </div>
        </Field>
        {preview && (
          <p className="muted small preview">
            <StatusTag status={preview} />
            {!moment && <span>Elegí el momento para una referencia más precisa</span>}
          </p>
        )}
        <WhenField value={measuredAt} onChange={setMeasuredAt} error={fieldErrors.measuredAt} />
        <NoteField value={notes} onChange={setNotes} suggestions={GLUCOSE_NOTES} error={fieldErrors.notes} />
        <FormActions busy={busy} error={error} onDelete={item ? remove : undefined} />
      </form>
    </Sheet>
  );
}
