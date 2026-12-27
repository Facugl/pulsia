/** Checkbox grande, fácil de tocar. */
export default function Check({ checked, onChange, label }: { checked: boolean; onChange: (v: boolean) => void; label: string }) {
  return (
    <button
      type="button"
      className={checked ? 'check checked' : 'check'}
      aria-pressed={checked}
      aria-label={label}
      onClick={(e) => {
        e.stopPropagation();
        onChange(!checked);
      }}
    >
      {checked ? '✓' : ''}
    </button>
  );
}
