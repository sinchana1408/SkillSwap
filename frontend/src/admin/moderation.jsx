import React, { useState } from 'react';
import { adminPatch, adminPost, adminPut, adminUrl } from '../api/admin';
import { useAuth } from '../auth/AuthContext';
import { useRemote, Status } from '../features/shared';
import { AppLink, Button, Card, ErrorState, Input, Modal, PageHeader, Select, Textarea } from '../ui';
import { ActionFeedback, ConfirmationDialog, FilterToolbar, ListContent, ModerationDialog, StatusBadge,
  useAction, useAdminList, label } from './components';

export function AdminReviewsPage() {
  const list = useAdminList('reviews'), action = useAction();
  const [item, setItem] = useState(null), [decision, setDecision] = useState('');
  function close(){setItem(null);setDecision('');action.clear();}
  function decide(reason){
    action.run(() => adminPatch('reviews/' + item.id + '/' + decision, {reason}), () => {close();list.reload();});
  }
  const columns = [{key:'id'},{key:'sessionId'},{key:'skillId'},{key:'rating'},{key:'status',render:r => <StatusBadge value={r.status}/>},
    {key:'reportCount'},{key:'createdAt'},{key:'actions',render:r => <Button variant="secondary" onClick={() => {action.clear();setItem(r);}}>Inspect</Button>}];
  return <><PageHeader title="Review moderation" description="Inspect reported content and moderate eligible reviews with a reason."/>
    <ActionFeedback action={action}/><FilterToolbar filters={list.filters} update={list.update} dates
      options={[{key:'status',values:['REPORTED','PUBLISHED','HIDDEN','WITHDRAWN']}]} sorts={['createdAt','rating','status','id']}/>
    <ListContent list={list} columns={columns}/>
    {item && !decision && <ReviewDetails id={item.id} close={close} choose={setDecision}/>}
    {decision && <ModerationDialog title={label(decision) + ' review'} onClose={close} action={action} onSubmit={decide}/>}
  </>;
}
function ReviewDetails({ id, close, choose }) {
  const r = useRemote(adminUrl('reviews/' + id));
  return <Modal title={'Review #' + id} onClose={close}><Status loading={r.loading} error={r.error} onRetry={r.reload}/>
    {r.data && <><dl className="space-y-2 text-sm">{[['Status',r.data.status],['Rating',r.data.rating],['Session',r.data.sessionId],
      ['Skill',r.data.skillId],['Original comment',r.data.comment || 'No displayable comment']].map(([k,v]) =>
      <div key={k}><dt className="font-semibold">{k}</dt><dd className="break-words text-muted">{v ?? '—'}</dd></div>)}</dl>
      <div className="mt-4 flex flex-wrap gap-2">{r.data.status === 'PUBLISHED' && <Button onClick={() => choose('hide')}>Hide</Button>}
        {r.data.status === 'HIDDEN' && <Button onClick={() => choose('restore')}>Restore eligible review</Button>}</div></>}
  </Modal>;
}
export function AdminReportsPage() {
  const list = useAdminList('reports');
  const columns = [{key:'id',render:r => <AppLink to={'/admin/reports/' + r.id} className="ui-link">#{r.id}</AppLink>},
    {key:'targetType'},{key:'targetId',render:r => <span data-confidential>{r.targetId}</span>},
    {key:'reason',render:r => <span data-confidential>{r.reason}</span>},{key:'status',render:r => <StatusBadge value={r.status}/>},
    {key:'assignedAdminId'},{key:'createdAt'}];
  return <><PageHeader title="Confidential reports" description="Reporter identities are withheld from this queue."/>
    <FilterToolbar filters={list.filters} update={list.update} dates sorts={['createdAt','status','id']}
      options={[{key:'status',values:['OPEN','UNDER_REVIEW','RESOLVED','DISMISSED']},
        {key:'type',values:['USER','REVIEW','EXCHANGE']},
        {key:'reason',values:['USER_CONDUCT','INAPPROPRIATE_REVIEW','INAPPROPRIATE_EXCHANGE','HARASSMENT','SPAM','PRIVACY_CONCERN','OTHER_POLICY',
          'PERSONAL_INFORMATION','INAPPROPRIATE_CONTENT','OTHER']}]}/>
    <ListContent list={list} columns={columns}/></>;
}
export function ReportDetailsPanel({ report }) {
  const fields = [['Resource',report.target + ' #' + report.targetId],['Reason',label(report.reason)],['Status',label(report.status)],
    ['Assigned administrator',report.assignedAdminId ?? 'Unassigned'],['Created (UTC)',report.createdAt],
    ['Reviewed (UTC)',report.reviewedAt],['Resolved (UTC)',report.resolvedAt],['Decision',report.action],['Resolution reason',report.resolutionReason]];
  return <Card><dl className="grid gap-4 sm:grid-cols-2">{fields.map(([k,v]) => <div key={k}><dt className="text-sm text-muted">{k}</dt>
    <dd data-confidential className="break-words font-medium">{v ?? '—'}</dd></div>)}</dl>
    <h2 className="mb-2 mt-5 font-bold">Internal notes</h2><p data-confidential className="whitespace-pre-wrap break-words text-sm text-muted">{report.notes || 'No notes recorded.'}</p>
  </Card>;
}
function AssignmentDialog({ close, action, submit, current }) {
  const admins = useRemote(adminUrl('users',{role:'ADMIN',status:'ACTIVE',size:100,sort:'username',direction:'ASC'}));
  const [id, setId] = useState(current || '');
  return <Modal title="Assign administrator" onClose={close}><Status loading={admins.loading} error={admins.error} onRetry={admins.reload}/>
    <form onSubmit={e => {e.preventDefault();submit(Number(id));}}><label className="block text-sm">Administrator
      <Select required value={id} onChange={e => setId(e.target.value)}><option value="">Select administrator</option>
        {admins.data?.content.map(a => <option key={a.id} value={a.id}>{a.username}</option>)}</Select></label>
      {action.error && <ErrorState>{action.error}</ErrorState>}<Button className="mt-4" disabled={!id || action.busy}>Assign</Button></form>
  </Modal>;
}
function NoteDialog({ close, action, submit }) {
  const [notes, setNotes] = useState('');
  return <Modal title="Add internal note" onClose={close}><form onSubmit={e => {e.preventDefault();submit(notes.trim());}}>
    <label className="block text-sm">Note<Textarea required maxLength={1000} value={notes} onChange={e => setNotes(e.target.value)}/></label>
    {action.error && <ErrorState>{action.error}</ErrorState>}<Button className="mt-4" disabled={!notes.trim() || action.busy}>Save note</Button></form></Modal>;
}
export function AdminReportDetailsPage({ id }) {
  const auth = useAuth(), r = useRemote(adminUrl('reports/' + id)), action = useAction();
  const [dialog, setDialog] = useState('');
  const close = () => {setDialog('');action.clear();};
  const report = r.data, open = report && ['OPEN','UNDER_REVIEW'].includes(report.status);
  const own = report?.assignedAdminId === auth.user?.id;
  function send(endpoint, data) {
    action.run(() => adminPatch('reports/' + id + '/' + endpoint, data), () => {setDialog('');r.reload();});
  }
  const options = ['NO_ACTION', ...(report?.target === 'REVIEW' ? ['HIDE_REVIEW','RESTORE_REVIEW'] : []),
    ...(report?.target === 'USER' ? ['WARN_ACCOUNT','SUSPEND_ACCOUNT'] : []),
    ...(report?.target === 'EXCHANGE' ? ['CANCEL_PENDING'] : [])];
  const show = name => {action.clear();setDialog(name);};
  return <><AppLink className="ui-link" to="/admin/reports">Back to reports</AppLink>
    <PageHeader title={'Report #' + id} description="Confidential investigation record."/>
    <Status loading={r.loading} error={r.error} onRetry={r.reload}/><ActionFeedback action={action}/>
    {report && <><ReportDetailsPanel report={report}/>
      {open && <div className="mt-4 flex flex-wrap gap-2">
        <Button variant="secondary" onClick={() => show('assign')}>Assign</Button>
        {own && report.status === 'OPEN' && <Button onClick={() => send('start-review')}>Start investigation</Button>}
        {own && report.status === 'UNDER_REVIEW' && <><Button variant="secondary" onClick={() => show('note')}>Add note</Button>
          <Button onClick={() => show('resolve')}>Resolve</Button><Button variant="secondary" onClick={() => show('dismiss')}>Dismiss</Button></>}
      </div>}</>}
    {dialog === 'assign' && <AssignmentDialog close={close} action={action} current={report?.assignedAdminId} submit={adminId => send('assign',{adminId})}/>}
    {dialog === 'note' && <NoteDialog close={close} action={action} submit={notes => send('notes',{notes})}/>}
    {['resolve','dismiss'].includes(dialog) && <ModerationDialog title={label(dialog) + ' report'} onClose={close} action={action}
      actionOptions={dialog === 'resolve' ? options : undefined} onSubmit={(reason, choice) => send(dialog,{reason,action:choice})}/>}
  </>;
}
export function AnnouncementDialog({ item, close, action, save }) {
  const [title, setTitle] = useState(item?.title || ''), [message, setMessage] = useState(item?.message || '');
  const [audience, setAudience] = useState(item?.audience || 'ALL');
  const [scheduled, setScheduled] = useState(item?.scheduledAt?.slice(0,16) || ''), [expires, setExpires] = useState(item?.expiresAt?.slice(0,16) || '');
  return <Modal title={item ? 'Edit announcement draft' : 'Create announcement draft'} onClose={close}>
    <form className="space-y-3" onSubmit={e => {e.preventDefault();save({title:title.trim(),message:message.trim(),audience,
      scheduledAt:scheduled || null,expiresAt:expires || null});}}>
      <label className="block text-sm">Title<Input required maxLength={120} value={title} onChange={e => setTitle(e.target.value)}/></label>
      <label className="block text-sm">Message<Textarea required maxLength={1000} value={message} onChange={e => setMessage(e.target.value)}/></label>
      <label className="block text-sm">Audience<Select value={audience} onChange={e => setAudience(e.target.value)}>
        {['ALL','USERS','ADMINS'].map(a => <option key={a} value={a}>{label(a)}</option>)}</Select></label>
      <label className="block text-sm">Scheduled publication (UTC, optional)<Input type="datetime-local" value={scheduled} onChange={e => setScheduled(e.target.value)}/></label>
      <label className="block text-sm">Expiration (UTC, optional)<Input type="datetime-local" value={expires} onChange={e => setExpires(e.target.value)}/></label>
      {action.error && <ErrorState>{action.error}</ErrorState>}<Button disabled={action.busy || !title.trim() || !message.trim()}>Save draft</Button>
    </form></Modal>;
}
export function AdminAnnouncementsPage() {
  const list = useAdminList('announcements'), action = useAction(), [dialog, setDialog] = useState(null);
  const close = () => {setDialog(null);action.clear();};
  const open = (type,item) => {action.clear();setDialog({type,item});};
  const done = () => {setDialog(null);list.reload();};
  function save(data){action.run(() => dialog.item ? adminPut('announcements/' + dialog.item.id,data) : adminPost('announcements',data),done);}
  function change(){action.run(() => adminPatch('announcements/' + dialog.item.id + '/' + dialog.type),done);}
  const columns = [{key:'title'},{key:'audience'},{key:'status',render:r => <StatusBadge value={r.status}/>},{key:'scheduledAt'},
    {key:'createdAt'},{key:'actions',render:r => <div className="flex flex-wrap gap-2">
      {r.status === 'DRAFT' && <><Button variant="secondary" onClick={() => open('edit',r)}>Edit</Button>
        <Button onClick={() => open('publish',r)}>Publish</Button></>}
      {r.status !== 'ARCHIVED' && <Button variant="secondary" onClick={() => open('archive',r)}>Archive</Button>}</div>}];
  return <><PageHeader title="System announcements" description="Manage plain-text in-app notices for opted-in accounts.">
    <Button onClick={() => open('edit',null)}>Create draft</Button></PageHeader><ActionFeedback action={action}/>
    <FilterToolbar filters={list.filters} update={list.update} dates sorts={['createdAt','status','id']}
      options={[{key:'status',values:['DRAFT','SCHEDULED','PUBLISHED','ARCHIVED']}]}/><ListContent list={list} columns={columns}/>
    {dialog?.type === 'edit' && <AnnouncementDialog item={dialog.item} close={close} action={action} save={save}/>}
    {['publish','archive'].includes(dialog?.type) && <ConfirmationDialog title={label(dialog.type) + ' announcement'} onClose={close}
      action={action} onConfirm={change}>{dialog.type === 'publish' ? 'Publish now or at the configured UTC time?' : 'Archive this announcement?'}</ConfirmationDialog>}
  </>;
}

