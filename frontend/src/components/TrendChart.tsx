import { useEffect, useLayoutEffect, useMemo, useRef, useState, type KeyboardEvent, type PointerEvent } from 'react';
import { flushSync } from 'react-dom';

export interface Series {
  label: string;     // nombre completo (leyenda y tooltip)
  short: string;     // etiqueta directa al final de la línea
  className: string; // define el color de la serie vía CSS (.series-1, .series-2)
}

export interface Point {
  t: number;         // milisegundos
  values: (number | null)[];  // un valor por serie, mismo orden que `series` (null = esa serie no tiene valor acá)
  title: string;     // fecha/hora para el tooltip
  sub?: string;      // detalle extra (momento del día, nota)
}

export interface RefLine { value: number; label: string }

interface Props {
  series: Series[];
  points: Point[];   // orden cronológico ascendente
  refs?: RefLine[];
  unit: string;
  ariaLabel: string;
  height?: number;
  /** false = solo puntos, sin unirlos (cuando los valores no son comparables entre sí) */
  connect?: boolean;
}

const M = { top: 14, right: 58, bottom: 26, left: 34 };
const MONTHS = ['ene', 'feb', 'mar', 'abr', 'may', 'jun', 'jul', 'ago', 'sep', 'oct', 'nov', 'dic'];
const DAY = 86_400_000;
// Ancho útil de un gráfico en una hoja A4 (794px) con los márgenes y la tarjeta del informe impreso.
// Al imprimir se redibuja a ese ancho; el viewBox ajusta cualquier diferencia chica.
const PRINT_WIDTH = 660;

export function niceScale(lo: number, hi: number) {
  const span = Math.max(hi - lo, 10);
  const step = [5, 10, 20, 25, 50, 100].find((s) => span / s <= 5) ?? 200;
  const min = Math.floor(lo / step) * step;
  const max = Math.ceil(hi / step) * step;
  const ticks: number[] = [];
  for (let v = min; v <= max; v += step) ticks.push(v);
  return { min, max, ticks };
}

const dayKey = (t: number) => new Date(t).toDateString();

/** Rangos cortos muestran la hora; el día se agrega en el primer tick y cada vez que cambia. */
export function xLabel(t: number, span: number, prev?: number) {
  const d = new Date(t);
  const date = `${d.getDate()} ${MONTHS[d.getMonth()]}`;
  if (span > 2 * DAY) return date;
  const time = `${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`;
  return prev === undefined || dayKey(prev) !== dayKey(t) ? `${date} ${time}` : time;
}

/** Gráfico de líneas en SVG: un solo eje Y, referencias punteadas, crosshair + tooltip. */
export default function TrendChart({ series, points, refs = [], unit, ariaLabel, height: H = 220, connect = true }: Props) {
  const wrapRef = useRef<HTMLDivElement>(null);
  const [width, setWidth] = useState(320);
  const [active, setActive] = useState<number | null>(null);

  useLayoutEffect(() => {
    const el = wrapRef.current;
    if (!el) return;
    const measure = () => setWidth(Math.max(260, Math.round(el.clientWidth)));
    const ro = new ResizeObserver(measure);
    ro.observe(el);
    // flushSync: el redibujo tiene que estar listo antes de que el navegador arme las hojas
    const beforePrint = () => flushSync(() => { setActive(null); setWidth(PRINT_WIDTH); });
    window.addEventListener('beforeprint', beforePrint);
    window.addEventListener('afterprint', measure);
    return () => {
      ro.disconnect();
      window.removeEventListener('beforeprint', beforePrint);
      window.removeEventListener('afterprint', measure);
    };
  }, []);

  useEffect(() => setActive(null), [points]);

  const geo = useMemo(() => {
    const all = points.flatMap((p) => p.values).filter((v): v is number => v != null).concat(refs.map((r) => r.value));
    const y = niceScale(Math.min(...all), Math.max(...all));
    let t0 = points[0].t;
    let t1 = points[points.length - 1].t;
    if (t1 - t0 < 60 * 60_000) { t0 -= 12 * 3_600_000; t1 += 12 * 3_600_000; }
    const pad = (t1 - t0) * 0.03;
    t0 -= pad; t1 += pad;
    const pw = width - M.left - M.right;
    const ph = H - M.top - M.bottom;
    const sx = (t: number) => M.left + ((t - t0) / (t1 - t0)) * pw;
    const sy = (v: number) => M.top + ph - ((v - y.min) / (y.max - y.min)) * ph;
    const short = t1 - t0 <= 2 * DAY; // etiquetas con fecha y hora: más anchas, menos ticks
    const nTicks = Math.max(2, Math.min(5, Math.floor(pw / (short ? 105 : 80))));
    const xTicks: { x: number; label: string }[] = [];
    let prev: number | undefined;
    for (let i = 0; i < nTicks; i++) {
      const t = t0 + pad + ((t1 - t0 - 2 * pad) * i) / (nTicks - 1);
      const label = xLabel(t, t1 - t0, prev);
      prev = t;
      if (!xTicks.some((k) => k.label === label)) xTicks.push({ x: sx(t), label });
    }
    return { y, sx, sy, pw, ph, xTicks };
  }, [points, refs, width, H]);

  const { y, sx, sy, pw, xTicks } = geo;
  // Etiquetas directas con el último valor de cada serie, separadas si quedan encimadas
  const endLabels = series.flatMap((s, i) => {
    const v = [...points].reverse().find((p) => p.values[i] != null)?.values[i];
    return v == null ? [] : [{ s, y: sy(v), v }];
  });
  endLabels.sort((a, b) => a.y - b.y);
  for (let i = 1; i < endLabels.length; i++) {
    if (endLabels[i].y - endLabels[i - 1].y < 14) endLabels[i].y = endLabels[i - 1].y + 14;
  }

  const nearest = (clientX: number) => {
    const rect = wrapRef.current!.getBoundingClientRect();
    const x = clientX - rect.left;
    let best = 0;
    for (let i = 1; i < points.length; i++) {
      if (Math.abs(sx(points[i].t) - x) < Math.abs(sx(points[best].t) - x)) best = i;
    }
    return best;
  };
  const onPointer = (e: PointerEvent) => setActive(nearest(e.clientX));
  const onKey = (e: KeyboardEvent) => {
    if (e.key === 'ArrowRight') setActive((a) => Math.min(points.length - 1, (a ?? -1) + 1));
    else if (e.key === 'ArrowLeft') setActive((a) => Math.max(0, (a ?? points.length) - 1));
    else if (e.key === 'Escape') setActive(null);
    else return;
    e.preventDefault();
  };

  const ap = active != null ? points[active] : null;
  const tipLeft = ap ? Math.min(Math.max(sx(ap.t), 80), width - 80) : 0;

  return (
    <div className="chart">
      {series.length > 1 && (
        <div className="legend">
          {series.map((s) => (
            <span key={s.label} className={s.className}><i className="key" />{s.label}</span>
          ))}
        </div>
      )}
      <div ref={wrapRef} className="chart-plot" tabIndex={0} role="img" aria-label={ariaLabel}
        onPointerMove={onPointer} onPointerDown={onPointer} onPointerLeave={() => setActive(null)}
        onKeyDown={onKey} onBlur={() => setActive(null)}>
        <svg width={width} height={H} viewBox={`0 0 ${width} ${H}`} aria-hidden="true">
          {/* Grilla y eje Y */}
          {y.ticks.map((v) => (
            <g key={v}>
              <line className="grid" x1={M.left} x2={M.left + pw} y1={sy(v)} y2={sy(v)} />
              <text className="axis" x={M.left - 6} y={sy(v)} dy="0.32em" textAnchor="end">{v}</text>
            </g>
          ))}
          {xTicks.map((k) => (
            <text key={k.label} className="axis" x={k.x} y={H - 6} textAnchor="middle">{k.label}</text>
          ))}

          {/* Referencias: debajo de las líneas */}
          {refs.map((r) => (
            <g key={r.label}>
              <line className="ref" x1={M.left} x2={M.left + pw} y1={sy(r.value)} y2={sy(r.value)} />
              <text className="ref-label" x={M.left + 4} y={sy(r.value) - 4}>{r.label} {r.value}</text>
            </g>
          ))}

          {ap && <line className="crosshair" x1={sx(ap.t)} x2={sx(ap.t)} y1={M.top} y2={H - M.bottom} />}

          {series.map((s, i) => (
            <g key={s.label} className={s.className}>
              {connect && points.length > 1 && (
                <path className="line" d={points.filter((p) => p.values[i] != null)
                  .map((p, j) => `${j ? 'L' : 'M'}${sx(p.t)},${sy(p.values[i]!)}`).join('')} />
              )}
              {points.map((p, j) => (
                p.values[i] != null && <circle key={j} className="marker" cx={sx(p.t)} cy={sy(p.values[i]!)} r={j === active ? 6 : 4} />
              ))}
            </g>
          ))}

          {endLabels.map(({ s, y: ly, v }) => (
            <text key={s.label} className="end-label" x={M.left + pw + 8} y={ly} dy="0.32em">
              <tspan className="end-value">{v}</tspan> {s.short}
            </text>
          ))}
        </svg>

        {ap && (
          <div className="tooltip" style={{ left: tipLeft }} role="status">
            <div className="tooltip-title">{ap.title}</div>
            {series.map((s, i) => ap.values[i] != null && (
              <div key={s.label} className={`tooltip-row ${s.className}`}>
                <i className="key" /><strong>{ap.values[i]}</strong> <span>{series.length > 1 ? s.label : unit}</span>
              </div>
            ))}
            {ap.sub && <div className="tooltip-sub">{ap.sub}</div>}
          </div>
        )}
      </div>
    </div>
  );
}
