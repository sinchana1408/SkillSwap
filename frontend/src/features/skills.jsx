import React, { useState } from 'react';
import { api, announce } from '../api/client';
import { field, action, secondary, panel, levels, Link, Status, Badge, Pager, Modal, useRemote, useDebounced, message } from './shared';
import { ConfirmDialog, EmptyState, PageHeader } from '../ui';

function SkillPicker({ selected, setSelected }) {
  const [q, setQ] = useState(''), [category, setCategory] = useState('');
  const search = useDebounced(q);
  const cats = useRemote('/categories');
  const list = useRemote('/skills?' + new URLSearchParams({ q: search, ...(category ? { categoryId: category } : {}), size: '100' }));
  return <div className="space-y-2">
    <label>Search skills<input className={field} value={q} onChange={e => setQ(e.target.value)}/></label>
    <label>Category<select className={field} value={category} onChange={e => setCategory(e.target.value)}>
      <option value="">All categories</option>{cats.data?.map(c => <option key={c.id} value={c.id}>{c.name}</option>)}</select></label>
    <Status loading={list.loading} error={list.error || cats.error}/>
    <label>Skill<select name="skillId" className={field} required value={selected} onChange={e => setSelected(e.target.value)}>
      <option value="">Select a skill</option>{list.data?.content.map(s => <option key={s.id} value={s.id}>{s.name}</option>)}</select></label>
    {list.data?.totalElements > 100 && <p className="text-sm">Narrow the search to find more skills.</p>}
  </div>;
}
function SkillDialog({ type, item, onClose, onSaved }) {
  const [selected, setSelected] = useState(item?.skillId?.toString() || '');
  const [error, setError] = useState(''), [busy, setBusy] = useState(false);
  async function save(e) {
    e.preventDefault(); setBusy(true); setError('');
    const f = Object.fromEntries(new FormData(e.currentTarget));
    const payload = { skillId: Number(selected), type, currentProficiency: f.currentProficiency,
      ...(type === 'TEACH' ? { experienceDescription: f.experienceDescription, yearsExperience: f.yearsExperience === '' ? null : Number(f.yearsExperience) }
        : { desiredProficiency: f.desiredProficiency, learningObjective: f.learningObjective }) };
    try {
      if (item) await api.put('/users/me/skills/' + item.id, payload); else await api.post('/users/me/skills', payload);
      announce(item ? 'Skill updated.' : 'Skill added.'); onSaved();
    } catch (err) { setError(message(err)); } finally { setBusy(false); }
  }
  return <Modal title={item ? 'Edit skill' : 'Add skill'} onClose={onClose}>
    <form className="space-y-3" onSubmit={save}>
      {item ? <p>Skill · {item.skillName}</p> : <SkillPicker selected={selected} setSelected={setSelected}/>}
      <label>Current proficiency<select name="currentProficiency" className={field} defaultValue={item?.currentProficiency || 'BEGINNER'}>
        {levels.map(l => <option key={l}>{l}</option>)}</select></label>
      {type === 'TEACH' ? <>
        <label>Experience description<textarea name="experienceDescription" className={field} required maxLength={1000} defaultValue={item?.experienceDescription || ''}/></label>
        <label>Years of experience (optional)<input type="number" name="yearsExperience" className={field} min="0" max="80" defaultValue={item?.yearsExperience ?? ''}/></label>
      </> : <>
        <label>Desired proficiency<select name="desiredProficiency" className={field} defaultValue={item?.desiredProficiency || 'INTERMEDIATE'}>
          {levels.map(l => <option key={l}>{l}</option>)}</select></label>
        <label>Learning objective<textarea name="learningObjective" className={field} required maxLength={1000} defaultValue={item?.learningObjective || ''}/></label>
      </>}
      {error && <p role="alert" className="text-red-300">{error}</p>}
      <button className={action} disabled={busy}>Save skill</button>
    </form></Modal>;
}
export function MySkills({ type }) {
  const { data, loading, error, reload } = useRemote('/users/me/skills?type=' + type);
  const [dialog, setDialog] = useState(null), [failure, setFailure] = useState(''), [removing, setRemoving] = useState(null), [busy,setBusy] = useState(false);
  async function remove(item) {
    setBusy(true); setFailure('');
    try { await api.delete('/users/me/skills/' + item.id); announce('Skill removed.'); setRemoving(null); reload(); }
    catch (err) { setFailure(message(err)); } finally { setBusy(false); }
  }
  return <section><PageHeader title={'My ' + (type === 'TEACH' ? 'Teaching' : 'Learning') + ' Skills'}>
    <button className={action} onClick={() => setDialog({})}>Add skill</button></PageHeader>
    <nav aria-label="Skill type" className="mb-4 flex flex-wrap gap-2">
      <Link to="/skills/teach">Teaching skills</Link><span aria-hidden="true">·</span><Link to="/skills/learn">Learning skills</Link>
      <span aria-hidden="true">·</span><Link to="/skills">Explore catalog</Link></nav>
    <Status loading={loading} error={error || failure} onRetry={reload}/>
    {data && (data.length ? <ul className="grid gap-3 md:grid-cols-2">{data.map(s => <li key={s.id} className={panel}>
      <div className="flex flex-wrap items-center gap-2"><strong>{s.skillName}</strong><Badge>{s.currentProficiency}</Badge>{!s.active && <Badge>Inactive</Badge>}</div>
      <p className="my-2">{s.experienceDescription || s.learningObjective}</p>
      <button className={secondary} onClick={() => setDialog(s)}>Edit</button> <button className={secondary} onClick={() => setRemoving(s)}>Delete</button>
    </li>)}</ul> : <EmptyState title="No skills added yet">Add a skill from the catalog to get started.</EmptyState>)}
    {removing && <ConfirmDialog title="Remove skill?" busy={busy} onClose={() => !busy && setRemoving(null)} onConfirm={() => remove(removing)}>
      Remove {removing.skillName} from your skills? {failure && <span role="alert" className="block text-danger">{failure}</span>}</ConfirmDialog>}
    {dialog && <SkillDialog type={type} item={dialog.id ? dialog : null} onClose={() => setDialog(null)} onSaved={() => { setDialog(null); reload(); }}/>}
  </section>;
}
export function ExploreSkills() {
  const [q, setQ] = useState(''), [category, setCategory] = useState(''), [page, setPage] = useState(0), [sort, setSort] = useState('name');
  const search = useDebounced(q), cats = useRemote('/categories');
  const list = useRemote('/skills?' + new URLSearchParams({ q: search, page: String(page), sort, ...(category ? { categoryId: category } : {}) }));
  return <section><PageHeader title="Discover Skills" description="Browse the skill catalog and explore categories."/>
    <div className={panel}>
    <div className="grid gap-3 md:grid-cols-3">
      <label>Search skills<input name="skillSearch" className={field} value={q} onChange={e => { setQ(e.target.value); setPage(0); }}/></label>
      <label>Category<select className={field} value={category} onChange={e => { setCategory(e.target.value); setPage(0); }}>
        <option value="">All categories</option>{cats.data?.map(c => <option key={c.id} value={c.id}>{c.name}</option>)}</select></label>
      <label>Sort<select className={field} value={sort} onChange={e => { setSort(e.target.value); setPage(0); }}>
        <option value="name">Name</option><option value="createdAt">Newest added</option><option value="id">ID</option></select></label>
    </div>
    {(q || category || sort !== 'name') && <div className="my-3 flex flex-wrap items-center gap-2">
      {q && <Badge>Search: {q}</Badge>}{category && <Badge>{cats.data?.find(c => String(c.id) === category)?.name || 'Category selected'}</Badge>}
      <button className="ui-link" onClick={() => {setQ('');setCategory('');setSort('name');setPage(0);}}>Clear filters</button></div>}
    <Status loading={list.loading} error={list.error || cats.error} onRetry={list.reload}/>
    {list.data && <><ul className="my-4 grid gap-3 md:grid-cols-2">{list.data.content.map(s => <li key={s.id} className={panel}>
      <strong>{s.name}</strong> <Badge>{s.category.name}</Badge><p>{s.description || 'No description yet.'}</p></li>)}</ul>
      {!list.data.content.length && <p>No matching skills.</p>}<Pager page={list.data} onPage={setPage}/></>}
    <div className="flex flex-wrap gap-3"><Link to="/skills/teach">Manage teaching skills</Link><Link to="/discover">Discover people</Link></div>
    </div>
  </section>;
}
