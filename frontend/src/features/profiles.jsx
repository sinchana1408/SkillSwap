import React, { useState } from 'react';
import { useAuth } from '../auth/AuthContext';
import { api, announce } from '../api/client';
import { navigate } from '../navigation';
import { field, action, secondary, panel, modes, Link, Status, SkillList, useRemote, message } from './shared';
import { RatingSummaryPanel, PublicReviews, SafetyActions } from './reputation';
import { AppLink, Avatar, PageHeader, Progress } from '../ui';

export function MyProfile() {
  const { data, loading, error, reload } = useRemote('/users/me');
  const skills = useRemote('/users/me/skills');
  return <section><PageHeader title="My Profile" description="Your learning identity and activity.">
    <AppLink to="/profile/edit" className={action}>Edit profile</AppLink></PageHeader>
    <div className={panel}>
    <Status loading={loading} error={error}/>{data && <>
      <div className="flex items-center gap-4"><Avatar initials={data.avatarInitials} size="lg"/>
        <div><h2 className="text-xl">{data.displayName}</h2><p>@{data.username}</p></div></div>
      <p className="my-3">{data.bio || 'Add a biography to introduce yourself.'}</p>
      <p>Languages · {data.languages.join(', ') || 'Not set'}</p><p>Timezone · {data.timezone}</p>
      <p>Learning mode · {data.preferredLearningMode}</p>
      <p>Rating · {data.averageRating == null ? 'No reviews yet' : data.averageRating.toFixed(1)} ({data.totalReviewCount} reviews)</p>
      <p>Completed sessions · {data.completedSessionCount}</p>
      <div className="my-4 max-w-md"><Progress value={data.profileCompletionPercentage} label="Profile completion"/></div>
      <div className="flex flex-wrap gap-3"><Link to="/availability">Weekly availability</Link><Link to="/skills/teach">Teaching skills</Link>
        <Link to="/skills/learn">Learning skills</Link></div>
    </>}</div>
    <div className="mt-4 grid gap-4 md:grid-cols-2">{['TEACH','LEARN'].map(type => <section key={type} className={panel}>
      <h2 className="mb-3 font-bold">{type === 'TEACH' ? 'Teaching skills' : 'Learning skills'}</h2>
      <Status loading={skills.loading} error={skills.error} onRetry={skills.reload}/>
      {skills.data && <SkillList skills={skills.data.filter(s => s.type === type)}/>}
      <div className="mt-3"><Link to={type === 'TEACH' ? '/skills/teach' : '/skills/learn'}>Manage skills</Link></div>
    </section>)}</div>
    {data && <RatingSummaryPanel userId={data.id}/>}
  </section>;
}
export function EditProfile() {
  const auth = useAuth(), { data, loading, error } = useRemote('/users/me');
  const [failure, setFailure] = useState(''), [busy, setBusy] = useState(false);
  async function save(e) {
    e.preventDefault(); setBusy(true); setFailure('');
    const f = Object.fromEntries(new FormData(e.currentTarget));
    try {
      await auth.updateProfile({ displayName: f.displayName, username: f.username, bio: f.bio,
        timezone: f.timezone, languages: f.languages.split(',').map(s => s.trim()).filter(Boolean), preferredLearningMode: f.preferredLearningMode });
      announce('Profile saved.'); navigate('/profile');
    } catch (err) { setFailure(message(err)); } finally { setBusy(false); }
  }
  return <section className={panel}><h1 className="mb-4 text-2xl font-bold">Edit Profile</h1>
    <Status loading={loading} error={error}/>{data && <form className="space-y-3" onSubmit={save}>
      <label>Display name<input name="displayName" className={field} required maxLength={100} defaultValue={data.displayName}/></label>
      <label>Username<input name="username" className={field} required pattern="[A-Za-z0-9_]{3,32}" defaultValue={data.username}/></label>
      <label>Biography<textarea name="bio" className={field} maxLength={1000} defaultValue={data.bio || ''}/></label>
      <label>Languages (language tags separated by commas)<input name="languages" className={field} defaultValue={data.languages.join(', ')}/></label>
      <label>Timezone<input name="timezone" className={field} required maxLength={64} defaultValue={data.timezone}/></label>
      <label>Preferred learning mode<select name="preferredLearningMode" className={field} defaultValue={data.preferredLearningMode}>
        {modes.map(m => <option key={m}>{m}</option>)}</select></label>
      <p className="text-sm text-slate-400">Your avatar uses initials from your display name.</p>
      {failure && <p role="alert" className="text-red-300">{failure}</p>}
      <button className={action} disabled={busy}>Save profile</button> <button type="button" className={secondary} onClick={() => navigate('/profile')}>Cancel</button>
    </form>}</section>;
}
export function PublicProfile({ id }) {
  const { user } = useAuth();
  const { data, loading, error } = useRemote('/users/' + id);
  return <section className={panel}><Status loading={loading} error={error}/>{data && <>
    <div className="flex items-center gap-4"><Avatar initials={data.avatarInitials} size="lg"/>
      <div><h1 className="text-2xl font-bold">{data.displayName}</h1><p>@{data.username}</p></div></div>
    <p className="my-3">{data.bio || 'No biography provided.'}</p>
    <p>Languages · {data.languages.join(', ') || 'Not specified'}</p><p>Mode · {data.preferredLearningMode}</p>
    <p>Rating · {data.averageRating == null ? 'No reviews yet' : data.averageRating.toFixed(1)} ({data.totalReviewCount} reviews)</p>
    <p>Completed sessions · {data.completedSessionCount}</p>
    <h2 className="mb-2 mt-4 font-semibold">Teaching skills</h2><SkillList skills={data.teachingSkills}/>
    <h2 className="mb-2 mt-4 font-semibold">Learning skills</h2><SkillList skills={data.learningSkills}/>
    <RatingSummaryPanel userId={id}/><PublicReviews userId={id}/>{String(user?.id) !== String(id) && <SafetyActions userId={id}/>}
  </>}</section>;
}
