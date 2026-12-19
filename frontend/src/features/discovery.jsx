import React, { useState } from 'react';
import { field, panel, Badge, Link, Pager, Status, levels, modes, useRemote, useDebounced } from './shared';
import { Avatar, PageHeader, EmptyState } from '../ui';
const initial = { q:'', teachingSkill:'', learningSkill:'', categoryId:'', proficiency:'', language:'', learningMode:'', minRating:'', sort:'username' };
export function Discovery() {
  const [filters, setFilters] = useState(initial);
  const [page, setPage] = useState(0);
  const debounced = useDebounced(filters);
  const params = new URLSearchParams({ ...Object.fromEntries(Object.entries(debounced).filter(([,v]) => v !== '')), page: String(page) });
  const users = useRemote('/users/search?' + params), cats = useRemote('/categories');
  function change(e) { setFilters(f => ({ ...f, [e.target.name]: e.target.value })); setPage(0); }
  const textFields = [['q','Username or display name'],['teachingSkill','Teaching skill'],['learningSkill','Learning skill'],['language','Language tag'],['minRating','Minimum rating']];
  const active = Object.entries(filters).filter(([k,v]) => v && v !== initial[k]);
  return <section><PageHeader title="User Discovery" description="Find peers by their skills and learning preferences."/>
    <div className={panel + ' mb-4'}>
    <div className="mb-3 flex flex-wrap items-center justify-between gap-2"><h2 className="font-bold">Search and filters</h2>
      <button className="ui-link" onClick={() => {setFilters(initial);setPage(0);}}>Clear filters</button></div>
    {active.length > 0 && <p className="mb-3 text-sm text-muted" role="status">{active.length} active filter{active.length === 1 ? '' : 's'}</p>}
    <div className="grid gap-3 md:grid-cols-3">
      {textFields.map(([name,label]) => <label key={name}>{label}<input className={field} name={name} value={filters[name]} onChange={change}
        {...(name === 'minRating' ? { type:'number', min:0, max:5, step:0.1 } : { maxLength:100 })}/></label>)}
      <label>Category<select className={field} name="categoryId" value={filters.categoryId} onChange={change}><option value="">All</option>
        {cats.data?.map(c => <option key={c.id} value={c.id}>{c.name}</option>)}</select></label>
      <label>Proficiency<select className={field} name="proficiency" value={filters.proficiency} onChange={change}><option value="">Any</option>
        {levels.map(x => <option key={x}>{x}</option>)}</select></label>
      <label>Learning mode<select className={field} name="learningMode" value={filters.learningMode} onChange={change}><option value="">Any</option>
        {modes.map(x => <option key={x}>{x}</option>)}</select></label>
      <label>Sort<select className={field} name="sort" value={filters.sort} onChange={change}>
        <option value="username">Username</option><option value="displayName">Display name</option><option value="createdAt">Joined</option></select></label>
    </div></div><Status loading={users.loading} error={users.error || cats.error} onRetry={users.reload}/>
    {users.data && <><div className="my-4 grid gap-3 md:grid-cols-2">{users.data.content.map(u => <article key={u.id} className={panel}>
      <div className="flex items-center gap-3"><Avatar initials={u.avatarInitials}/>
        <div><h2 className="text-lg font-semibold">{u.displayName}</h2><span className="text-sm text-muted">@{u.username}</span></div></div>
      <p className="my-2">{u.bio || 'No biography provided.'}</p>
      <div className="flex flex-wrap gap-2">{u.teachingSkills.map(s => <Badge key={s.id}>{s.skillName} · {s.currentProficiency}</Badge>)}</div>
      <p className="my-2">{u.averageRating == null ? 'No reviews yet' : u.averageRating.toFixed(1) + ' rating'}</p>
      <Link to={'/users/' + u.id}>View public profile</Link>
    </article>)}</div>{!users.data.content.length && <EmptyState title="No matching users">Try clearing or changing your filters.</EmptyState>}<Pager page={users.data} onPage={setPage}/></>}
  </section>;
}
