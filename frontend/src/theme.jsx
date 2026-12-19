import React, { createContext, useContext, useEffect, useState } from 'react';
import { Icon } from './ui';

const ThemeContext = createContext(null);
const key = 'skillswap.appearance';
const choices = ['system', 'light', 'dark'];
function readPreference() {
  try { const value = localStorage.getItem(key); return choices.includes(value) ? value : 'system'; }
  catch { return 'system'; }
}
export function ThemeProvider({ children }) {
  const [preference, setPreference] = useState(readPreference);
  useEffect(() => {
    const media = window.matchMedia('(prefers-color-scheme: dark)');
    const apply = () => {
      document.documentElement.dataset.theme = preference === 'system' ? (media.matches ? 'dark' : 'light') : preference;
    };
    apply(); media.addEventListener('change', apply);
    return () => media.removeEventListener('change', apply);
  }, [preference]);
  function change(value) {
    if (!choices.includes(value)) return;
    try { localStorage.setItem(key, value); } catch { /* Storage can be disabled. */ }
    setPreference(value);
  }
  return <ThemeContext.Provider value={{ preference, change }}>{children}</ThemeContext.Provider>;
}
export const useTheme = () => useContext(ThemeContext);
export function ThemeControl() {
  const { preference, change } = useTheme();
  return <label className="flex min-h-11 items-center gap-1 rounded-lg border border-line bg-surface px-2 text-muted">
    <Icon name={preference === 'system' ? 'monitor' : preference === 'dark' ? 'moon' : 'sun'} className="hidden h-5 w-5 sm:block"/>
    <span className="sr-only">Appearance</span>
    <select aria-label="Appearance" className="max-w-24 bg-surface text-sm text-ink" value={preference} onChange={e => change(e.target.value)}>
      {choices.map(c => <option key={c} value={c}>{c[0].toUpperCase() + c.slice(1)}</option>)}
    </select>
  </label>;
}
