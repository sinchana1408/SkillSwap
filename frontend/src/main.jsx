import React, { lazy, Suspense, useEffect } from 'react';
import { createRoot } from 'react-dom/client';
import { AuthProvider, useAuth } from './auth/AuthContext';
import { ProtectedRoute } from './auth/ProtectedRoute';
import { usePath } from './navigation';
import { ThemeProvider } from './theme';
import { AppShell } from './shell';
import { AppLink, Brand, Skeleton } from './ui';
import './styles.css';

const named = (load, name) => lazy(() => load().then(m => ({ default: m[name] })));
const Landing = lazy(() => import('./pages/Landing'));
const AuthPage = named(() => import('./pages/Authentication'), 'AuthPage');
const PasswordSettings = named(() => import('./pages/Authentication'), 'PasswordSettings');
const Dashboard = lazy(() => import('./pages/Dashboard'));
const Settings = named(() => import('./pages/Settings'), 'SettingsHome');
const Appearance = named(() => import('./pages/Settings'), 'AppearanceSettings');
const Privacy = named(() => import('./pages/Settings'), 'PrivacySettings');
const Profile = named(() => import('./features/profiles'), 'MyProfile');
const EditProfile = named(() => import('./features/profiles'), 'EditProfile');
const PublicProfile = named(() => import('./features/profiles'), 'PublicProfile');
const MySkills = named(() => import('./features/skills'), 'MySkills');
const ExploreSkills = named(() => import('./features/skills'), 'ExploreSkills');
const Discovery = named(() => import('./features/discovery'), 'Discovery');
const Matches = named(() => import('./features/matches'), 'RecommendedMatches');
const Availability = named(() => import('./features/availability'), 'Availability');
const Reviews = named(() => import('./features/reputation'), 'MyReviews');
const Blocked = named(() => import('./features/reputation'), 'BlockedUsers');
const Notifications = named(() => import('./features/notifications'), 'NotificationsPage');
const Preferences = named(() => import('./features/notifications'), 'NotificationPreferences');
const Exchanges = named(() => import('./features/exchanges'), 'ExchangeRequests');
const ExchangeDetails = named(() => import('./features/exchanges'), 'ExchangeDetails');
const Sessions = named(() => import('./features/sessions'), 'SessionList');
const Calendar = named(() => import('./features/sessions'), 'SessionCalendar');
const SessionDetails = named(() => import('./features/sessions'), 'SessionDetails');
const AdminArea = named(() => import('./admin/AdminArea'), 'AdminArea');

function NotFound() {
  return <section className="ui-card mx-auto max-w-xl text-center"><p className="text-sm font-bold text-link">Error 404</p>
    <h1 className="ui-title mt-2">Page not found</h1><p className="my-4 text-muted">This page does not exist or has moved.</p>
    <AppLink className="ui-button" to="/dashboard">Go to dashboard</AppLink> <AppLink className="ui-secondary" to="/">Home</AppLink></section>;
}
function workspace(path) {
  const pages = {
    '/dashboard': <Dashboard/>, '/profile': <Profile/>, '/profile/edit': <EditProfile/>,
    '/skills/teach': <MySkills key="teach" type="TEACH"/>, '/skills/learn': <MySkills key="learn" type="LEARN"/>,
    '/skills': <ExploreSkills/>, '/discover': <Discovery/>, '/matches': <Matches/>, '/availability': <Availability/>,
    '/reviews': <Reviews/>, '/reviews/received': <Reviews key="received" initialScope="received"/>,
    '/reviews/submitted': <Reviews key="submitted" initialScope="submitted"/>,
    '/notifications': <Notifications/>, '/notifications/preferences': <Preferences/>,
    '/settings': <Settings/>, '/settings/password': <PasswordSettings/>, '/settings/appearance': <Appearance/>,
    '/settings/privacy': <Privacy/>, '/settings/blocked': <Blocked/>, '/sessions/calendar': <Calendar/>,
  };
  if (pages[path]) return pages[path];
  if (['/sessions','/sessions/upcoming','/sessions/history'].includes(path))
    return <Sessions key={path} scope={path.slice('/sessions'.length)}/>;
  if (/^\/sessions\/\d+$/.test(path)) return <SessionDetails key={path} id={path.split('/')[2]}/>;
  if (['/exchanges','/exchanges/incoming','/exchanges/outgoing','/exchanges/active','/exchanges/history'].includes(path))
    return <Exchanges key={path} scope={path.slice('/exchanges'.length)}/>;
  if (/^\/exchanges\/\d+$/.test(path)) return <ExchangeDetails key={path} id={path.split('/')[2]}/>;
  if (/^\/users\/\d+$/.test(path)) return <PublicProfile key={path} id={path.split('/')[2]}/>;
  return null;
}
class ErrorBoundary extends React.Component {
  state = { failed: false };
  static getDerivedStateFromError() { return { failed: true }; }
  render() {
    if (this.state.failed) return <main className="ui-card m-4" role="alert"><h1 className="ui-title">Something went wrong</h1>
      <p className="my-3 text-muted">Reload the page to try again.</p><button className="ui-button" onClick={() => window.location.reload()}>Reload</button></main>;
    return this.props.children;
  }
}
function App() {
  const path = usePath(), { loading, user } = useAuth();
  useEffect(() => { document.title = 'SkillSwap · ' + (path === '/' ? 'Learn together' : path.split('/').filter(Boolean)[0].replace(/^./, c => c.toUpperCase())); }, [path]);
  const page = workspace(path);
  let view;
  if (loading) view = <div className="mx-auto max-w-lg p-6"><Skeleton/></div>;
  else if (path === '/') view = <Landing signedIn={!!user}/>;
  else if (path === '/login' || path === '/register') view = <AuthPage key={path} register={path === '/register'}/>;
  else if (path === '/admin' || path.startsWith('/admin/')) view = <ProtectedRoute><AdminArea path={path}/></ProtectedRoute>;
  else if (page) view = <ProtectedRoute><AppShell path={path}>{page}</AppShell></ProtectedRoute>;
  else view = user ? <AppShell path={path}><NotFound/></AppShell> : <div className="p-4"><Brand/><div className="mt-5"><NotFound/></div></div>;
  return <ErrorBoundary key={path}><Suspense fallback={<div className="p-6"><Skeleton/></div>}>{view}</Suspense></ErrorBoundary>;
}
createRoot(document.getElementById('root')).render(
  <React.StrictMode><ThemeProvider><AuthProvider><App/></AuthProvider></ThemeProvider></React.StrictMode>
);
