import React, { useCallback, useEffect, useState } from 'react';
import { api } from '../api/client';
import { navigate } from '../navigation';
import { Modal, ErrorState, Skeleton } from '../ui';
export { Modal };

export const field = 'ui-field';
export const action = 'ui-button';
export const secondary = 'ui-secondary';
export const panel = 'ui-card';
export const levels = ['BEGINNER', 'INTERMEDIATE', 'ADVANCED', 'EXPERT'];
export const modes = ['ONLINE', 'IN_PERSON', 'BOTH'];
export function message(error) {
  const data = error.response?.data;
  if (!error.response) return 'Unable to reach the server. Check your connection and try again.';
  if (error.response.status === 401) return 'Your session has expired. Please sign in again.';
  if (error.response.status === 403) return 'You do not have permission to do that.';
  return (data?.errors && Object.values(data.errors).join(' · ')) || data?.detail || 'The request could not be completed.';
}
export function Link({ to, children }) {
  return <a href={to} className="ui-link" onClick={e => {
    if (e.button === 0 && !e.ctrlKey && !e.metaKey && !e.shiftKey) { e.preventDefault(); navigate(to); }
  }}>{children}</a>;
}
export function useRemote(url) {
  const [data, setData] = useState(null), [error, setError] = useState(''), [loading, setLoading] = useState(true);
  const [version, setVersion] = useState(0);
  useEffect(() => {
    if (!url) { setLoading(false); return; }
    const controller = new AbortController();
    setLoading(true); setError(''); setData(null);
    api.get(url, { signal: controller.signal }).then(r => { if (!controller.signal.aborted) setData(r.data); }).catch(e => {
      if (!controller.signal.aborted) setError(message(e));
    }).finally(() => { if (!controller.signal.aborted) setLoading(false); });
    return () => controller.abort();
  }, [url, version]);
  const reload = useCallback(() => setVersion(v => v + 1), []);
  return { data, error, loading, reload };
}
export function useDebounced(value, delay = 300) {
  const [result, setResult] = useState(value);
  useEffect(() => { const timer = setTimeout(() => setResult(value), delay); return () => clearTimeout(timer); }, [value, delay]);
  return result;
}
export function Status({ loading, error, onRetry }) {
  return <>{loading && <Skeleton/>}{error && <ErrorState onRetry={onRetry}>{error}</ErrorState>}</>;
}
export function Badge({ children }) {
  return <span className="inline-flex rounded-full bg-tint px-2.5 py-1 text-xs font-semibold text-link">{children}</span>;
}
export function Pager({ page, onPage }) {
  if (!page) return null;
  return <div className="flex items-center gap-3 py-3">
    <button className={secondary} disabled={page.page <= 0} onClick={() => onPage(page.page - 1)}>Previous</button>
    <span>Page {page.totalPages ? page.page + 1 : 0} of {page.totalPages}</span>
    <button className={secondary} disabled={page.page + 1 >= page.totalPages} onClick={() => onPage(page.page + 1)}>Next</button>
  </div>;
}
export function SkillList({ skills = [] }) {
  return skills.length ? <ul className="space-y-2">{skills.map(s => <li key={s.id} className="flex items-center gap-2">
    <span>{s.skillName}</span><Badge>{s.currentProficiency}</Badge>{!s.active && <Badge>Inactive</Badge>}
  </li>)}</ul> : <p className="text-slate-400">No skills added yet.</p>;
}
