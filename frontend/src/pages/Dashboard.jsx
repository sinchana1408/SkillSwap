import React from 'react';
import { useAuth } from '../auth/AuthContext';
import { AppLink, Avatar, Badge, EmptyState, Icon, Progress } from '../ui';
import { Status, useRemote } from '../features/shared';

function Stat({ label, value, icon, to }) {
  return <AppLink to={to} className="ui-card flex flex-col items-start gap-2 p-3 transition-colors hover:border-link sm:flex-row sm:items-center sm:gap-3 sm:p-5">
    <span className="grid h-9 w-9 shrink-0 place-items-center rounded-xl bg-tint text-link sm:h-11 sm:w-11"><Icon name={icon}/></span>
    <span className="min-w-0"><span className="block text-2xl font-bold">{value ?? '—'}</span>
      <span className="block text-sm text-muted">{label}</span></span></AppLink>;
}
function Panel({ title, to, link, remote, children }) {
  return <section className="ui-card"><div className="mb-4 flex flex-wrap items-center justify-between gap-2">
    <h2 className="text-lg font-bold">{title}</h2>{to && <AppLink to={to} className="ui-link text-sm">{link}</AppLink>}</div>
    <Status loading={remote.loading} error={remote.error} onRetry={remote.reload}/>
    {!remote.loading && !remote.error && remote.data && children(remote.data)}
  </section>;
}
export default function Dashboard() {
  const { user } = useAuth();
  const profile = useRemote('/users/me'), skills = useRemote('/users/me/skills');
  const exchanges = useRemote('/exchanges/statistics'), sessions = useRemote('/sessions/statistics');
  const matches = useRemote('/matches?size=3'), notices = useRemote('/notifications?size=4');
  const awaiting = useRemote('/reviews/eligible-sessions?size=1');
  const counts = skills.data ? ['TEACH','LEARN'].map(t => skills.data.filter(s => s.type === t).length) : [];
  return <div className="space-y-6">
    <section className="hero-pattern overflow-hidden rounded-2xl border border-line bg-tint p-5 sm:p-8">
      <p className="text-sm font-semibold text-link">Your workspace</p>
      <h1 className="mt-1 text-3xl font-bold tracking-tight md:text-4xl">Welcome, {profile.data?.displayName || user?.fullName || user?.username}</h1>
      <p className="mt-2 max-w-xl text-muted">Manage your skills, discover complementary learners and organize your next session.</p>
      <div className="mt-5 flex flex-wrap gap-2"><AppLink className="ui-button" to="/matches"><Icon name="sparkles"/>Explore matches</AppLink>
        <AppLink className="ui-secondary" to="/skills/teach">Manage skills</AppLink></div>
    </section>
    <Status loading={skills.loading || exchanges.loading || sessions.loading}
      error={skills.error || exchanges.error || sessions.error} onRetry={() => {skills.reload();exchanges.reload();sessions.reload();}}/>
    <div className="grid gap-3 min-[360px]:grid-cols-2 xl:grid-cols-3 2xl:grid-cols-6">
      <Stat label="Teaching skills" value={counts[0]} icon="book" to="/skills/teach"/>
      <Stat label="Learning skills" value={counts[1]} icon="target" to="/skills/learn"/>
      <Stat label="Active exchanges" value={exchanges.data?.active} icon="requests" to="/exchanges/active"/>
      <Stat label="Upcoming sessions" value={sessions.data?.upcomingConfirmed} icon="calendar" to="/sessions/upcoming"/>
      <Stat label="Completed sessions" value={sessions.data?.completed} icon="check" to="/sessions/history"/>
      <Stat label="Average rating" value={profile.data ? (profile.data.averageRating == null ? 'Unrated' : profile.data.averageRating.toFixed(1)) : null}
        icon="star" to="/reviews/received"/>
    </div>
    <div className="grid items-start gap-4 xl:grid-cols-2">
      <Panel title="Recommended matches" to="/matches" link="View all" remote={matches}>{data => data.content.length ?
        <ul className="space-y-3">{data.content.map(m => <li key={m.userId} className="flex items-center gap-3">
          <Avatar initials={m.avatarInitials}/><div className="min-w-0 grow"><p className="font-semibold">{m.displayName}</p>
            <p className="text-sm text-muted">{m.matchType === 'MUTUAL_MATCH' ? 'Mutual match' : 'One-way match'}</p></div>
          <Badge>{Number(m.score).toFixed(1)}%</Badge></li>)}</ul> :
        <EmptyState title="No matches yet">Add teaching and learning skills to explore recommendations.</EmptyState>}</Panel>
      <Panel title="Next learning session" to="/sessions/calendar" link="Open calendar" remote={sessions}>{data => data.next ?
        <div><AppLink to={'/sessions/' + data.next.id} className="ui-link">{data.next.title || 'Learning session'}</AppLink>
          <p className="mt-1 text-sm text-muted">{new Date(data.next.startsAt).toLocaleString()} · {data.next.timezone}</p></div> :
        <EmptyState title="No upcoming sessions">Accepted exchanges can be used to propose a session.</EmptyState>}</Panel>
      <Panel title="Recent exchange activity" to="/exchanges" link="Manage exchanges" remote={exchanges}>{data => data.recent.length ?
        <ul className="space-y-2">{data.recent.map(x => <li key={x.id} className="flex flex-wrap items-center gap-2">
          <AppLink className="ui-link" to={'/exchanges/' + x.id}>{x.sender.displayName} · {x.receiver.displayName}</AppLink><Badge>{x.status}</Badge></li>)}</ul> :
        <EmptyState title="No exchange activity">Your requests will appear here.</EmptyState>}</Panel>
      <Panel title="Recent notifications" to="/notifications" link="Open inbox" remote={notices}>{data => data.content.length ?
        <ul className="space-y-2">{data.content.map(n => <li key={n.id} className="text-sm">{n.message}</li>)}</ul> :
        <EmptyState title="No notifications">Updates will appear here when activity occurs.</EmptyState>}</Panel>
      <Panel title="Profile completion" to="/profile" link="View profile" remote={profile}>{data =>
        <Progress value={data.profileCompletionPercentage} label="Profile completion"/>}</Panel>
      <Panel title="Sessions awaiting review" to="/reviews" link="Review sessions" remote={awaiting}>{data =>
        data.totalElements ? <p>{data.totalElements} completed session{data.totalElements === 1 ? '' : 's'} awaiting your review.</p> :
        <EmptyState title="Nothing to review">Eligible completed sessions will appear here.</EmptyState>}</Panel>
    </div>
  </div>;
}
