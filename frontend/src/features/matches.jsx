import React, { useState } from 'react';
import { field, panel, Badge, Link, Pager, Status, modes, useRemote, useDebounced } from './shared';
import { MatchExchangeAction } from './exchanges';
import { Avatar, PageHeader } from '../ui';

const percent = value => (value * 100).toFixed(1) + '%';
const typeLabel = type => type === 'MUTUAL_MATCH' ? 'Mutual match' : 'One-way match';
const components = [
  ['forward','Forward skills'], ['reverse','Reverse skills'], ['availability','Availability'],
  ['proficiency','Proficiency'], ['quality','Rating and reliability']
];
function SkillBadges({ skills }) {
  return skills.length ? <div className="flex flex-wrap gap-2">{skills.map(s =>
    <Badge key={s.skillId}>{s.name} · {s.currentProficiency}{s.desiredProficiency ? ' → ' + s.desiredProficiency : ''}</Badge>)}</div>
    : <p className="text-sm text-slate-400">No matching skills in this direction.</p>;
}
function time(value) {
  return new Intl.DateTimeFormat(undefined, { timeZone:'UTC', weekday:'short', month:'short', day:'numeric',
    hour:'2-digit', minute:'2-digit', hourCycle:'h23' }).format(new Date(value));
}
function MatchCard({ match, compact = false, relationships = [], relationshipLoading, relationshipError, onCreated }) {
  const a = match.commonAvailability;
  return <article className={panel}>
    <div className="flex flex-wrap items-center gap-3">
      <Avatar initials={match.avatarInitials}/>
      <div className="grow"><h3 className="text-xl font-semibold">{match.displayName}</h3>
        <p className="text-sm text-slate-400">@{match.username}</p></div>
      <div className="text-right"><strong className="text-2xl text-link">{Number(match.score).toFixed(1)}%</strong>
        <p><Badge>{typeLabel(match.matchType)}</Badge></p></div>
    </div>
    <p className="mt-3 text-sm text-teal-200">{match.label}</p>
    {!compact && <>
      <p className="my-3">{match.bio || 'No biography provided.'}</p>
      <h4 className="mt-3 font-semibold">You can learn</h4><SkillBadges skills={match.matchedTeachingSkills}/>
      <h4 className="mt-3 font-semibold">You can teach</h4><SkillBadges skills={match.matchedLearningSkills}/>
      <p className="my-3 text-sm">{a.known ? a.overlapMinutes + ' shared minutes in the evaluation window' : 'Availability unknown'}</p>
      {a.intervals.length > 0 && <ul className="text-sm text-slate-300">{a.intervals.map(i =>
        <li key={i.start}>{time(i.start)} – {time(i.end)} UTC</li>)}</ul>}
      <p className="my-2 text-sm">Rating · {match.averageRating == null ? 'No reviews yet' : match.averageRating.toFixed(1) + '/5'}
        {' · '}{match.completedSessionCount} completed sessions</p>
      <p className="my-3">{match.explanation}</p>
      <details className="my-3 rounded border border-slate-700 p-3">
        <summary className="cursor-pointer font-semibold">Score breakdown</summary>
        <dl className="mt-3 space-y-3">{components.map(([key,label]) => <div key={key}>
          <div className="flex flex-wrap justify-between gap-2 text-sm"><dt>{label}</dt>
            <dd>{percent(match.breakdown[key])} × {percent(match.breakdown.weights[key])}</dd></div>
          <div className="mt-1 h-2 overflow-hidden rounded-full bg-raised" aria-hidden="true">
            <div className="h-full rounded-full bg-primary" style={{width:percent(match.breakdown[key])}}/></div>
        </div>)}</dl>
        <p className="mt-2 text-xs text-slate-400">Weighted components sum to the compatibility score.</p>
      </details>
    </>}
    <p className="my-2 text-xs text-muted">Compatibility reflects skill and availability signals. It does not establish safety or trustworthiness.</p>
    <Link to={'/users/' + match.userId}>View profile</Link>
    {!compact && <MatchExchangeAction match={match} relationships={relationships} loading={relationshipLoading}
      error={relationshipError} onCreated={onCreated}/>}
  </article>;
}
export function MatchPreview() {
  const { data, loading, error } = useRemote('/matches?size=3');
  return <section className="my-5"><div className="mb-3 flex flex-wrap justify-between gap-2">
    <h2 className="text-xl font-semibold">Recommended Matches</h2><Link to="/matches">View all matches</Link></div>
    <Status loading={loading} error={error}/>
    {!loading && !error && data && (data.content.length ? <div className="space-y-3">
      {data.content.map(m => <MatchCard key={m.userId} match={m} compact/>)}</div> :
      <p className="text-slate-400">Add teaching and learning skills to discover compatible peers.</p>)}
  </section>;
}
export function RecommendedMatches() {
  const [filters,setFilters] = useState({ minScore:'', matchType:'', categoryId:'', skillId:'', learningMode:'' });
  const [skillQuery,setSkillQuery] = useState(''), [page,setPage] = useState(0);
  const query=useDebounced(skillQuery), categories=useRemote('/categories');
  const skills=useRemote('/skills?' + new URLSearchParams({ q:query, size:'100', ...(filters.categoryId ? { categoryId:filters.categoryId } : {}) }));
  const params=new URLSearchParams({ ...Object.fromEntries(Object.entries(filters).filter(([,v]) => v !== '')), page:String(page), size:'12' });
  const matches=useRemote('/matches?' + params);
  const ids=matches.data?.content.map(m => m.userId).join(',');
  const relationships=useRemote(ids ? '/exchanges/relationships?' + new URLSearchParams({ userIds:ids }) : null);
  function change(e) {
    const { name,value }=e.target;
    setFilters(f => ({ ...f, [name]:value, ...(name === 'categoryId' ? { skillId:'' } : {}) })); setPage(0);
  }
  return <section><PageHeader title="Recommended Matches" description="Explore complementary skills and the reasons behind each recommendation."/>
    <div className={panel + ' mb-4 grid gap-3 md:grid-cols-3'}>
      <label>Minimum score<input className={field} name="minScore" type="number" min="0" max="100" step="0.01"
        value={filters.minScore} onChange={change}/></label>
      <label>Match type<select className={field} name="matchType" value={filters.matchType} onChange={change}>
        <option value="">All matches</option><option value="MUTUAL_MATCH">Mutual</option><option value="ONE_WAY_MATCH">One-way</option></select></label>
      <label>Category<select className={field} name="categoryId" value={filters.categoryId} onChange={change}>
        <option value="">All categories</option>{categories.data?.map(c => <option key={c.id} value={c.id}>{c.name}</option>)}</select></label>
      <label>Find a skill<input className={field} value={skillQuery} onChange={e => setSkillQuery(e.target.value)}/></label>
      <label>Skill<select className={field} name="skillId" value={filters.skillId} onChange={change}>
        <option value="">All skills</option>{skills.data?.content.map(s => <option key={s.id} value={s.id}>{s.name}</option>)}</select></label>
      <label>Learning mode<select className={field} name="learningMode" value={filters.learningMode} onChange={change}>
        <option value="">Any mode</option>{modes.map(m => <option key={m}>{m}</option>)}</select></label>
      <Status loading={skills.loading} error={skills.error || categories.error}/>
    </div>
    <Status loading={matches.loading} error={matches.error}/>
    {!matches.loading && !matches.error && matches.data && <>
      {matches.data.content.length ? <div className="grid gap-4 md:grid-cols-2">{matches.data.content.map(m =>
        <MatchCard key={m.userId} match={m} relationships={(relationships.data || []).filter(r => r.otherUserId === m.userId)}
          relationshipLoading={relationships.loading} relationshipError={relationships.error} onCreated={relationships.reload}/>)}</div>
        : <p className="text-slate-400">No recommendations match these filters.</p>}
      <Pager page={matches.data} onPage={setPage}/>
    </>}
  </section>;
}
