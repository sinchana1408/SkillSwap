import React, { useEffect, useId, useRef } from 'react';
import { createPortal } from 'react-dom';
import { navigate } from './navigation';

// Consistent 24px stroke icons, following the Lucide icon conventions.
const paths = {
  swap: <><path d="M4 7h15m-4-4 4 4-4 4M20 17H5m4-4-4 4 4 4"/></>,
  dashboard: <><rect x="3" y="3" width="8" height="8" rx="2"/><rect x="13" y="3" width="8" height="5" rx="2"/><rect x="3" y="13" width="8" height="8" rx="2"/><rect x="13" y="10" width="8" height="11" rx="2"/></>,
  search: <><circle cx="11" cy="11" r="7"/><path d="m16 16 5 5"/></>,
  sparkles: <><path d="m12 3 2.2 6.8L21 12l-6.8 2.2L12 21l-2.2-6.8L3 12l6.8-2.2L12 3ZM19 2v4m-2-2h4"/></>,
  book: <><path d="M3 5.5c3.5-1 6.5-.5 9 1.5 2.5-2 5.5-2.5 9-1.5v13c-3.5-1-6.5-.5-9 1.5-2.5-2-5.5-2.5-9-1.5zM12 7v13"/></>,
  requests: <><path d="M3 8h17m-4-4 4 4-4 4M21 16H4m4-4-4 4 4 4"/></>,
  calendar: <><rect x="3" y="5" width="18" height="16" rx="2"/><path d="M7 3v4m10-4v4M3 10h18m-13 4h2m4 0h2m-8 3h2"/></>,
  star: <path d="m12 3 2.8 5.7 6.2.9-4.5 4.4 1.1 6.2-5.6-3-5.6 3 1.1-6.2L3 9.6l6.2-.9z"/>,
  bell: <><path d="M18 8a6 6 0 0 0-12 0c0 7-3 7-3 9h18c0-2-3-2-3-9M10 20a2 2 0 0 0 4 0"/></>,
  user: <><circle cx="12" cy="8" r="4"/><path d="M4 21v-2a8 8 0 0 1 16 0v2"/></>,
  settings: <><circle cx="12" cy="12" r="3"/><path d="m10 3-.7 2.1-2 .9-2-.9L3 9l1.8 1.5v3L3 15l2.3 3.9 2-.9 2 .9L10 21h4l.7-2.1 2-.9 2 .9L21 15l-1.8-1.5v-3L21 9l-2.3-3.9-2 .9-2-.9L14 3z"/></>,
  sun: <><circle cx="12" cy="12" r="4"/><path d="M12 2v2m0 16v2M2 12h2m16 0h2M5 5l2 2m10 10 2 2M19 5l-2 2M7 17l-2 2"/></>,
  moon: <path d="M20 15A9 9 0 0 1 9 4a9 9 0 1 0 11 11z"/>,
  monitor: <><rect x="3" y="4" width="18" height="13" rx="2"/><path d="M8 21h8m-4-4v4"/></>,
  menu: <path d="M3 6h18M3 12h18M3 18h18"/>,
  close: <path d="m6 6 12 12M18 6 6 18"/>,
  chevron: <path d="m9 18 6-6-6-6"/>,
  down: <path d="m6 9 6 6 6-6"/>,
  arrow: <path d="M3 12h17m-6-6 6 6-6 6"/>,
  logout: <><path d="M10 4H5v16h5m4-12 4 4-4 4m-6-4h10"/></>,
  shield: <><path d="M12 22s8-4 8-11V5l-8-3-8 3v6c0 7 8 11 8 11z"/><path d="m9 12 2 2 4-5"/></>,
  clock: <><circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/></>,
  layers: <><path d="m12 3 9 5-9 5-9-5 9-5zm-9 9 9 5 9-5m-18 4 9 5 9-5"/></>,
  target: <><circle cx="12" cy="12" r="9"/><circle cx="12" cy="12" r="5"/><circle cx="12" cy="12" r="1"/></>,
  edit: <><path d="m4 20 4-1 12-12-3-3L5 16l-1 4zM14 7l3 3"/></>,
  plus: <path d="M12 4v16M4 12h16"/>,
  check: <path d="m4 12 5 5L20 6"/>,
  filter: <><path d="M4 6h16M7 12h10m-7 6h4"/></>,
  users: <><circle cx="9" cy="8" r="4"/><path d="M2 21v-2a7 7 0 0 1 14 0v2m0-17a4 4 0 0 1 0 8m2 3a6 6 0 0 1 4 6"/></>,
};
export function Icon({ name, className = 'ui-icon' }) {
  return <svg className={className} viewBox="0 0 24 24" fill="none" stroke="currentColor"
    strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">{paths[name] || paths.layers}</svg>;
}
export function AppLink({ to, children, ...props }) {
  return <a href={to} {...props} onClick={e => {
    props.onClick?.(e);
    if (!e.defaultPrevented && e.button === 0 && !e.ctrlKey && !e.metaKey && !e.shiftKey && !e.altKey) {
      e.preventDefault(); navigate(to);
    }
  }}>{children}</a>;
}
export function Brand({ compact = false, to = '/' }) {
  return <AppLink to={to} className="inline-flex items-center gap-2.5 rounded-lg text-ink" aria-label="SkillSwap home">
    <span className="grid h-10 w-10 shrink-0 place-items-center rounded-xl bg-primary text-white shadow-card"><Icon name="swap" className="h-6 w-6"/></span>
    {!compact && <span className="text-xl font-bold tracking-tight">Skill<span className="text-link">Swap</span></span>}
  </AppLink>;
}
export const Button = ({ variant = 'primary', className = '', ...props }) =>
  <button className={(variant === 'primary' ? 'ui-button' : 'ui-secondary') + ' ' + className} {...props}/>;
export const Card = ({ className = '', ...props }) => <section className={'ui-card ' + className} {...props}/>;
export const Badge = ({ children, className = '' }) => <span className={'inline-flex items-center rounded-full bg-tint px-2.5 py-1 text-xs font-semibold text-link ' + className}>{children}</span>;
export const Avatar = ({ initials, size = 'md' }) => <span aria-hidden="true" className={'inline-grid shrink-0 place-items-center rounded-full bg-tint font-bold text-link ' + (size === 'lg' ? 'h-16 w-16 text-xl' : 'h-10 w-10 text-sm')}>{initials || 'SS'}</span>;
export function PageHeader({ title, description, children }) {
  return <header className="mb-6 flex flex-wrap items-start justify-between gap-3">
    <div><h1 className="ui-title">{title}</h1>{description && <p className="mt-1 text-muted">{description}</p>}</div>{children}
  </header>;
}
export function EmptyState({ title = 'Nothing here yet', children }) {
  return <div className="rounded-card border border-dashed border-line bg-surface p-6 text-center">
    <Icon name="layers" className="mx-auto mb-2 h-6 w-6 text-link"/><p className="font-semibold">{title}</p>
    <div className="mt-1 text-sm text-muted">{children}</div></div>;
}
export function ErrorState({ children, onRetry }) {
  return <div role="alert" className="rounded-lg border border-danger/40 bg-surface p-3 text-danger">
    {children || 'Something went wrong.'}{onRetry && <button className="ui-link ml-3" onClick={onRetry}>Try again</button>}</div>;
}
export function Skeleton() {
  return <div role="status" aria-label="Loading" className="space-y-2 py-2">
    <div className="h-4 w-2/3 animate-pulse rounded bg-raised"/><div className="h-4 w-1/2 animate-pulse rounded bg-raised"/>
  </div>;
}
export function Progress({ value, label }) {
  return <div><div className="mb-1 flex justify-between text-sm"><span>{label}</span><strong>{value}%</strong></div>
    <div role="progressbar" aria-label={label} aria-valuemin={0} aria-valuemax={100} aria-valuenow={value}
      className="h-2 overflow-hidden rounded-full bg-raised"><div className="h-full rounded-full bg-primary" style={{width: value + '%'}}/></div></div>;
}
export function Modal({ title, onClose, children }) {
  const ref = useRef(null), close = useRef(onClose), titleId = useId();
  close.current = onClose;
  useEffect(() => {
    const previous = document.activeElement, overflow = document.body.style.overflow;
    document.body.style.overflow = 'hidden';
    const root = ref.current;
    const focusable = () => [...root.querySelectorAll('a[href],button:not([disabled]),input:not([disabled]),select:not([disabled]),textarea:not([disabled]),[tabindex]:not([tabindex="-1"])')]
      .filter(el => el.getClientRects().length);
    (focusable()[0] || root).focus();
    function key(e) {
      if (e.key === 'Escape') { e.preventDefault(); close.current(); }
      if (e.key === 'Tab') {
        const items = focusable(), first = items[0], last = items.at(-1);
        if (!first) { e.preventDefault(); root.focus(); }
        else if (e.shiftKey && document.activeElement === first) { e.preventDefault(); last.focus(); }
        else if (!e.shiftKey && document.activeElement === last) { e.preventDefault(); first.focus(); }
      }
    }
    document.addEventListener('keydown', key);
    return () => { document.removeEventListener('keydown', key); document.body.style.overflow = overflow; previous?.focus(); };
  }, []);
  const dialog = <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/60 p-3" onMouseDown={e => { if (e.target === e.currentTarget) onClose(); }}>
    <section ref={ref} tabIndex={-1} role="dialog" aria-modal="true" aria-labelledby={titleId}
      className="max-h-[92dvh] w-full max-w-lg overflow-auto rounded-card border border-line bg-surface p-5 text-ink shadow-float">
      <div className="mb-4 flex items-center justify-between gap-3"><h2 id={titleId} className="text-xl font-bold">{title}</h2>
        <button type="button" className="ui-secondary !min-h-10 !px-2" aria-label="Close dialog" onClick={onClose}><Icon name="close"/></button></div>
      {children}
    </section></div>;
  return typeof document === 'undefined' ? dialog : createPortal(dialog, document.body);
}
export function ConfirmDialog({ title, children, onConfirm, onClose, busy }) {
  return <Modal title={title} onClose={onClose}><p className="mb-4 text-muted">{children}</p>
    <div className="flex flex-wrap gap-2"><Button onClick={onConfirm} disabled={busy}>Confirm</Button>
      <Button variant="secondary" onClick={onClose}>Cancel</Button></div></Modal>;
}
export const Input = props => <input {...props} className={'ui-field ' + (props.className || '')}/>;
export const Textarea = props => <textarea {...props} className={'ui-field ' + (props.className || '')}/>;
export const Select = props => <select {...props} className={'ui-field ' + (props.className || '')}/>;
export const Checkbox = props => <input type="checkbox" {...props}/>;
export function RadioGroup({ label, options, value, onChange, name }) {
  return <fieldset><legend>{label}</legend>{options.map(o => <label key={o} className="mr-3 inline-flex items-center gap-2">
    <input type="radio" name={name} value={o} checked={value === o} onChange={() => onChange(o)}/>{o}</label>)}</fieldset>;
}
export function Tabs({ items, value, onChange }) {
  return <div className="flex flex-wrap gap-2">{items.map(i => <button key={i.value} type="button" aria-pressed={value === i.value}
    className={value === i.value ? 'ui-button' : 'ui-secondary'} onClick={() => onChange(i.value)}>{i.label}</button>)}</div>;
}
export function Dropdown({ label, children }) {
  return <details className="relative"><summary className="ui-secondary">{label}</summary>
    <div className="absolute right-0 z-20 mt-2 min-w-48 rounded-lg border border-line bg-surface p-3 shadow-float">{children}</div></details>;
}
export const Tooltip = ({ text, children }) => <span title={text}>{children}</span>;
export const SearchField = props => <Input type="search" {...props}/>;
export const Breadcrumb = ({ items }) => <nav aria-label="Breadcrumb" className="mb-3 flex flex-wrap gap-2 text-sm text-muted">
  {items.map((i, n) => <React.Fragment key={i.label}>{n > 0 && <Icon name="chevron" className="h-4 w-4"/>}
    {i.to ? <AppLink to={i.to} className="ui-link">{i.label}</AppLink> : <span aria-current="page">{i.label}</span>}</React.Fragment>)}</nav>;
export function DataTable({ headers, rows }) {
  return <div className="overflow-x-auto"><table className="w-full text-left text-sm"><thead><tr>{headers.map(h => <th key={h} className="border-b border-line p-3">{h}</th>)}</tr></thead>
    <tbody>{rows.map((r,i) => <tr key={i}>{r.map((v,j) => <td key={j} className="border-b border-line p-3">{v}</td>)}</tr>)}</tbody></table></div>;
}
export function Toast({ text, onDismiss }) {
  useEffect(() => { if (!text) return; const timer = setTimeout(onDismiss, 4500); return () => clearTimeout(timer); }, [text, onDismiss]);
  return text && <div role="status" className="fixed bottom-4 right-4 z-40 max-w-[calc(100vw-2rem)] rounded-lg border border-line bg-surface p-3 shadow-float">{text}
    <button className="ui-link ml-3" aria-label="Dismiss message" onClick={onDismiss}>Dismiss</button></div>;
}
