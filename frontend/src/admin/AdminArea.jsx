import React, { useEffect, useState } from 'react';
import { useAuth } from '../auth/AuthContext';
import { navigate } from '../navigation';
import { adminUrl } from '../api/admin';
import { useRemote, message } from '../features/shared';
import { AppLink, Avatar, Brand, Icon, Modal, ErrorState } from '../ui';
import { ThemeControl } from '../theme';
import { adminEntries, adminActive, isAdmin } from './access';
import { AdminDashboardPage, AdminUsersPage, AdminUserDetailsPage, AdminCategoriesPage, AdminSkillsPage,
  AdminExchangesPage, AdminSessionsPage, AdminReviewsPage, AdminReportsPage, AdminReportDetailsPage,
  AdminAnnouncementsPage, AdminAuditLogsPage, AdminSettingsPage } from './pages';

function Navigation({ path, close }) {
  return <nav aria-label="Administrative navigation" className="space-y-1">{adminEntries.map(([entry, title, icon]) =>
    <AppLink key={entry} to={'/admin' + (entry ? '/' + entry : '')} className="ui-nav !text-ink"
      aria-current={adminActive(path, entry) ? 'page' : undefined} onClick={close}><Icon name={icon}/>{title}</AppLink>)}</nav>;
}
function Layout({ path, children }) {
  const auth = useAuth(), [menu, setMenu] = useState(false), [error, setError] = useState(''), [busy, setBusy] = useState(false);
  const initials = auth.user?.fullName?.split(/\s+/).slice(0,2).map(n => n[0]).join('').toUpperCase() || 'SS';
  const dashboard = useRemote(adminUrl('dashboard', {preset: '30'}));
  const title = adminEntries.find(([entry]) => adminActive(path, entry))?.[1] || 'Administration';
  useEffect(() => { window.scrollTo({top: 0, behavior: 'instant'}); }, [path]);
  async function logout() {
    setBusy(true); setError('');
    try { await auth.logout(); navigate('/login'); } catch (e) {setError(message(e));} finally {setBusy(false);}
  }
  return <div className="min-h-screen bg-canvas text-ink">
    <a href="#admin-content" className="skip-link ui-button">Skip to content</a>
    <div className="lg:grid lg:grid-cols-[250px_minmax(0,1fr)]">
      <aside className="sticky top-0 hidden h-screen overflow-y-auto border-r border-line bg-surface px-4 py-5 lg:block">
        <Brand to="/admin"/><p className="mb-4 mt-5 px-3 text-xs font-semibold uppercase tracking-widest text-muted">Administration</p>
        <Navigation path={path}/><AppLink to="/dashboard" className="ui-nav !text-ink mt-4"><Icon name="arrow"/>User workspace</AppLink>
      </aside>
      <div className="min-w-0">
        <header className="sticky top-0 z-20 flex min-h-16 flex-wrap items-center justify-between gap-2 border-b border-line bg-surface px-4 py-2 md:px-6">
          <div className="flex items-center gap-2"><button className="ui-secondary !px-2 lg:hidden" aria-label="Open admin navigation" onClick={() => setMenu(true)}><Icon name="menu"/></button>
            <span className="font-semibold">{title}</span><span className="hidden rounded-full bg-tint px-2 py-1 text-xs font-semibold text-link sm:inline">Admin</span></div>
          <div className="flex flex-wrap items-center gap-2"><AppLink to="/admin/reports" className="ui-secondary !px-2">
            <Icon name="shield"/><span className="sr-only">Pending reports </span>{dashboard.data?.counts?.pendingReports ?? '—'}</AppLink><ThemeControl/>
            <details className="relative"><summary aria-label={'Account menu ' + initials} className="list-none rounded-lg border border-line p-1">
              <Avatar initials={initials}/></summary>
              <div className="absolute right-0 z-30 mt-2 w-48 rounded-lg border border-line bg-surface p-2 shadow-float">
                <AppLink to="/profile" className="ui-nav !text-ink">My profile</AppLink><AppLink to="/dashboard" className="ui-nav !text-ink">User workspace</AppLink>
                <button disabled={busy} onClick={logout} className="ui-nav !text-ink w-full"><Icon name="logout"/>Log out</button>
              </div></details></div>
        </header>
        {error && <ErrorState>{error}</ErrorState>}
        <main id="admin-content" className="app-content mx-auto max-w-[1600px] outline-none">{children}</main>
      </div>
    </div>
    {menu && <Modal title="Administrative navigation" onClose={() => setMenu(false)}>
      <Navigation path={path} close={() => setMenu(false)}/><AppLink to="/dashboard" className="ui-nav !text-ink" onClick={() => setMenu(false)}>User workspace</AppLink>
    </Modal>}
  </div>;
}
export function AdminArea({ path }) {
  const { user } = useAuth();
  if (!isAdmin(user)) return <main className="app-content"><ErrorState>Administrator access is required.</ErrorState>
    <AppLink to="/dashboard" className="ui-link">Return to dashboard</AppLink></main>;
  const pages = {
    '/admin': <AdminDashboardPage/>, '/admin/users': <AdminUsersPage/>, '/admin/categories': <AdminCategoriesPage/>,
    '/admin/skills': <AdminSkillsPage/>, '/admin/exchanges': <AdminExchangesPage/>, '/admin/sessions': <AdminSessionsPage/>,
    '/admin/reviews': <AdminReviewsPage/>, '/admin/reports': <AdminReportsPage/>, '/admin/announcements': <AdminAnnouncementsPage/>,
    '/admin/audit-logs': <AdminAuditLogsPage/>, '/admin/settings': <AdminSettingsPage/>,
  };
  let page = pages[path];
  if (/^\/admin\/users\/\d+$/.test(path)) page = <AdminUserDetailsPage key={path} id={path.split('/').at(-1)}/>;
  if (/^\/admin\/reports\/\d+$/.test(path)) page = <AdminReportDetailsPage key={path} id={path.split('/').at(-1)}/>;
  if (!page) page = <ErrorState>Administrative page not found.</ErrorState>;
  return <Layout path={path}>{page}</Layout>;
}

