import { afterEach, describe, expect, it, vi } from 'vitest';
import { addDays, longDate, nowDate, parseLocalDateTime, relativeDay, setServerOffset, shortDate, todayISO } from './dates';

describe('dates', () => {
  afterEach(() => {
    setServerOffset(0);
    vi.useRealTimers();
  });

  it('suma días cruzando meses y años', () => {
    expect(addDays('2026-12-30', 3)).toBe('2027-01-02');
    expect(addDays('2026-03-01', -1)).toBe('2026-02-28');
  });

  it('formatea fechas en castellano', () => {
    expect(longDate('2026-12-16')).toBe('miércoles 16 de diciembre');
    expect(shortDate('2026-01-05')).toBe('5 ene');
  });

  it('nombra hoy, mañana y el resto de los días', () => {
    expect(relativeDay('2026-12-16', '2026-12-16')).toBe('Hoy');
    expect(relativeDay('2026-12-17', '2026-12-16')).toBe('Mañana');
    expect(relativeDay('2026-12-18', '2026-12-16')).toBe('vie 18 dic');
  });

  it('lee fecha y hora sin zona como hora local', () => {
    const d = parseLocalDateTime('2026-12-16T07:05:30');
    expect([d.getFullYear(), d.getMonth(), d.getDate(), d.getHours(), d.getMinutes(), d.getSeconds()])
      .toEqual([2026, 11, 16, 7, 5, 30]);
  });

  it('usa la hora del servidor cuando el desfase es grande', () => {
    vi.useFakeTimers();
    vi.setSystemTime(new Date(2026, 11, 16, 23, 30));
    expect(todayISO()).toBe('2026-12-16');

    setServerOffset(60 * 60_000); // el servidor va una hora adelantado: ya es mañana
    expect(todayISO()).toBe('2026-12-17');
  });

  it('ignora desfases chicos por latencia', () => {
    vi.useFakeTimers();
    vi.setSystemTime(new Date(2026, 11, 16, 12, 0));
    setServerOffset(20_000);
    expect(nowDate().getTime()).toBe(new Date(2026, 11, 16, 12, 0).getTime());
  });
});
