import React, { useEffect, useState } from 'react';
import { api } from '../api/client';
import { reputationApi } from '../api/reputation';
import { navigate } from '../navigation';
import { action, secondary, field, panel, Link, Modal, Pager, Status, useRemote, useDebounced, message, Badge } from './shared';

const learnerFeedback = ['CLEAR_EXPLANATIONS','HELPFUL_EXAMPLES','ENCOURAGING','WELL_PREPARED','CLEAR_COMMUNICATION','ON_TIME','NEEDS_MORE_CLARITY','NEEDS_MORE_PRACTICE','PACING','SCHEDULING'];
const teacherFeedback = ['ACTIVE_PARTICIPATION','PREPARED_LEARNER','CLEAR_COMMUNICATION','ON_TIME','NEEDS_MORE_PRACTICE','PACING','SCHEDULING'];
const label = text => text.toLowerCase().replaceAll('_', ' ').replace(/^./, c => c.toUpperCase());
const date = value => value ? new Date(value).toLocaleString() : '';
const reportReasons = target => [
  ...(target === 'USER' ? ['USER_CONDUCT'] : target === 'REVIEW' ? ['INAPPROPRIATE_REVIEW'] : ['INAPPROPRIATE_EXCHANGE']),
  'HARASSMENT','SPAM','PRIVACY_CONCERN','OTHER_POLICY',
];

export function StarRating({ value, onChange, label: name = 'Rating' }) {
  if (!onChange) return <span aria-label={value + ' out of 5 stars'} className="text-amber-300">
    {'★'.repeat(value || 0)}{'☆'.repeat(5 - (value || 0))}</span>;
  return <fieldset className="my-2"><legend className="text-sm">{name}</legend>
    <div className="flex gap-1">{[1,2,3,4,5].map(n => <label key={n} className="cursor-pointer">
      <input className="sr-only peer" type="radio" name={name} value={n} checked={value === n} onChange={() => onChange(n)}/>
      <span className="sr-only">{n} {n === 1 ? 'star' : 'stars'}</span>
      <span aria-hidden="true" className={'rounded px-1 text-2xl peer-focus-visible:outline peer-focus-visible:outline-teal-400 ' + (n <= value ? 'text-amber-300' : 'text-slate-500')}>★</span>
    </label>)}</div>
  </fieldset>;
}
export function RatingDistribution({ summary }) {
  return <div className="space-y-1">{[5,4,3,2,1].map(n => {
    const count = summary[['','one','two','three','four','five'][n]] || 0;
    return <div key={n} className="flex items-center gap-2 text-sm"><span>{n} ★</span>
      <div className="h-2 flex-1 rounded bg-slate-700"><div className="h-2 rounded bg-amber-300"
        style={{width: (summary.total ? 100 * count / summary.total : 0) + '%'}}/></div><span>{count}</span></div>;
  })}</div>;
}
export function RatingSummaryPanel({ userId }) {
  const { data, loading, error } = useRemote('/users/' + userId + '/rating-summary');
  return <section className="my-4"><h2 className="text-xl font-semibold">Rating summary</h2>
    <Status loading={loading} error={error}/>{!loading && !error && data && <div className="mt-2 grid gap-4 md:grid-cols-2">
      <div><p className="text-lg">{data.averageOverall == null ? 'Not yet rated' : data.averageOverall.toFixed(1) + ' / 5'}</p>
        <p>{data.total} published reviews · {data.completedSessions} completed sessions</p>
        {data.total > 0 && <dl className="mt-2 text-sm">{[['Knowledge',data.averageKnowledge],['Communication',data.averageCommunication],
          ['Punctuality',data.averagePunctuality],['Teaching quality',data.averageTeaching]].map(([k,v]) =>
          <div key={k} className="flex gap-1"><dt>{k}</dt><dd>{v == null ? 'No ratings' : v.toFixed(1)}</dd></div>)}</dl>}</div>
      <RatingDistribution summary={data}/></div>}</section>;
}
export function ReportDialog({ target, id, onClose }) {
  const [reason,setReason] = useState(''), [busy,setBusy] = useState(false), [error,setError] = useState(''), [done,setDone] = useState(false);
  async function submit(e) {
    e.preventDefault(); if (!reason) { setError('Choose a reason.'); return; }
    setBusy(true); setError('');
    try { await reputationApi.report({ target, targetId: Number(id), reason }); setDone(true); }
    catch (err) { setError(message(err)); } finally { setBusy(false); }
  }
  return <Modal title={'Report ' + target.toLowerCase()} onClose={onClose}>{done ?
    <><p role="status">Your confidential report has been recorded.</p><button className={action + ' mt-3'} onClick={onClose}>Done</button></> :
    <form onSubmit={submit} className="space-y-3"><p className="text-sm text-slate-300">Your identity is kept confidential from the reported account.</p>
      <label>Reason<select name="reportReason" className={field} required value={reason} onChange={e => setReason(e.target.value)}>
        <option value="">Choose a reason</option>{reportReasons(target).map(r => <option key={r} value={r}>{label(r)}</option>)}</select></label>
      {error && <p role="alert" className="text-red-300">{error}</p>}
      <button className={action} disabled={busy}>Submit report</button></form>}</Modal>;
}
export function ReportButton({ target, id }) {
  const [open,setOpen] = useState(false);
  return <><button className={secondary} onClick={() => setOpen(true)}>Report {target.toLowerCase()}</button>
    {open && <ReportDialog target={target} id={id} onClose={() => setOpen(false)}/>}</>;
}
export function SafetyActions({ userId }) {
  const [open,setOpen] = useState(false), [busy,setBusy] = useState(false), [error,setError] = useState('');
  async function block() {
    setBusy(true); setError('');
    try { await reputationApi.block(userId); navigate('/discover'); }
    catch (e) { setError(message(e)); } finally { setBusy(false); }
  }
  return <div className="my-3 flex flex-wrap gap-2"><button className={secondary} onClick={() => setOpen(true)}>Block user</button>
    <ReportButton target="USER" id={userId}/>
    {open && <Modal title="Block this user?" onClose={() => setOpen(false)}>
      <p>Blocking prevents discovery and new interactions in both directions. Existing records remain available to participants.</p>
      {error && <p role="alert">{error}</p>}<button className={action + ' mt-3'} disabled={busy} onClick={block}>Confirm block</button>
    </Modal>}</div>;
}
export function BlockedUsers() {
  const { data,loading,error,reload } = useRemote('/users/me/blocked-users');
  const [failure,setFailure] = useState(''), [busy,setBusy] = useState(null);
  async function unblock(id) {
    setBusy(id); setFailure('');
    try { await reputationApi.unblock(id); reload(); } catch (e) { setFailure(message(e)); } finally { setBusy(null); }
  }
  return <section className={panel}><h1 className="text-2xl font-bold">Blocked users</h1>
    <p className="my-2 text-slate-300">Blocked relationships are excluded from discovery and new interactions.</p>
    <Status loading={loading} error={error}/>{failure && <p role="alert">{failure}</p>}
    {!loading && data && (data.length ? data.map(u => <div key={u.id} className="my-2 flex items-center justify-between">
      <span>{u.displayName}</span><button className={secondary} disabled={busy === u.id} onClick={() => unblock(u.id)}>Unblock</button></div>) :
      <p>No blocked users.</p>)}</section>;
}
export function RateSessionDialog({ session, review, onClose, onSaved }) {
  const role = review?.reviewerRole || session?.role;
  const [values,setValues] = useState(() => ({ overall: review?.overall || 0, knowledge: review?.knowledge || 0,
    communication: review?.communication || 0, punctuality: review?.punctuality || 0, teaching: review?.teaching || 0 }));
  const [feedback,setFeedback] = useState(review?.feedback || []), [error,setError] = useState(''), [busy,setBusy] = useState(false);
  const fields = [['overall','Overall'],['knowledge','Knowledge'],['communication','Communication'],['punctuality','Punctuality'],
    ...(role === 'LEARNER' ? [['teaching','Teaching quality']] : [])];
  async function submit(e) {
    e.preventDefault(); if (fields.some(([key]) => !values[key])) { setError('Choose a rating for each field.'); return; }
    setBusy(true); setError('');
    const body = { ...values, teaching: role === 'LEARNER' ? values.teaching : null,
      sessionId: review?.sessionId || session.sessionId, feedback };
    try { if (review) await reputationApi.edit(review.id,body); else await reputationApi.submit(body); onSaved?.(); onClose(); }
    catch (err) { setError(message(err)); } finally { setBusy(false); }
  }
  return <Modal title={review ? 'Edit review' : 'Rate session'} onClose={onClose}>
    <form onSubmit={submit}><p className="text-slate-300">{role === 'LEARNER' ? 'Review the teaching experience.' : 'Review the learner’s participation.'}</p>
      {fields.map(([key,title]) => <StarRating key={key} label={title} value={values[key]} onChange={n => setValues(v => ({...v,[key]:n}))}/>)}
      <fieldset className="my-3"><legend>Structured feedback</legend>
        {(role === 'LEARNER' ? learnerFeedback : teacherFeedback).map(f => <label key={f} className="mr-3 inline-flex items-center gap-1 text-sm">
          <input type="checkbox" checked={feedback.includes(f)} disabled={!feedback.includes(f) && feedback.length >= 6}
            onChange={e => setFeedback(old => e.target.checked ? [...old,f] : old.filter(x => x !== f))}/>{label(f)}</label>)}</fieldset>
      {error && <p role="alert" className="text-red-300">{error}</p>}<button className={action} disabled={busy}>{review ? 'Save review' : 'Submit review'}</button>
    </form></Modal>;
}
export function SessionReviewAction({ sessionId }) {
  const [eligible,setEligible] = useState(null), [error,setError] = useState(''), [busy,setBusy] = useState(false);
  async function open() {
    setBusy(true); setError('');
    try {
      let page = 0, result;
      do { const r = (await api.get('/reviews/eligible-sessions', {params:{page,size:100}})).data;
        result = r.content.find(s => s.sessionId === sessionId); page++;
        if (result || page >= r.totalPages) break;
      } while (true);
      if (result) setEligible(result); else setError('This session is no longer awaiting your review.');
    } catch (e) { setError(message(e)); } finally { setBusy(false); }
  }
  return <><button className={secondary} disabled={busy} onClick={open}>Rate session</button>
    {error && <p role="status" className="text-sm text-slate-300">{error}</p>}
    {eligible && <RateSessionDialog session={eligible} onClose={() => setEligible(null)}
      onSaved={() => setError('Review submitted.')}/>}</>;
}
export function ReviewCard({ review:r, scope='public', onChanged }) {
  const [dialog,setDialog] = useState(''), [error,setError] = useState(''), [busy,setBusy] = useState(false);
  async function withdraw() {
    setBusy(true); setError('');
    try { await reputationApi.withdraw(r.id); setDialog(''); onChanged?.(); }
    catch (e) { setError(message(e)); } finally { setBusy(false); }
  }
  return <article className={panel + ' my-2'}><div className="flex flex-wrap justify-between gap-2">
    <h3 className="font-semibold">{scope === 'submitted' ? r.recipientName : r.authorName} · {r.skillName || 'Legacy review'}</h3>
    {r.status && r.status !== 'PUBLISHED' && <Badge>{r.status}</Badge>}</div>
    <StarRating value={r.overall}/> <span className="text-sm text-slate-400">{date(r.createdAt)}</span>
    <p className="text-sm text-slate-300">{(r.feedback || []).map(label).join(' · ')}</p>
    {r.status !== 'WITHDRAWN' && <div className="mt-3 flex flex-wrap gap-2">
      {scope === 'submitted' && r.status === 'PUBLISHED' && <><button className={secondary} onClick={() => setDialog('edit')}>Edit</button>
        <button className={secondary} onClick={() => setDialog('withdraw')}>Withdraw</button></>}
      {scope !== 'submitted' && <ReportButton target="REVIEW" id={r.id}/>}</div>}
    {dialog === 'edit' && <RateSessionDialog review={r} onClose={() => setDialog('')} onSaved={onChanged}/>}
    {dialog === 'withdraw' && <Modal title="Withdraw review?" onClose={() => setDialog('')}>
      <p>This removes the review from public ratings and preserves its audit history.</p>
      {error && <p role="alert">{error}</p>}<button className={action + ' mt-3'} disabled={busy} onClick={withdraw}>Confirm withdrawal</button></Modal>}
  </article>;
}
function ReviewFilters({ rating,skill,onRating,onSkill }) {
  const [query,setQuery] = useState('');
  const term=useDebounced(query);
  const {data,loading,error}=useRemote('/skills?' + new URLSearchParams({size:'100',...(term ? {q:term} : {})}));
  return <div className="my-2 grid gap-2 sm:grid-cols-3"><label>Rating<select className={field} value={rating} onChange={e => onRating(e.target.value)}>
    <option value="">All</option>{[5,4,3,2,1].map(n => <option key={n}>{n}</option>)}</select></label>
    <label>Find skill<input className={field} value={query} onChange={e => {setQuery(e.target.value);onSkill('');}}/></label>
    <label>Skill<select className={field} value={skill} onChange={e => onSkill(e.target.value)}>
      <option value="">All skills</option>{data?.content.map(s => <option key={s.id} value={s.id}>{s.name}</option>)}</select></label>
    {error && <p role="alert">{error}</p>}{loading && <p className="text-sm">Loading skills…</p>}</div>;
}
export function PublicReviews({ userId }) {
  const [page,setPage] = useState(0), [rating,setRating] = useState(''), [skill,setSkill] = useState('');
  const params = new URLSearchParams({page:String(page),size:'10',...(rating ? {rating} : {}),...(skill ? {skillId:skill} : {})});
  const { data,loading,error } = useRemote('/users/' + userId + '/reviews?' + params);
  return <section className="my-4"><h2 className="text-xl font-semibold">Published reviews</h2>
    <ReviewFilters rating={rating} skill={skill} onRating={v => {setRating(v);setPage(0);}} onSkill={v => {setSkill(v);setPage(0);}}/>
    <Status loading={loading} error={error}/>{!loading && !error && data && <>{data.content.length ?
      data.content.map(r => <ReviewCard key={r.id} review={r}/>) : <p>No published reviews.</p>}<Pager page={data} onPage={setPage}/></>}</section>;
}
function ReviewSection({ scope }) {
  const [page,setPage] = useState(0), [rating,setRating] = useState(''), [skill,setSkill] = useState('');
  const path = scope === 'awaiting' ? '/reviews/eligible-sessions' : '/reviews/me/' + scope;
  const params = new URLSearchParams({page:String(page),size:'10',...(rating ? {rating} : {}),...(skill ? {skillId:skill} : {})});
  const { data,loading,error,reload } = useRemote(path + '?' + params);
  const [selected,setSelected] = useState(null);
  return <section>{scope !== 'awaiting' && <ReviewFilters rating={rating} skill={skill}
    onRating={v => {setRating(v);setPage(0);}} onSkill={v => {setSkill(v);setPage(0);}}/>}
    <Status loading={loading} error={error}/>{!loading && !error && data && <>
    {!data.content.length && <p>No {scope === 'awaiting' ? 'sessions awaiting review' : scope + ' reviews'}.</p>}
    {data.content.map(r => scope === 'awaiting' ? <article key={r.sessionId} className={panel + ' my-2'}>
      <h3>{r.skillName} · {r.recipientName}</h3><button className={secondary + ' mt-2'} onClick={() => setSelected(r)}>Rate session</button></article> :
      <ReviewCard key={r.id} review={r} scope={scope} onChanged={reload}/>)}
    <Pager page={data} onPage={setPage}/></>}
    {selected && <RateSessionDialog session={selected} onClose={() => setSelected(null)} onSaved={reload}/>}</section>;
}
export function MyReviews({ initialScope = 'awaiting' }) {
  const [scope,setScope] = useState(initialScope);
  return <section className={panel}><h1 className="text-2xl font-bold">My reviews</h1>
    <nav className="my-4 flex flex-wrap gap-2">{[['awaiting','Awaiting review'],['received','Received'],['submitted','Submitted']].map(([k,v]) =>
      <button key={k} className={scope === k ? action : secondary} onClick={() => setScope(k)}>{v}</button>)}</nav>
    <ReviewSection key={scope} scope={scope}/></section>;
}

