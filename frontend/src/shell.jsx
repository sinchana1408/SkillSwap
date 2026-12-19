import React, { lazy, Suspense, useCallback, useEffect, useRef, useState } from 'react';
import { useAuth } from './auth/AuthContext';
import { navigate } from './navigation';
import { AppLink, Avatar, Brand, Icon, Modal, Skeleton, Toast } from './ui';
import { ThemeControl } from './theme';
import { message } from './features/shared';
import { navigationEntries as entries, activeEntry } from './routes';
import { isAdmin } from './admin/access';

const Bell = lazy(() => import('./features/notifications').then(m => ({ default: m.NotificationBell })));
function Navigation({ path, onNavigate }) {
  const active = activeEntry(path);
  const { user } = useAuth();
  return <nav aria-label="Application navigation" className="space-y-1">
    {entries.map(([to,label,icon]) => <AppLink key={to} to={to} className="ui-nav"
      aria-current={active === to ? 'page' : undefined} onClick={onNavigate}><Icon name={icon}/>{label}</AppLink>)}
    {isAdmin(user) && <AppLink to="/admin" className="ui-nav !text-ink" onClick={onNavigate}><Icon name="shield"/>Administration</AppLink>}
  </nav>;
}
export function AppShell({ path, children }) {
  const auth = useAuth(), [menu, setMenu] = useState(false), [error, setError] = useState(''), [busy, setBusy] = useState(false);
  const [toast, setToast] = useState('');
  const dismissToast = useCallback(() => setToast(''), []);
  useEffect(() => {
    const show = e => setToast(e.detail);
    window.addEventListener('skillswap:toast', show);
    return () => window.removeEventListener('skillswap:toast', show);
  }, []);
  const main = useRef(null), previous = useRef(path), profileMenu = useRef(null);
  const initials = auth.user?.avatarInitials || auth.user?.fullName?.split(/\s+/).slice(0,2).map(n => n[0]).join('').toUpperCase() || 'SS';
  const active = entries.find(([p]) => p === activeEntry(path));
  useEffect(() => {
    if (previous.current !== path) {
      setMenu(false); if (profileMenu.current) profileMenu.current.open = false;
      window.scrollTo(0, 0); main.current?.focus({preventScroll:true}); previous.current = path;
    }
  }, [path]);
  async function logout() {
    setBusy(true); setError('');
    try { await auth.logout(); navigate('/login'); }
    catch (e) { setError(message(e)); } finally { setBusy(false); }
  }
  return <div className="min-h-screen bg-canvas text-ink">
    <a href="#main-content" className="skip-link ui-button">Skip to content</a>
    <div className="lg:grid lg:grid-cols-[250px_minmax(0,1fr)]">
      <aside className="sticky top-0 hidden h-screen overflow-y-auto border-r border-line bg-surface px-4 py-5 lg:block">
        <div className="mb-7 px-2"><Brand to="/dashboard"/><p className="mt-2 text-xs text-muted">Learn together. Grow together.</p></div>
        <p className="mb-2 px-3 text-xs font-semibold uppercase tracking-widest text-muted">Workspace</p>
        <Navigation path={path}/>
      </aside>
      <div className="min-w-0">
        <header className="sticky top-0 z-20 flex min-h-16 flex-wrap items-center justify-between gap-2 border-b border-line bg-surface px-4 py-2 md:px-6">
          <div className="flex min-w-0 items-center gap-2">
            <button className="ui-secondary !px-2 lg:hidden" aria-label="Open navigation menu" aria-expanded={menu} onClick={() => setMenu(true)}><Icon name="menu"/></button>
            <span className="hidden min-[360px]:inline lg:hidden"><Brand compact to="/dashboard"/></span>
            <span className="hidden truncate font-semibold sm:block">{active?.[1] || 'SkillSwap'}</span>
          </div>
          <div className="flex items-center gap-2">
            <ThemeControl/>
            <Suspense fallback={null}><Bell/></Suspense>
            <details ref={profileMenu} className="relative">
              <summary className="flex min-h-11 list-none items-center gap-1 rounded-lg border border-line px-1.5" aria-label={'Profile menu ' + initials}>
                <Avatar initials={initials}/>
                <Icon name="down" className="hidden h-4 w-4 sm:block"/>
              </summary>
              <div className="absolute right-0 z-30 mt-2 w-48 rounded-lg border border-line bg-surface p-2 shadow-float">
                <AppLink className="ui-nav" to="/profile">My profile</AppLink><AppLink className="ui-nav" to="/settings">Settings</AppLink>
                <button className="ui-nav w-full" disabled={busy} onClick={logout}><Icon name="logout"/>Log out</button>
              </div>
            </details>
          </div>
        </header>
        {error && <p role="alert" className="px-4 py-2 text-danger">{error}</p>}
        <main id="main-content" ref={main} tabIndex={-1} className="app-content mx-auto max-w-[1600px] outline-none">
          <Suspense fallback={<Skeleton/>}>{children}</Suspense>
        </main>
      </div>
    </div>
    {menu && <Modal title="Navigation" onClose={() => setMenu(false)}>
      <div className="max-h-[65dvh] overflow-y-auto"><Navigation path={path} onNavigate={() => setMenu(false)}/></div>
    </Modal>}
    <Toast text={toast} onDismiss={dismissToast}/>
  </div>;
}
