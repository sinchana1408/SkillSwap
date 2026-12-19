import React, { useState } from 'react';
import { adminPatch, adminUrl } from '../api/admin';
import { useAuth } from '../auth/AuthContext';
import { useRemote, Status, Pager } from '../features/shared';
import { AppLink, Button, Card, ErrorState, PageHeader, Skeleton } from '../ui';
import { ActionFeedback, AdminDataTable, AnalyticsChart, ConfirmationDialog, FilterToolbar, ListContent,
  ModerationDialog, StatusBadge, useAction, useAdminList } from './components';

const state = {key:'status',values:['ACTIVE','INACTIVE']};
const userLink = id => '/admin/users/' + id;
export function AdminUsersPage() {
  const list = useAdminList('users');
  const columns = [{key:'username',render:r => <AppLink className="ui-link" to={userLink(r.id)}>{r.username}</AppLink>},
    {key:'displayName'}, {key:'role'}, {key:'active',title:'Status',render:r => <StatusBadge value={r.active ? 'ACTIVE' : 'SUSPENDED'}/>},
    {key:'createdAt'}];
  return <><PageHeader title="User management" description="Search limited account records and review moderation history."/>
    <FilterToolbar filters={list.filters} update={list.update} search dates sorts={['createdAt','username','displayName','id']}
      options={[state,{key:'role',values:['USER','ADMIN']}]}/><ListContent list={list} columns={columns}/></>;
}
export function AuditLogTable({ list }) {
  return <ListContent list={list} columns={[{key:'occurredAt',title:'Time (UTC)'},{key:'adminId',title:'Admin'},
    {key:'actionType'},{key:'targetType'},{key:'targetId'},{key:'reason'},{key:'changeSummary'},{key:'outcome'}]}/>;
}
export function AdminUserDetailsPage({ id }) {
  const auth = useAuth(), r = useRemote(adminUrl('users/' + id)), history = useRemote(adminUrl('audit-logs', {targetType:'USER',targetId:id,size:20}));
  const action = useAction(), [dialog, setDialog] = useState('');
  const close = () => {setDialog(''); action.clear();};
  const data = r.data;
  function change(reason) {
    action.run(() => adminPatch('users/' + id + '/' + dialog, dialog === 'suspend' ? {reason} : undefined),
      () => {setDialog(''); r.reload(); history.reload();});
  }
  return <><AppLink className="ui-link" to="/admin/users">Back to users</AppLink>
    <PageHeader title="Account details" description="Limited administrative account information."/>
    <Status loading={r.loading} error={r.error} onRetry={r.reload}/><ActionFeedback action={action}/>
    {data && <Card className="mb-5"><div className="flex flex-wrap justify-between gap-3">
      <div><h2 className="text-xl font-bold">{data.displayName}</h2><p className="text-muted">@{data.username} · #{data.id}</p>
        <StatusBadge value={data.active ? 'ACTIVE' : 'SUSPENDED'}/></div>
      {data.active ? <Button variant="secondary" disabled={Number(id) === auth.user?.id} onClick={() => {action.clear(); setDialog('suspend');}}>Suspend account</Button>
        : <Button onClick={() => {action.clear(); setDialog('reactivate');}}>Reactivate account</Button>}</div>
      <dl className="mt-4 grid grid-cols-2 gap-3 text-sm md:grid-cols-4">{[['Role',data.role],['Registered',data.createdAt],
        ['Skill records',data.skillCount],['Exchanges',data.exchangeCount]].map(([k,v]) => <div key={k}><dt className="text-muted">{k}</dt><dd className="font-semibold">{v}</dd></div>)}</dl>
    </Card>}
    <h2 className="mb-3 text-xl font-bold">Account moderation history</h2>
    <Status loading={history.loading} error={history.error} onRetry={history.reload}/>
    {history.data && <AdminDataTable columns={[{key:'occurredAt'},{key:'actionType'},{key:'reason'},{key:'changeSummary'}]} rows={history.data.content}/>}
    {dialog === 'suspend' && <ModerationDialog title="Suspend account" onClose={close} action={action} onSubmit={change}/>}
    {dialog === 'reactivate' && <ConfirmationDialog title="Reactivate account" onClose={close} action={action} onConfirm={() => change()}>
      The account will be able to sign in again. Previous tokens remain invalid.</ConfirmationDialog>}
  </>;
}
const statuses = {
  exchanges:['PENDING','ACCEPTED','REJECTED','CANCELLED','COMPLETED'],
  sessions:['PROPOSED','CONFIRMED','DECLINED','CANCELLED','COMPLETED'],
};
function Monitoring({ resource }) {
  const session = resource === 'sessions', list = useAdminList(resource);
  const [skill, setSkill] = useState(''), [selected, setSelected] = useState('');
  const [cancel, setCancel] = useState(null), action = useAction();
  const analytics = useRemote(adminUrl('analytics/' + resource, {preset:'30'}));
  function filterSkill(e){e.preventDefault(); list.update('skill', skill); setSelected(skill);}
  const columns = session ? [{key:'id'},{key:'exchangeId'},{key:'skillName'},{key:'status',render:r => <StatusBadge value={r.status}/>},
    {key:'startsAt',title:'Scheduled (UTC)'},{key:'durationMinutes'},{key:'completedAt'}] :
    [{key:'id'},{key:'senderId'},{key:'receiverId'},{key:'offeredSkillName'},{key:'requestedSkillName'},
      {key:'status',render:r => <StatusBadge value={r.status}/>},{key:'createdAt'},{key:'completedAt'},{key:'sessionCount'}];
  columns.push({key:'actions',render:r => (session ? ['PROPOSED','CONFIRMED'].includes(r.status) : r.status === 'PENDING') &&
    <Button variant="secondary" onClick={() => {action.clear();setCancel(r.id);}}>Moderation cancellation</Button>});
  return <><PageHeader title={session ? 'Learning session monitoring' : 'Exchange monitoring'} description="Read-only operational records. Private coordination content is excluded."/>
    <FilterToolbar filters={list.filters} update={list.update} dates sorts={session ? ['createdAt','startsAt','status','id'] : ['createdAt','status','id']}
      options={[{key:'status',values:statuses[resource]}]}/>
    <form className="mb-4 flex flex-wrap items-end gap-2" onSubmit={filterSkill}><label className="text-sm">Skill ID
      <input type="number" min="1" className="ui-field" value={skill} onChange={e => setSkill(e.target.value)}/></label>
      <Button type="submit" variant="secondary">Filter</Button>{selected && <Button variant="secondary" onClick={() => {setSkill('');setSelected('');list.update('skill','');}}>Clear</Button>}</form>
    <ListContent list={list} columns={columns}/>
    <ActionFeedback action={action}/>
    {cancel != null && <ModerationDialog title="Cancel for moderation" action={action} onClose={() => {setCancel(null);action.clear();}}
      onSubmit={reason => action.run(() => adminPatch(resource + '/' + cancel + '/cancel',{reason}), () => {setCancel(null);list.reload();})}/>}
    <div className="mt-5"><Status loading={analytics.loading} error={analytics.error} onRetry={analytics.reload}/>
      {analytics.data && <AnalyticsChart title="Status distribution · last 30 days" data={analytics.data.series.statuses}/>}</div>
  </>;
}
export const AdminExchangesPage = () => <Monitoring resource="exchanges"/>;
export const AdminSessionsPage = () => <Monitoring resource="sessions"/>;
export function AdminAuditLogsPage() {
  const list = useAdminList('audit-logs'), [id, setId] = useState('');
  return <><PageHeader title="Administrative audit logs" description="Append-only application history. Entries cannot be edited here."/>
    <FilterToolbar filters={list.filters} update={list.update} dates sorts={['createdAt','action','id']}
      options={[{key:'targetType',title:'Target type',values:['USER','CATEGORY','SKILL','REPORT','REVIEW','EXCHANGE','SESSION','ANNOUNCEMENT']}]}/>
    <form className="mb-4 flex items-end gap-2" onSubmit={e => {e.preventDefault();list.update('targetId',id);}}>
      <label className="text-sm">Target ID<input className="ui-field" type="number" min="1" value={id} onChange={e => setId(e.target.value)}/></label>
      <Button variant="secondary">Filter</Button></form>
    <AuditLogTable list={list}/></>;
}

