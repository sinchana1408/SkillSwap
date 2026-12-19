import React from 'react';
import { useAuth } from '../auth/AuthContext';
import { AppLink, Icon, PageHeader } from '../ui';
import { ThemeControl } from '../theme';

const sections = [
  ['/profile/edit','Profile settings','Update your display name, biography and learning preferences.','edit'],
  ['/availability','Weekly availability','Manage private recurring time intervals.','calendar'],
  ['/settings/password','Change password','Update your password and revoke existing sessions.','shield'],
  ['/notifications/preferences','Notification preferences','Choose which optional events appear in your inbox.','bell'],
  ['/settings/appearance','Appearance','Choose light, dark or system appearance.','sun'],
  ['/settings/blocked','Blocked users','Review and manage your blocks.','users'],
  ['/settings/privacy','Privacy and safety','Understand public profiles, blocking and confidential reports.','shield'],
];
export function SettingsHome() {
  const { user } = useAuth();
  return <div><PageHeader title="Settings" description="Manage your account and workspace preferences."/>
    <section className="ui-card mb-4"><h2 className="text-lg font-bold">Account</h2>
      <p className="mt-1 text-muted">Signed in as @{user?.username}</p></section>
    <div className="grid gap-3 md:grid-cols-2">{sections.map(([to,title,description,icon]) =>
      <AppLink key={to} to={to} className="ui-card flex gap-3 hover:border-link">
        <span className="grid h-10 w-10 shrink-0 place-items-center rounded-lg bg-tint text-link"><Icon name={icon}/></span>
        <div className="grow"><h2 className="font-bold">{title}</h2><p className="mt-1 text-sm text-muted">{description}</p></div>
        <Icon name="chevron" className="h-5 w-5 shrink-0 text-muted"/></AppLink>)}</div></div>;
}
export function AppearanceSettings() {
  return <section className="ui-card max-w-xl"><AppLink to="/settings" className="ui-link">← Settings</AppLink>
    <h1 className="ui-title mt-3">Appearance</h1><p className="my-3 text-muted">Choose a theme for this browser. System follows your device preference.</p><ThemeControl/></section>;
}
export function PrivacySettings() {
  return <section className="ui-card max-w-2xl"><AppLink to="/settings" className="ui-link">← Settings</AppLink>
    <h1 className="ui-title mt-3">Privacy and safety</h1>
    <div className="mt-4 space-y-4 text-muted">
      <p>Authenticated discovery shows limited profile information. Your email and detailed weekly schedule are excluded from public profiles.</p>
      <p>Blocking removes both accounts from each other’s discovery and prevents new interactions. Existing records remain available to participants.</p>
      <p>Confidential reports are available on profiles, published reviews and exchanges you participate in. Reporter identities are excluded from responses.</p>
      <p>This local prototype requires additional moderation, age-appropriate access controls and privacy safeguards before public deployment.</p>
      <AppLink to="/settings/blocked" className="ui-link">Manage blocked users</AppLink>
    </div></section>;
}
