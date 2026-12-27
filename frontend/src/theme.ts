// Tema claro / oscuro. "auto" sigue la configuración del dispositivo.
// index.html aplica el tema antes de que cargue React, para que no haya parpadeo.

export type ThemePref = 'auto' | 'light' | 'dark';

const KEY = 'pulsia.theme';
const media = window.matchMedia('(prefers-color-scheme: dark)');

export const getThemePref = (): ThemePref => {
  const v = localStorage.getItem(KEY);
  return v === 'light' || v === 'dark' ? v : 'auto';
};

export function applyTheme(pref: ThemePref = getThemePref()) {
  const dark = pref === 'dark' || (pref === 'auto' && media.matches);
  document.documentElement.dataset.theme = dark ? 'dark' : 'light';
  document.querySelector('meta[name="theme-color"]')?.setAttribute('content', dark ? '#1a1418' : '#db2777');
}

export function setThemePref(pref: ThemePref) {
  if (pref === 'auto') localStorage.removeItem(KEY);
  else localStorage.setItem(KEY, pref);
  applyTheme(pref);
}

// Si el tema es "auto" y el dispositivo cambia de modo, acompañarlo
media.addEventListener('change', () => applyTheme());
