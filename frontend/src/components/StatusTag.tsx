import { statusIcon, type Status } from '../vitals';

/** Estado con ícono + texto: el color nunca es la única señal. */
export default function StatusTag({ status }: { status: Status }) {
  return (
    <span className={`status status-${status.level}`}>
      <span aria-hidden="true">{statusIcon(status)}</span> {status.label}
    </span>
  );
}
