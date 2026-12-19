import React, { useEffect, useMemo, useState } from 'react';
import { api } from '../api/client';
import { sessionApi, proposalKey } from '../api/sessions';
import { useAuth } from '../auth/AuthContext';
import { field, action, secondary, panel, Link, Pager, Status, Modal, message, useRemote } from './shared';
import { SessionReviewAction } from './reputation';
import { PageHeader } from '../ui';
import { dateKey, addDays, monthStart, weekStart } from '../calendar';

const states=['PROPOSED','CONFIRMED','DECLINED','CANCELLED','COMPLETED'];
const colors={PROPOSED:'bg-amber-900 text-amber-200',CONFIRMED:'bg-teal-900 text-teal-200',
  DECLINED:'bg-red-950 text-red-200',CANCELLED:'bg-slate-700 text-slate-200',COMPLETED:'bg-blue-900 text-blue-200'};
const defaultZone=()=>Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC';
const zones=()=>['UTC',...(Intl.supportedValuesOf ? Intl.supportedValuesOf('timeZone') : [])];
const format=(value,zone) => value ? new Intl.DateTimeFormat(undefined,{timeZone:zone,dateStyle:'medium',timeStyle:'short'}).format(new Date(value)) : 'Unknown';
function useSessionRemote(url) {
  const remote=useRemote(url);
  useEffect(()=>{
    window.addEventListener('skillswap:sessions-changed',remote.reload);
    window.addEventListener('skillswap:exchanges-changed',remote.reload);
    return ()=>{window.removeEventListener('skillswap:sessions-changed',remote.reload);
      window.removeEventListener('skillswap:exchanges-changed',remote.reload);};
  },[remote.reload]);
  return remote;
}
function ZoneField({value,onChange}) {
  const options=useMemo(()=>[...new Set([value,...zones()])], [value]);
  return <label>Display timezone<select name="timezone" className={field} value={value} onChange={e=>onChange(e.target.value)}>
    {options.map(z=><option key={z}>{z}</option>)}</select></label>;
}
export function SessionStatusBadge({status}) {
  return <span className={'rounded-full px-3 py-1 text-xs font-semibold '+(colors[status]||'')}>{status}</span>;
}
export function AvailabilitySlotPicker({exchangeId,duration,zone,excludeSessionId,localStart,offset,onTime,ack,setAck}) {
  const params=new URLSearchParams({durationMinutes:String(duration),timezone:zone,...(excludeSessionId?{excludeSessionId:String(excludeSessionId)}:{})});
  const data=useSessionRemote(duration && zone ? '/exchanges/'+exchangeId+'/available-slots?'+params : null);
  const [date,setDate]=useState('');
  useEffect(()=>{
    if(data.data?.slots?.length && !date) setDate(data.data.slots[0].localStart.slice(0,10));
  },[data.data,date]);
  const slots=(data.data?.slots||[]).filter(s=>s.localStart.slice(0,10)===date);
  return <div className="space-y-3">
    <Status loading={data.loading} error={data.error}/>
    {!data.loading && !data.error && data.data && (data.data.availabilityKnown ? <>
      <label>Slot date<input name="slotDate" type="date" className={field} value={date} onChange={e=>setDate(e.target.value)}/></label>
      <label>Shared time slots<select name="slot" className={field} value={slots.some(s=>s.localStart===localStart && s.offset===offset)?localStart+'|'+offset:''}
        onChange={e=>{const s=slots.find(x=>x.localStart+'|'+x.offset===e.target.value);if(s) onTime(s.localStart,s.offset);}}>
        <option value="">Choose a time</option>{slots.map(s=><option key={s.startsAt} value={s.localStart+'|'+s.offset}>
          {s.localStart.slice(11,16)} · UTC{s.offset}</option>)}</select></label>
      {!slots.length && <p className="text-slate-400">No shared slots on this date.</p>}
    </> : <>
      <p className="text-amber-200">Availability is unknown for a participant. Enter a time for explicit confirmation.</p>
      <label>Local start<input className={field} type="datetime-local" value={localStart.slice(0,16)}
        onChange={e=>onTime(e.target.value,'')}/></label>
      <label>UTC offset for ambiguous times (optional)<input className={field} placeholder="+01:00" value={offset}
        onChange={e=>onTime(localStart,e.target.value)}/></label>
      <label className="flex gap-2"><input type="checkbox" checked={ack} onChange={e=>setAck(e.target.checked)}/>
        I acknowledge the unknown availability.</label>
    </>)}
  </div>;
}
function TimeFields({exchangeId,excludeSessionId,form,set}) {
  return <>
    <ZoneField value={form.timezone} onChange={z=>set(f=>({...f,timezone:z,localStart:'',offset:'',acknowledgeUnknownAvailability:false}))}/>
    <label>Duration in minutes<input name="durationMinutes" className={field} type="number" min="1" max="1440" required value={form.durationMinutes}
      onChange={e=>set(f=>({...f,durationMinutes:e.target.value,localStart:'',offset:''}))}/></label>
    <AvailabilitySlotPicker key={form.timezone} exchangeId={exchangeId} duration={Number(form.durationMinutes)} zone={form.timezone}
      excludeSessionId={excludeSessionId} localStart={form.localStart} offset={form.offset} ack={form.acknowledgeUnknownAvailability}
      onTime={(localStart,offset)=>set(f=>({...f,localStart,offset}))}
      setAck={v=>set(f=>({...f,acknowledgeUnknownAvailability:v}))}/>
  </>;
}
const initialTime=()=>({timezone:defaultZone(),durationMinutes:60,localStart:'',offset:'',acknowledgeUnknownAvailability:false});
function timePayload(f) { return {timezone:f.timezone,durationMinutes:Number(f.durationMinutes),localStart:f.localStart,
  offset:f.offset||null,acknowledgeUnknownAvailability:f.acknowledgeUnknownAvailability}; }

export function ScheduleSessionModal({exchange,onClose}) {
  const [form,set]=useState(()=>({...initialTime(),direction:'offered',title:'',objectives:''}));
  const [key]=useState(proposalKey);
  const [busy,setBusy]=useState(false), [error,setError]=useState('');
  const offered=form.direction==='offered';
  async function submit(e) {
    e.preventDefault(); if(busy) return;
    if(!form.localStart) {setError('Choose a shared slot or enter a local start.');return;}
    setBusy(true);setError('');
    try {await sessionApi.propose({...timePayload(form),exchangeId:exchange.id,skillId:offered?exchange.offeredSkill.id:exchange.requestedSkill.id,
      teacherId:offered?exchange.sender.id:exchange.receiver.id,learnerId:offered?exchange.receiver.id:exchange.sender.id,
      title:form.title,objectives:form.objectives},key);onClose();}
    catch(err){setError(message(err));} finally{setBusy(false);}
  }
  return <Modal title="Schedule Session" onClose={()=>!busy && onClose()}><form className="space-y-3" onSubmit={submit}>
    <p>Online learning session</p>
    <label>Skill<select name="direction" className={field} value={form.direction} onChange={e=>set(f=>({...f,direction:e.target.value}))}>
      <option value="offered">{exchange.offeredSkill.name} · {exchange.sender.displayName} teaches</option>
      <option value="requested">{exchange.requestedSkill.name} · {exchange.receiver.displayName} teaches</option>
    </select></label>
    <label>Title<input name="sessionTitle" className={field} required maxLength={120} value={form.title} onChange={e=>set(f=>({...f,title:e.target.value}))}/></label>
    <label>Learning objectives<textarea name="objectives" className={field} required maxLength={2000} value={form.objectives} onChange={e=>set(f=>({...f,objectives:e.target.value}))}/></label>
    <p className="text-sm text-slate-400">Keep contact details, locations and external links out of descriptions.</p>
    <TimeFields exchangeId={exchange.id} form={form} set={set}/>
    <Status error={error}/><button className={action} disabled={busy}>{busy?'Proposing…':'Propose session'}</button>
  </form></Modal>;
}
export function RescheduleSessionModal({session,onClose}) {
  const [form,set]=useState(()=>({...initialTime(),timezone:session.timezone,durationMinutes:session.durationMinutes||60}));
  const [busy,setBusy]=useState(false), [error,setError]=useState('');
  async function submit(e) {
    e.preventDefault();if(busy) return;
    if(!form.localStart){setError('Choose a shared slot or enter a local start.');return;}
    setBusy(true);setError('');
    try {await sessionApi.reschedule(session.id,timePayload(form));onClose();}
    catch(err){setError(message(err));}finally{setBusy(false);}
  }
  return <Modal title="Propose replacement time" onClose={()=>!busy && onClose()}>
    <form className="space-y-3" onSubmit={submit}>
      <p>Confirmed time remains reserved until the other participant approves the replacement.</p>
      <p>{format(session.startsAt,session.timezone)} · {session.timezone}</p>
      <TimeFields exchangeId={session.exchangeId} excludeSessionId={session.id} form={form} set={set}/>
      <Status error={error}/><button className={action} disabled={busy}>{busy?'Proposing…':'Propose replacement'}</button>
    </form></Modal>;
}
export function SessionCompletionDialog({title='Confirm session completion',busy,error,onClose,onConfirm}) {
  return <Modal title={title} onClose={()=>!busy && onClose()}>
    <p>Each participant must independently confirm. Completion cannot be reversed.</p>
    <Status error={error}/><button className={action+' mt-3'} disabled={busy} onClick={onConfirm}>{busy?'Processing…':'Confirm completion'}</button>
  </Modal>;
}
export function SessionCard({session,detail=false}) {
  const {user}=useAuth();
  const [dialog,setDialog]=useState(''),[reason,setReason]=useState(''),[ack,setAck]=useState(false),[busy,setBusy]=useState(false),[error,setError]=useState('');
  const [now,setNow]=useState(Date.now);
  useEffect(()=>{
    if(session.status!=='CONFIRMED' || !session.endsAt) return;
    const delay=Date.parse(session.endsAt)-now;
    if(delay<=0 || !Number.isFinite(delay)) return;
    const timer=window.setTimeout(()=>setNow(Date.now()),Math.min(delay+50,2147483647));
    return ()=>window.clearTimeout(timer);
  },[session.status,session.endsAt,now]);
  const pending=session.pendingReschedule, proposer=pending?.proposerId ?? session.proposer?.id;
  const canDecide=session.status==='PROPOSED' && proposer!==user.id;
  const ownCompletion=session.teacher?.id===user.id ? session.teacherCompletedAt : session.learnerCompletedAt;
  async function run(kind) {
    if(busy)return;setBusy(true);setError('');
    try{await sessionApi.action(session.id,kind,kind==='confirm'?{acknowledgeUnknownAvailability:ack}:
      kind==='cancel'?{reason:reason||null}:null);setDialog('');}
    catch(e){setError(message(e));}finally{setBusy(false);}
  }
  function ask(kind){setError('');setReason('');setAck(false);setDialog(kind);}
  return <article className={panel}>
    <div className="flex flex-wrap items-center justify-between gap-2">
      <h3 className="text-lg font-semibold">{session.title||'Legacy session'}</h3><SessionStatusBadge status={session.status}/></div>
    <p>{session.skill?.name||'Skill not recorded'} · {session.teacher?.displayName||'Unknown teacher'} teaches</p>
    <p className="text-slate-300">{pending?'Reserved time · ':''}{format(session.startsAt,session.timezone)} · {session.timezone}
      {session.durationMinutes ? ' · ' + session.durationMinutes + ' min' : ''}</p>
    {session.learner && <p className="text-sm text-muted">Learner · {session.learner.displayName}</p>}
    {pending && <p className="text-amber-200">Proposed replacement · {format(pending.startsAt,pending.timezone)} · {pending.timezone}</p>}
    {detail && <><p className="my-3 whitespace-pre-wrap break-words">{session.objectives}</p>
      <p> Learner · {session.learner?.displayName||'Unknown'}</p>
      <p>Teacher completion · {session.teacherCompletedAt?'Confirmed':'Awaiting confirmation'}</p>
      <p>Learner completion · {session.learnerCompletedAt?'Confirmed':'Awaiting confirmation'}</p>
      {session.cancellationReason && <p>Reason · {session.cancellationReason}</p>}
      {!!session.rescheduleHistory?.length && <details className="my-3"><summary>Rescheduling history</summary>
        {session.rescheduleHistory.map(r=><p key={r.id}>{format(r.previousStart,r.previousTimezone)} → {format(r.startsAt,r.timezone)} · {r.status}</p>)}</details>}
    </>}
    {!detail && <Link to={'/sessions/'+session.id}>View session</Link>}
    <div className="mt-3 flex flex-wrap gap-2">
      {session.status==='COMPLETED' && session.teacher && session.learner && <SessionReviewAction sessionId={session.id}/>}
      {canDecide && <><button className={action} disabled={busy} onClick={()=>ask('confirm')}>Confirm</button>
        <button className={secondary} disabled={busy} onClick={()=>ask('decline')}>Decline</button></>}
      {(session.status==='CONFIRMED'||session.status==='PROPOSED' && (proposer===user.id||pending)) &&
        <button className={secondary} disabled={busy} onClick={()=>ask('cancel')}>{pending && proposer===user.id?'Withdraw replacement':'Cancel'}</button>}
      {session.status==='CONFIRMED' && <>
        <button className={secondary} disabled={busy} onClick={()=>ask('reschedule')}>Reschedule</button>
        {!ownCompletion && session.endsAt && Date.parse(session.endsAt)<=now &&
          <button className={action} disabled={busy} onClick={()=>ask('complete')}>Confirm completion</button>}
        {ownCompletion && <span className="text-sm text-muted">Your completion is confirmed.</span>}
        {!ownCompletion && session.endsAt && Date.parse(session.endsAt)>now &&
          <span className="text-sm text-muted">Completion opens after the scheduled end.</span>}</>}
    </div>
    {!dialog && <Status error={error}/>}
    {dialog==='reschedule' && <RescheduleSessionModal session={session} onClose={()=>setDialog('')}/>}
    {dialog==='complete' && <SessionCompletionDialog busy={busy} error={error} onClose={()=>setDialog('')} onConfirm={()=>run('complete')}/>}
    {['confirm','decline','cancel'].includes(dialog) && <Modal title={dialog[0].toUpperCase()+dialog.slice(1)+' session'} onClose={()=>!busy && setDialog('')}>
      <form className="space-y-3" onSubmit={e=>{e.preventDefault();run(dialog);}}>
        {dialog==='confirm' && <label className="flex gap-2"><input type="checkbox" checked={ack} onChange={e=>setAck(e.target.checked)}/>
          I acknowledge any unknown availability.</label>}
        {dialog==='cancel' && <label>Reason (optional)<textarea className={field} maxLength={500} value={reason} onChange={e=>setReason(e.target.value)}/></label>}
        <Status error={error}/><button className={action} disabled={busy}>{busy?'Processing…':'Confirm '+dialog}</button>
      </form></Modal>}
  </article>;
}
export function SessionDetails({id}) {
  const data=useSessionRemote('/sessions/'+id);
  return <section><Link to="/sessions">All sessions</Link><h1 className="my-4 text-2xl font-bold">Session details</h1>
    <Status loading={data.loading} error={data.error}/>{!data.loading && !data.error && data.data && <SessionCard session={data.data} detail/>}</section>;
}
const sessionTabs=[['/sessions','Learning sessions'],['/sessions/upcoming','Upcoming'],['/sessions/calendar','Calendar'],['/sessions/history','History']];
export function SessionList({scope=''}) {
  const [page,setPage]=useState(0),[status,setStatus]=useState(''),[from,setFrom]=useState(''),[to,setTo]=useState('');
  const params=new URLSearchParams({page:String(page),size:'12',...(status && scope!=='/upcoming'?{status}:{}),
    ...(from?{from:new Date(from).toISOString()}:{}),...(to?{to:new Date(to).toISOString()}:{})});
  const data=useSessionRemote('/sessions'+scope+'?'+params);
  return <section><h1 className="mb-4 text-2xl font-bold">{sessionTabs.find(([p])=>p==='/sessions'+scope)?.[1]}</h1>
    <nav className="mb-4 flex flex-wrap gap-4">{sessionTabs.map(([p,label])=><Link key={p} to={p}>{label}</Link>)}</nav>
    <div className={panel+' mb-4 grid gap-3 md:grid-cols-3'}>
      {scope!=='/upcoming' && <label>Status<select className={field} value={status} onChange={e=>{setStatus(e.target.value);setPage(0);}}>
        <option value="">All</option>{states.map(s=><option key={s}>{s}</option>)}</select></label>}
      <label>From<input className={field} type="date" value={from} onChange={e=>{setFrom(e.target.value);setPage(0);}}/></label>
      <label>Until<input className={field} type="date" value={to} onChange={e=>{setTo(e.target.value);setPage(0);}}/></label>
    </div>
    <Status loading={data.loading} error={data.error}/>
    {!data.loading && !data.error && data.data && <>{data.data.content.length?<div className="grid gap-4 md:grid-cols-2">
      {data.data.content.map(s=><SessionCard key={s.id} session={s}/>)}</div>:<p>No sessions found.</p>}
      <Pager page={data.data} onPage={setPage}/></>}
  </section>;
}
export function SessionCalendar() {
  const [zone,setZone]=useState(defaultZone),[date,setDate]=useState(()=>dateKey(new Date(),defaultZone())),[mode,setMode]=useState('week');
  const [rows,setRows]=useState([]),[loading,setLoading]=useState(true),[error,setError]=useState(''),[revision,setRevision]=useState(0);
  const start=weekStart(mode==='month'?monthStart(date):date), days=mode==='month'?42:7;
  useEffect(()=>{
    const controller=new AbortController();setLoading(true);setError('');
    async function load(){
      const all=[];let page=0,total=1;
      // Pad UTC bounds to include all local dates in the selected zone.
      const from=addDays(start,-2)+'T00:00:00Z',to=addDays(start,days+2)+'T00:00:00Z';
      while(page<total) {const r=await api.get('/sessions',{signal:controller.signal,params:{from,to,page,size:100,sort:'startsAt',direction:'ASC'}});
        all.push(...r.data.content);total=r.data.totalPages;page++;}
      if(!controller.signal.aborted)setRows(all);
    }
    load().catch(e=>{if(!controller.signal.aborted)setError(message(e));}).finally(()=>{if(!controller.signal.aborted)setLoading(false);});
    return ()=>controller.abort();
  },[start,days,zone,revision]);
  useEffect(()=>{const refresh=()=>setRevision(v=>v+1);window.addEventListener('skillswap:sessions-changed',refresh);
    window.addEventListener('skillswap:exchanges-changed',refresh);return ()=>{window.removeEventListener('skillswap:sessions-changed',refresh);
      window.removeEventListener('skillswap:exchanges-changed',refresh);};},[]);
  function shift(n) {
    if(mode!=='month') setDate(addDays(date,n*7));
    else {const d=new Date(monthStart(date)+'T12:00:00Z');d.setUTCMonth(d.getUTCMonth()+n);setDate(d.toISOString().slice(0,10));}
  }
  const today=dateKey(new Date(),zone);
  function dayLabel(day) { return new Intl.DateTimeFormat(undefined,{weekday:'short',month:'short',day:'numeric',timeZone:'UTC'}).format(new Date(day+'T12:00:00Z')); }
  return <section><PageHeader title="Session calendar" description="View your learning sessions in your selected timezone."/>
    <nav className="mb-4 flex flex-wrap gap-4">{sessionTabs.map(([p,label])=><Link key={p} to={p}>{label}</Link>)}</nav>
    <div className={panel+' mb-4 grid gap-3 md:grid-cols-3'}>
      <ZoneField value={zone} onChange={setZone}/><label>Selected date<input name="calendarDate" type="date" className={field} value={date} onChange={e=>e.target.value && setDate(e.target.value)}/></label>
      <label>View<select name="calendarMode" className={field} value={mode} onChange={e=>setMode(e.target.value)}><option value="week">Weekly</option><option value="month">Monthly</option><option value="list">List</option></select></label>
    </div>
    <div className="mb-3 flex gap-3"><button className={secondary} onClick={()=>shift(-1)}>Previous</button>
      <button className={secondary} onClick={()=>setDate(dateKey(new Date(),zone))}>Today</button>
      <button className={secondary} onClick={()=>shift(1)}>Next</button></div>
    <Status loading={loading} error={error}/>
    {!loading && !error && <div className={(mode==='list'?'':'hidden md:grid md:grid-cols-7 ')+'gap-2'}>{Array.from({length:days},(_,i)=>{
      const day=addDays(start,i),events=rows.filter(s=>dateKey(s.startsAt,zone)===day);
      return <div key={day} className={'min-h-24 rounded-lg border bg-surface p-2 '+(day===today?'border-link':'border-line')}>
        <strong className="text-sm">{dayLabel(day)}</strong>{day===today && <span className="ml-1 text-xs text-link">Today</span>}
        {events.map(s=><div key={s.id} className="my-2 rounded bg-tint p-2 text-sm"><Link to={'/sessions/'+s.id}>{s.title||'Legacy session'}</Link>
          <p>{format(s.startsAt,zone)} · {s.status}</p>{s.pendingReschedule && <p>Replacement pending</p>}</div>)}</div>;
    })}</div>}
    {!loading && !error && mode!=='list' && <div className="space-y-2 md:hidden">{Array.from({length:days},(_,i)=>{
      const day=addDays(start,i),events=rows.filter(s=>dateKey(s.startsAt,zone)===day);
      if(!events.length) return null;
      return <section key={day} className="ui-card"><h2 className="font-bold">{dayLabel(day)} {day===today && '· Today'}</h2>
        {events.map(s=><p key={s.id} className="mt-2"><Link to={'/sessions/'+s.id}>{s.title||'Legacy session'}</Link>
          {' · '}{format(s.startsAt,zone)} · {s.status}</p>)}</section>;
    })}{!rows.length && <p className="text-muted">No sessions in this period.</p>}
      <button className="ui-secondary" onClick={()=>setMode('list')}>Show week as list</button></div>}
  </section>;
}
export function SessionDashboard() {
  const data=useSessionRemote('/sessions/statistics');
  return <section className="my-5"><div className="flex justify-between gap-2"><h2 className="text-xl font-semibold">Learning sessions</h2>
    <Link to="/sessions/calendar">Session calendar</Link></div><Status loading={data.loading} error={data.error}/>
    {!data.loading && !data.error && data.data && <>
      <div className="my-3 grid gap-2 sm:grid-cols-3">{[['Upcoming confirmed',data.data.upcomingConfirmed,'/sessions/upcoming'],
        ['Pending proposals',data.data.pendingProposals,'/sessions'],['Completed',data.data.completed,'/sessions/history']].map(([label,n,path])=>
        <div key={label} className="rounded border border-slate-700 p-3"><Link to={path}>{label}</Link><p className="text-xl">{n}</p></div>)}</div>
      <p>Next scheduled · {data.data.next?<Link to={'/sessions/'+data.data.next.id}>{data.data.next.title||'Session'} · {format(data.data.next.startsAt,data.data.next.timezone)}</Link>:'None'}</p>
      <h3 className="mt-3 font-semibold">Recent session activity</h3>
      {data.data.recent.map(s=><p key={s.id}><Link to={'/sessions/'+s.id}>{s.title||'Legacy session'}</Link> · {s.status}</p>)}
    </>}
  </section>;
}
export function ExchangeSessions({exchange}) {
  const {user}=useAuth(),[open,setOpen]=useState(false),[confirm,setConfirm]=useState(false),[busy,setBusy]=useState(false),[error,setError]=useState('');
  const [rows,setRows]=useState([]),[loading,setLoading]=useState(true),[loadError,setLoadError]=useState(''),[revision,setRevision]=useState(0);
  useEffect(()=>{
    const c=new AbortController();setLoading(true);setLoadError('');
    async function load(){let page=0,total=1,all=[];while(page<total){const r=await api.get('/exchanges/'+exchange.id+'/sessions',{signal:c.signal,params:{page,size:100}});
      all.push(...r.data.content);total=r.data.totalPages;page++;}if(!c.signal.aborted)setRows(all);}
    load().catch(e=>{if(!c.signal.aborted)setLoadError(message(e));}).finally(()=>{if(!c.signal.aborted)setLoading(false);});
    return ()=>c.abort();
  },[exchange.id,revision]);
  useEffect(()=>{const f=()=>setRevision(v=>v+1);window.addEventListener('skillswap:sessions-changed',f);
    return ()=>window.removeEventListener('skillswap:sessions-changed',f);},[]);
  const completed=rows.filter(s=>s.status==='COMPLETED'),unresolved=rows.filter(s=>['PROPOSED','CONFIRMED'].includes(s.status));
  const directions=new Set(completed.map(s=>s.teacher?.id).filter(Boolean));
  const eligible=exchange.status==='ACCEPTED' && !unresolved.length && directions.has(exchange.sender.id) && directions.has(exchange.receiver.id);
  const ownConfirmed=exchange.sender.id===user.id?exchange.senderCompletionAt:exchange.receiverCompletionAt;
  async function complete(){setBusy(true);setError('');try{await sessionApi.completeExchange(exchange.id);setConfirm(false);}
    catch(e){setError(message(e));}finally{setBusy(false);}}
  return <section className={panel+' my-4'}><h2 className="text-xl font-semibold">Exchange sessions</h2>
    {exchange.status==='ACCEPTED' && <button className={action+' my-3'} onClick={()=>setOpen(true)}>Schedule Session</button>}
    <Status loading={loading} error={loadError}/>
    {!loading && !loadError && <>
      <p>{completed.length} completed · {unresolved.filter(s=>s.status==='PROPOSED').length} proposed · {unresolved.filter(s=>s.status==='CONFIRMED').length} confirmed</p>
      {rows.length?<div className="my-3 space-y-2">{rows.map(s=><p key={s.id}><Link to={'/sessions/'+s.id}>{s.title||'Legacy session'}</Link> · {s.status} · {format(s.startsAt,s.timezone)}</p>)}</div>:<p>No sessions yet.</p>}
      <p>Exchange completion requires a completed session in each direction and no unresolved sessions.</p>
      <p>Sender confirmation · {exchange.senderCompletionAt?'Confirmed':'Pending'} · Receiver confirmation · {exchange.receiverCompletionAt?'Confirmed':'Pending'}</p>
      {eligible && <button className={action+' mt-3'} disabled={!!ownConfirmed} onClick={()=>{setError('');setConfirm(true);}}>
        {ownConfirmed?'Completion confirmed':'Confirm exchange completion'}</button>}
    </>}
    {open && <ScheduleSessionModal exchange={exchange} onClose={()=>setOpen(false)}/>}
    {confirm && <SessionCompletionDialog title="Confirm exchange completion" busy={busy} error={error}
      onClose={()=>setConfirm(false)} onConfirm={complete}/>}
  </section>;
}

