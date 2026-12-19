import React, { useState } from 'react';
import { useAuth } from '../auth/AuthContext';
import { navigate } from '../navigation';
import { AppLink, Brand, Icon, Input } from '../ui';
import { ThemeControl } from '../theme';
import { message } from '../features/shared';
import { passwordChecks as checks } from '../passwordPolicy';
export function PasswordField({ label, name, autoComplete, onChange, value }) {
  const [visible,setVisible] = useState(false);
  return <div><label className="block font-medium" htmlFor={name}>{label}</label>
    <div className="relative"><Input id={name} name={name} type={visible ? 'text' : 'password'} autoComplete={autoComplete}
      required maxLength={72} value={value} onChange={onChange} className="pr-20"/>
      <button className="absolute right-2 top-1/2 -translate-y-1/2 rounded px-2 py-2 text-sm font-semibold text-link"
        type="button" aria-label={(visible ? 'Hide ' : 'Show ') + label.toLowerCase()} aria-pressed={visible}
        onClick={() => setVisible(!visible)}>{visible ? 'Hide' : 'Show'}</button></div></div>;
}
function Requirements({ password }) {
  return <ul className="grid gap-1 text-sm text-muted sm:grid-cols-2" aria-label="Password requirements">
    {checks(password).map(([label,ok]) => <li key={label} className={ok ? 'text-success' : ''}>
      <span aria-hidden="true">{ok ? '✓' : '○'}</span> {label}<span className="sr-only">{ok ? ' met' : ' required'}</span>
    </li>)}</ul>;
}
export function AuthPage({ register = false }) {
  const auth = useAuth(), [password,setPassword] = useState(''), [confirm,setConfirm] = useState('');
  const [error,setError] = useState(''), [busy,setBusy] = useState(false);
  async function submit(e) {
    e.preventDefault(); setError('');
    if (register && (!checks(password).every(([,ok]) => ok) || password !== confirm)) {
      setError(password !== confirm ? 'Passwords must match.' : 'Complete the password requirements.'); return;
    }
    const data = Object.fromEntries(new FormData(e.currentTarget)); setBusy(true);
    try {
      if (register) { await auth.register(data); navigate('/login?created=1'); }
      else { await auth.login(data); navigate('/dashboard'); }
    } catch (err) { setError(!register && err.response?.status === 401 ? 'Email or password is incorrect.' : message(err)); }
    finally { setBusy(false); }
  }
  return <div className="min-h-screen bg-canvas">
    <header className="mx-auto flex max-w-7xl items-center justify-between gap-2 px-4 py-4 md:px-8"><Brand/><ThemeControl/></header>
    <main className="mx-auto max-w-lg px-4 py-8 sm:py-14">
      <AppLink to="/" className="ui-link mb-5 inline-flex items-center gap-1">← Back to home</AppLink>
      <section className="ui-card p-5 sm:p-8">
        <p className="text-sm font-semibold text-link">SkillSwap account</p>
        <h1 className="ui-title mt-1">{register ? 'Create an account' : 'Sign in'}</h1>
        <p className="mt-2 text-muted">{register ? 'Set up your account to exchange skills.' : 'Continue to your learning workspace.'}</p>
        {!register && new URLSearchParams(window.location.search).has('created') &&
          <p role="status" className="mt-3 text-success">Account created. You can sign in now.</p>}
        <form className="mt-6 space-y-4" onSubmit={submit}>
          {register && <>
            <label className="block font-medium">Full name<Input name="fullName" autoComplete="name" required maxLength={100}/></label>
            <label className="block font-medium">Username<Input name="username" autoComplete="username" required pattern="[A-Za-z0-9_]{3,32}" maxLength={32}/>
              <span className="text-xs text-muted">3–32 letters, digits or underscores.</span></label></>}
          <label className="block font-medium">Email<Input name="email" type="email" autoComplete="email" required maxLength={254}/></label>
          <PasswordField label="Password" name="password" autoComplete={register ? 'new-password' : 'current-password'}
            value={password} onChange={e => setPassword(e.target.value)}/>
          {register && <><Requirements password={password}/>
            <PasswordField label="Confirm password" name="confirmPassword" autoComplete="new-password" value={confirm}
              onChange={e => setConfirm(e.target.value)}/>
            {confirm && confirm !== password && <p className="text-sm text-danger">Passwords must match.</p>}</>}
          {error && <p role="alert" className="rounded-lg bg-danger/10 p-3 text-danger">{error}</p>}
          <button className="ui-button w-full" disabled={busy}>{busy ? 'Please wait…' : register ? 'Register' : 'Sign in'}</button>
        </form>
        <p className="mt-5 text-sm text-muted">{register ? 'Already have an account? ' : 'New to SkillSwap? '}
          <AppLink className="ui-link" to={register ? '/login' : '/register'}>{register ? 'Sign in' : 'Create an account'}</AppLink></p>
      </section>
    </main>
  </div>;
}
export function PasswordSettings() {
  const auth = useAuth(), [password,setPassword] = useState(''), [confirm,setConfirm] = useState('');
  const [error,setError] = useState(''), [busy,setBusy] = useState(false);
  async function submit(e) {
    e.preventDefault(); setError('');
    if (!checks(password).every(([,ok]) => ok) || password !== confirm) {
      setError(password !== confirm ? 'Passwords must match.' : 'Complete the password requirements.'); return;
    }
    const data = Object.fromEntries(new FormData(e.currentTarget)); setBusy(true);
    try { await auth.changePassword(data); navigate('/login'); } catch (err) { setError(message(err)); } finally { setBusy(false); }
  }
  return <section className="ui-card max-w-xl"><AppLink to="/settings" className="ui-link">← Settings</AppLink>
    <h1 className="ui-title mt-3">Change password</h1><p className="mt-1 text-muted">Changing your password signs out existing sessions.</p>
    <form onSubmit={submit} className="mt-5 space-y-4">
      <PasswordField label="Current password" name="currentPassword" autoComplete="current-password"/>
      <PasswordField label="New password" name="newPassword" autoComplete="new-password" value={password} onChange={e => setPassword(e.target.value)}/>
      <Requirements password={password}/>
      <PasswordField label="Confirm password" name="confirmPassword" autoComplete="new-password" value={confirm} onChange={e => setConfirm(e.target.value)}/>
      {error && <p role="alert" className="text-danger">{error}</p>}<button className="ui-button" disabled={busy}>Change password</button>
    </form></section>;
}
