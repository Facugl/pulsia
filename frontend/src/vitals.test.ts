import { describe, expect, it } from 'vitest';
import type { BloodPressure, Glucose, UserSettings } from './api';
import {
  averageByMoment, byDay, glucoseRefs, glucoseStatus, mediciones, outliers, pressureByTimeOfDay, pressureRefs, pressureStatus,
  statusCounts,
} from './vitals';

const noTargets: UserSettings = {} as UserSettings;
const targets = {
  targetSystolic: 130, targetDiastolic: 85, targetGlucoseFasting: 110, targetGlucoseAfterMeal: 160,
} as UserSettings;

const glucose = (value: number, moment: Glucose['moment'], measuredAt = '2026-12-16T08:00:00') =>
  ({ id: value, value, moment, measuredAt } as Glucose);

describe('presión', () => {
  it('clasifica con las referencias generales', () => {
    expect(pressureStatus(115, 75).label).toBe('Normal');
    expect(pressureStatus(125, 78).label).toBe('Elevada');
    expect(pressureStatus(142, 85).label).toBe('Alta');
    expect(pressureStatus(185, 100).level).toBe('critical');
    expect(pressureStatus(85, 55).level).toBe('low');
  });

  it('usa el objetivo propio cuando está cargado', () => {
    expect(pressureStatus(128, 84, targets)).toEqual({ level: 'good', label: 'En tu objetivo' });
    expect(pressureStatus(132, 80, targets)).toEqual({ level: 'warning', label: 'Sobre tu objetivo' });
  });

  it('las alarmas y los valores altos se marcan aunque haya objetivo', () => {
    expect(pressureStatus(190, 95, targets).level).toBe('critical');
    expect(pressureStatus(88, 58, targets).level).toBe('low');
    expect(pressureStatus(168, 102, targets)).toEqual({ level: 'serious', label: 'Alta' });
    expect(pressureStatus(135, 80, targets).label).toBe('Sobre tu objetivo');
  });

  it('un objetivo a medias no cuenta', () => {
    expect(pressureStatus(125, 78, { targetSystolic: 130 } as UserSettings).label).toBe('Elevada');
    expect(pressureRefs({ targetSystolic: 130 } as UserSettings).map((r) => r.value)).toEqual([120, 80]);
    expect(pressureRefs(targets).map((r) => r.value)).toEqual([130, 85]);
  });
});

describe('glucosa', () => {
  it('distingue ayunas de después de comer', () => {
    expect(glucoseStatus(110, 'FASTING').label).toBe('Elevada');
    expect(glucoseStatus(110, 'AFTER_MEAL').label).toBe('Normal');
    expect(glucoseStatus(130, 'FASTING').label).toBe('Alta');
    expect(glucoseStatus(210, 'AFTER_MEAL').label).toBe('Alta');
  });

  it('usa el objetivo del momento correspondiente', () => {
    expect(glucoseStatus(105, 'FASTING', targets).label).toBe('En tu objetivo');
    expect(glucoseStatus(115, 'BEFORE_MEAL', targets).label).toBe('Sobre tu objetivo');
    expect(glucoseStatus(150, 'AFTER_MEAL', targets).label).toBe('En tu objetivo');
    expect(glucoseStatus(65, 'FASTING', targets).level).toBe('low');
    expect(glucoseStatus(320, 'AFTER_MEAL', targets).level).toBe('critical');
    expect(glucoseStatus(226, 'AFTER_MEAL', targets)).toEqual({ level: 'serious', label: 'Alta' });
    expect(glucoseStatus(130, 'FASTING', targets)).toEqual({ level: 'serious', label: 'Alta' });
  });

  it('arma las líneas de referencia', () => {
    expect(glucoseRefs(noTargets).map((r) => r.value)).toEqual([70, 140]);
    expect(glucoseRefs(targets).map((r) => r.value)).toEqual([70, 110, 160]);
    expect(glucoseRefs(noTargets, true).map((r) => r.value)).toEqual([70, 100, 140]);
  });

  it('promedia por momento sin mezclar ayunas con post-comida', () => {
    const res = averageByMoment([glucose(90, 'FASTING'), glucose(100, 'FASTING'), glucose(150, 'AFTER_MEAL'), glucose(120, null)]);
    expect(res.map((r) => [r.moment, r.avg, r.count])).toEqual([
      ['FASTING', 95, 2], ['AFTER_MEAL', 150, 1], [null, 120, 1],
    ]);
  });
});

describe('historial', () => {
  it('agrupa por día manteniendo el orden', () => {
    const groups = byDay([
      glucose(1, null, '2026-12-16T20:00:00'), glucose(2, null, '2026-12-16T08:00:00'), glucose(3, null, '2026-12-15T09:00:00'),
    ]);
    expect(groups.map((g) => [g.date, g.items.length])).toEqual([['2026-12-16', 2], ['2026-12-15', 1]]);
  });

  it('pluraliza mediciones', () => {
    expect(mediciones(1)).toBe('1 medición');
    expect(mediciones(3)).toBe('3 mediciones');
  });
});

describe('resumen del informe', () => {
  const bp = (s: number, d: number, measuredAt: string) => ({ id: s, systolic: s, diastolic: d, measuredAt }) as BloodPressure;

  it('cuenta mediciones por estado, de baja a muy alta', () => {
    const counts = statusCounts([pressureStatus(150, 95), pressureStatus(115, 75), pressureStatus(118, 70), pressureStatus(85, 55)]);
    expect(counts.map((c) => [c.level, c.count])).toEqual([['low', 1], ['good', 2], ['serious', 1]]);
  });

  it('lista primero los valores más graves', () => {
    const items = [bp(150, 95, '2026-12-20T08:00:00'), bp(190, 100, '2026-12-18T08:00:00'), bp(120, 78, '2026-12-21T08:00:00'), bp(145, 92, '2026-12-22T08:00:00')];
    expect(outliers(items, (r) => pressureStatus(r.systolic, r.diastolic)).map((o) => o.item.systolic)).toEqual([190, 145, 150]);
  });

  it('separa mañana de tarde solo si hay de las dos', () => {
    expect(pressureByTimeOfDay([bp(130, 85, '2026-12-20T08:00:00')])).toBeNull();
    const res = pressureByTimeOfDay([bp(130, 86, '2026-12-20T08:00:00'), bp(140, 90, '2026-12-20T09:00:00'), bp(120, 80, '2026-12-20T21:00:00')]);
    expect(res).toEqual({ morning: { systolic: 135, diastolic: 88, count: 2 }, later: { systolic: 120, diastolic: 80, count: 1 } });
  });
});
