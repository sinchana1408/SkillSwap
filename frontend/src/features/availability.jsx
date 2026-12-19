import React, { useState } from 'react';
import { api, announce } from '../api/client';
import { field, action, secondary, panel, Status, Modal, useRemote, message } from './shared';
import { ConfirmDialog, PageHeader } from '../ui';
const days = ['MONDAY','TUESDAY','WEDNESDAY','THURSDAY','FRIDAY','SATURDAY','SUNDAY'];
function IntervalDialog({ item, onClose, onSaved }) {
  const [error, setError] = useState(''), [busy, setBusy] = useState(false);
  async function save(e) {
    e.preventDefault(); const f = Object.fromEntries(new FormData(e.currentTarget)); setError(''); setBusy(true);
    try {
      if (f.startTime >= f.endTime) { setError('Start time must precede end time.'); return; }
      if (item) await api.put('/users/me/availability/' + item.id, f); else await api.post('/users/me/availability', f);
      announce('Availability saved.'); onSaved();
    } catch (err) { setError(message(err)); } finally { setBusy(false); }
  }
  return <Modal title={item ? 'Edit availability' : 'Add availability'} onClose={onClose}>
    <form className="space-y-3" onSubmit={save}>
      <label>Day of week<select className={field} name="dayOfWeek" defaultValue={item?.dayOfWeek || 'MONDAY'}>
        {days.map(d => <option key={d}>{d}</option>)}</select></label>
      <label>Start time<input className={field} name="startTime" type="time" required defaultValue={item?.startTime?.slice(0,5) || '09:00'}/></label>
      <label>End time<input className={field} name="endTime" type="time" required defaultValue={item?.endTime?.slice(0,5) || '10:00'}/></label>
      {error && <p role="alert" className="text-red-300">{error}</p>}
      <button className={action} disabled={busy}>Save availability</button>
    </form></Modal>;
}
export function Availability() {
  const { data, loading, error, reload } = useRemote('/users/me/availability');
  const profile = useRemote('/users/me');
  const [dialog, setDialog] = useState(null), [failure, setFailure] = useState(''), [removing,setRemoving] = useState(null), [busy,setBusy] = useState(false);
  async function remove(item) {
    setBusy(true); setFailure('');
    try { await api.delete('/users/me/availability/' + item.id); announce('Availability removed.'); setRemoving(null); reload(); }
    catch (err) { setFailure(message(err)); } finally { setBusy(false); }
  }
  return <section><PageHeader title="Availability Settings" description="Private weekly intervals for session planning.">
    <button className={action} onClick={() => setDialog({})}>Add availability</button></PageHeader>
    <p className="mb-3 text-slate-400">Timezone · {profile.data?.timezone || 'Loading…'}</p>
    <Status loading={loading} error={error || failure}/>
    {data && <div className="grid gap-3 md:grid-cols-2 xl:grid-cols-3">{days.map(day =>
      <section key={day} className={panel}><h2 className="mb-2 font-bold">{day[0] + day.slice(1).toLowerCase()}</h2>
        {data.filter(a => a.dayOfWeek === day).sort((a,b) => a.startTime.localeCompare(b.startTime)).map(a =>
          <div key={a.id} className="mb-2 rounded-lg border border-line p-2"><p>{a.startTime.slice(0,5)}–{a.endTime.slice(0,5)}</p>
            <div className="mt-2 flex flex-wrap gap-2"><button className={secondary} onClick={() => setDialog(a)}>Edit</button>
              <button className={secondary} onClick={() => setRemoving(a)}>Delete</button></div></div>)}
        {!data.some(a => a.dayOfWeek === day) && <p className="text-sm text-muted">No intervals</p>}
      </section>)}</div>}
    {removing && <ConfirmDialog title="Remove availability?" busy={busy} onClose={() => !busy && setRemoving(null)}
      onConfirm={() => remove(removing)}>Remove this weekly interval? {failure && <span role="alert" className="block text-danger">{failure}</span>}</ConfirmDialog>}
    {dialog && <IntervalDialog item={dialog.id ? dialog : null} onClose={() => setDialog(null)} onSaved={() => { setDialog(null); reload(); }}/>}
  </section>;
}

