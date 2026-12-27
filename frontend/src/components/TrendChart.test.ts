import { describe, expect, it } from 'vitest';
import { niceScale, xLabel } from './TrendChart';

const HOUR = 3_600_000;

describe('TrendChart', () => {
  it('redondea la escala a pasos prolijos que contienen los datos', () => {
    const s = niceScale(72, 148);
    expect(s.min).toBeLessThanOrEqual(72);
    expect(s.max).toBeGreaterThanOrEqual(148);
    expect(s.ticks.length).toBeLessThanOrEqual(6);
    expect(s.ticks[1] - s.ticks[0]).toBe(20);
  });

  it('en rangos largos muestra solo la fecha', () => {
    const t = new Date(2026, 11, 16, 8, 0).getTime();
    expect(xLabel(t, 10 * 24 * HOUR)).toBe('16 dic');
  });

  it('en rangos cortos muestra la hora y el día cuando cambia', () => {
    const t1 = new Date(2026, 11, 16, 8, 0).getTime();
    const t2 = new Date(2026, 11, 16, 20, 30).getTime();
    const t3 = new Date(2026, 11, 17, 7, 15).getTime();
    expect(xLabel(t1, 30 * HOUR)).toBe('16 dic 08:00');
    expect(xLabel(t2, 30 * HOUR, t1)).toBe('20:30');
    expect(xLabel(t3, 30 * HOUR, t2)).toBe('17 dic 07:15');
  });
});
