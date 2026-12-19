import React, { useState } from 'react';
import { adminUrl } from '../api/admin';
import { useRemote, Status } from '../features/shared';
import { Button, Input, PageHeader, Select } from '../ui';
import { AnalyticsChart, StatisticsCard, label } from './components';

const counts = [
  ['registeredUsers','Registered users'],['activeAccounts','Active accounts'],['suspendedAccounts','Suspended accounts'],
  ['newRegistrations','New registrations'],['categories','Categories'],['activeSkills','Active skills'],
  ['teachingSkills','Teaching records'],['learningSkills','Learning records'],
  ['exchangesPENDING','Pending exchanges'],['exchangesACCEPTED','Accepted exchanges'],
  ['exchangesCOMPLETED','Completed exchanges'],['exchangesCANCELLED','Cancelled exchanges'],
  ['sessionsPROPOSED','Proposed sessions'],['sessionsCONFIRMED','Confirmed sessions'],['sessionsCOMPLETED','Completed sessions'],
  ['publishedReviews','Published reviews'],['pendingReports','Pending reports'],['resolvedReports','Resolved reports'],
];
const charts = [
  ['registrations','registrations','Registration trend'],['exchanges','activity','Exchange activity'],
  ['exchanges','statuses','Exchange statuses'],['sessions','completions','Session completions'],
  ['sessions','statuses','Session statuses'],['skills','teach','Popular teaching skills'],
  ['skills','learn','Popular learning skills'],['reviews','ratings','Review ratings'],['reviews','reports','Report statuses'],
];
function ChartData({ type, items, range }) {
  const r = useRemote(adminUrl('analytics/' + type, range));
  return <><Status loading={r.loading} error={r.error} onRetry={r.reload}/>
    {r.data && items.map(([,key,title]) => <AnalyticsChart key={key} title={title} data={r.data.series[key] || []}
      trend={['registrations','activity','completions'].includes(key)}/>)}</>;
}
export function AdminDashboardPage() {
  const [preset, setPreset] = useState('30'), [from, setFrom] = useState(''), [until, setUntil] = useState('');
  const [range, setRange] = useState({preset:'30'}), [error, setError] = useState('');
  const r = useRemote(adminUrl('dashboard', range));
  function apply(e) {
    e.preventDefault(); setError('');
    if (preset === 'custom' && (!from || !until || until <= from)) {setError('Choose a valid range with an exclusive end date.'); return;}
    setRange(preset === 'custom' ? {from, until} : {preset});
  }
  return <>
    <PageHeader title="Admin overview" description="Platform activity and current account totals."/>
    <form onSubmit={apply} className="ui-card mb-5 flex flex-wrap items-end gap-3">
      <label className="text-sm font-medium">Date range<Select value={preset} onChange={e => setPreset(e.target.value)}>
        <option value="7">Last 7 days</option><option value="30">Last 30 days</option><option value="90">Last 90 days</option>
        <option value="custom">Custom range</option></Select></label>
      {preset === 'custom' && <><label className="text-sm font-medium">From (UTC)<Input type="date" required value={from} onChange={e => setFrom(e.target.value)}/></label>
        <label className="text-sm font-medium">Until (exclusive)<Input type="date" required value={until} onChange={e => setUntil(e.target.value)}/></label></>}
      <Button type="submit">Apply range</Button>{error && <p role="alert" className="text-danger">{error}</p>}
    </form>
    <Status loading={r.loading} error={r.error} onRetry={r.reload}/>
    {r.data && <><p className="mb-3 text-sm text-muted">UTC · {r.data.from} to {r.data.until} (exclusive). Account and catalog totals reflect current records.</p>
      <div className="grid grid-cols-2 gap-3 md:grid-cols-3 xl:grid-cols-6">{counts.map(([key,title]) =>
        <StatisticsCard key={key} title={title} value={r.data.counts[key]}/>)}</div></>}
    <h2 className="mb-4 mt-8 text-xl font-bold">Platform analytics</h2>
    <div className="grid gap-4 xl:grid-cols-2">{['registrations','exchanges','sessions','skills','reviews'].map(type =>
      <ChartData key={type} type={type} range={range} items={charts.filter(c => c[0] === type)}/>)}</div>
  </>;
}

