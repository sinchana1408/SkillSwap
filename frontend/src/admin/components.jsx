import React, { lazy, Suspense, useState } from 'react';
import { adminUrl } from '../api/admin';
import { useDebounced, useRemote, message, Pager } from '../features/shared';
import { Badge, Button, Card, EmptyState, ErrorState, Input, Modal, Select, Skeleton, Textarea, DataTable } from '../ui';
const ChartCanvas = lazy(() => import('./charts').then(module => ({ default: module.ChartCanvas })));

export const label = value => String(value ?? '').replace(/([a-z])([A-Z])/g, '$1 $2').replaceAll('_', ' ').replace(/^./, c => c.toUpperCase());
export function StatusBadge({ value }) {
  return <Badge className={['SUSPENDED','HIDDEN','DISMISSED','CANCELLED','INACTIVE'].includes(value) ? '!bg-danger/10 !text-danger' : ''}>{label(value)}</Badge>;
}
export function StatisticsCard({ title, value }) {
  return <Card className="!p-4"><p className="text-sm font-medium text-muted">{title}</p>
    <p className="mt-2 text-2xl font-bold tabular-nums">{value == null ? '—' : Number(value).toLocaleString()}</p></Card>;
}
export function AnalyticsChart({ title, data = [], trend = false }) {
  return <Card><h2 className="text-lg font-bold">{title}</h2>
    {data.length ? <>
      <Suspense fallback={<div role="img" aria-label={title + ' chart'} className="mt-4 text-sm text-muted">Loading chart…</div>}>
        <ChartCanvas title={title} data={data} trend={trend}/>
      </Suspense>
      <details className="mt-3 text-sm"><summary className="text-link">Data table</summary>
        <DataTable headers={['Label','Count']} rows={data.map(p => [p.label, p.count])}/></details>
    </> : <p className="mt-4 text-sm text-muted">No activity in this date range.</p>}
  </Card>;
}
export function AdminDataTable({ columns, rows = [] }) {
  if (!rows.length) return <EmptyState title="No records found">Try changing the filters.</EmptyState>;
  return <div className="overflow-x-auto rounded-card border border-line bg-surface">
    <table className="w-full text-left text-sm"><thead><tr>{columns.map(c => <th key={c.key} className="whitespace-nowrap border-b border-line bg-raised px-3 py-3 font-semibold">{c.title || label(c.key)}</th>)}</tr></thead>
      <tbody>{rows.map(row => <tr key={row.id}>{columns.map(c => <td key={c.key} className="border-b border-line px-3 py-3 align-top">
        {c.render ? c.render(row) : row[c.key] == null ? '—' : typeof row[c.key] === 'boolean' ? (row[c.key] ? 'Yes' : 'No') : String(row[c.key])}
      </td>)}</tr>)}</tbody></table></div>;
}
export function FilterToolbar({ filters, update, options = [], search = false, dates = false, sorts = [] }) {
  return <div className="mb-4 flex flex-wrap items-end gap-3 rounded-card border border-line bg-surface p-4">
    {search && <label className="min-w-40 flex-1 text-sm font-medium">Search<Input type="search" value={filters.q || ''} onChange={e => update('q', e.target.value)}/></label>}
    {options.map(o => <label key={o.key} className="min-w-32 text-sm font-medium">{o.title || label(o.key)}
      <Select value={filters[o.key] || ''} onChange={e => update(o.key, e.target.value)}>
        <option value="">All</option>{o.values.map(v => <option key={v.value ?? v} value={v.value ?? v}>{v.label ?? label(v)}</option>)}
      </Select></label>)}
    {dates && <><label className="text-sm font-medium">From (UTC)<Input type="date" value={filters.from || ''} onChange={e => update('from', e.target.value)}/></label>
      <label className="text-sm font-medium">Until (exclusive)<Input type="date" value={filters.until || ''} onChange={e => update('until', e.target.value)}/></label></>}
    {!!sorts.length && <><label className="text-sm font-medium">Sort<Select value={filters.sort || 'createdAt'} onChange={e => update('sort', e.target.value)}>
      {sorts.map(s => <option key={s} value={s}>{label(s)}</option>)}</Select></label>
      <label className="text-sm font-medium">Order<Select value={filters.direction || 'DESC'} onChange={e => update('direction', e.target.value)}>
        <option value="DESC">Descending</option><option value="ASC">Ascending</option></Select></label></>}
  </div>;
}
export function useAdminList(resource, initial = {}) {
  const [filters, setFilters] = useState(initial), [page, setPage] = useState(0);
  const q = useDebounced(filters.q || '');
  const url = adminUrl(resource, {...filters, q, page, size: 20});
  const remote = useRemote(url);
  function update(key, value) { setFilters(f => ({...f, [key]: value})); setPage(0); }
  return {...remote, filters, update, setPage, page: remote.data};
}
export function ListContent({ list, columns }) {
  return <>{list.loading && <Skeleton/>}{list.error && <ErrorState onRetry={list.reload}>{list.error}</ErrorState>}
    {list.data && <><AdminDataTable columns={columns} rows={list.data.content}/><Pager page={list.data} onPage={list.setPage}/></>}</>;
}
export function useAction() {
  const [busy, setBusy] = useState(false), [error, setError] = useState(''), [success, setSuccess] = useState('');
  async function run(action, done) {
    if (busy) return;
    setBusy(true); setError(''); setSuccess('');
    try { await action(); setSuccess('Changes saved.'); done?.(); }
    catch (e) { setError(message(e)); } finally { setBusy(false); }
  }
  return { busy, error, success, run, clear: () => {setError(''); setSuccess('');} };
}
export function ActionFeedback({ action }) {
  return <>{action.error && <ErrorState>{action.error}</ErrorState>}{action.success && <p role="status" className="mb-3 text-success">{action.success}</p>}</>;
}
export function ModerationDialog({ title, onClose, action, onSubmit, actionOptions, initialAction = 'NO_ACTION' }) {
  const [reason, setReason] = useState(''), [choice, setChoice] = useState(initialAction);
  return <Modal title={title} onClose={onClose}><form onSubmit={e => {e.preventDefault(); onSubmit(reason.trim(), choice);}}>
    {actionOptions && <label className="mb-3 block text-sm font-medium">Decision<Select value={choice} onChange={e => setChoice(e.target.value)}>
      {actionOptions.map(v => <option key={v} value={v}>{label(v)}</option>)}</Select></label>}
    <label className="block text-sm font-medium">Reason<Textarea required maxLength={500} value={reason} onChange={e => setReason(e.target.value)}/></label>
    {action.error && <ErrorState>{action.error}</ErrorState>}
    <div className="mt-4 flex gap-2"><Button disabled={action.busy || !reason.trim()} type="submit">Confirm</Button>
      <Button type="button" variant="secondary" onClick={onClose}>Cancel</Button></div>
  </form></Modal>;
}
export function ConfirmationDialog({ title, onClose, action, onConfirm, children }) {
  return <Modal title={title} onClose={onClose}><p className="mb-4 text-muted">{children}</p>
    {action.error && <ErrorState>{action.error}</ErrorState>}
    <div className="flex gap-2"><Button disabled={action.busy} onClick={onConfirm}>Confirm</Button>
      <Button variant="secondary" onClick={onClose}>Cancel</Button></div></Modal>;
}

