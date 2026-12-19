import React from 'react';
import { AppLink, Brand, Icon } from '../ui';
import { ThemeControl } from '../theme';

const features = [
  ['sparkles','Complementary matches','Explore explainable recommendations based on the skills you offer and want to learn.'],
  ['calendar','Learning sessions','Propose online sessions around shared availability and manage confirmations.'],
  ['star','Structured reviews','Share eligible session feedback and see published rating summaries.'],
  ['shield','Privacy controls','Manage blocks and confidential reports with clear interaction controls.'],
];
const categories = ['Programming','Web Development','Data Science and AI','Languages','Mathematics','Graphic Design'];
const questions = [
  ['How does SkillSwap work?','Add skills you can teach and skills you want to learn. Explore recommendations, send an exchange request and schedule a session when both participants agree.'],
  ['Does SkillSwap involve payments?','SkillSwap is designed for mutual knowledge exchange without monetary transactions.'],
  ['Who can see my information?','Authenticated discovery shows a limited public profile. Email addresses, private schedules and authentication information are excluded.'],
  ['How do I manage safety concerns?','You can block another account or submit a confidential structured report. This local prototype needs additional safeguards before public deployment.'],
];
function DemoIllustration() {
  return <div className="hero-pattern relative overflow-hidden rounded-[2rem] border border-line bg-tint p-4 sm:p-8">
    <div className="pointer-events-none absolute -right-20 -top-20 h-56 w-56 rounded-full bg-primary/10 blur-2xl"/>
    <div className="relative mx-auto max-w-md space-y-3">
      <p className="text-xs font-semibold uppercase tracking-widest text-link">Illustrative exchange</p>
      <div className="flex items-center gap-3 rounded-2xl border border-line bg-surface p-4 shadow-card">
        <span className="grid h-11 w-11 place-items-center rounded-xl bg-tint text-link"><Icon name="book"/></span>
        <div><p className="text-xs text-muted">Skill you offer</p><p className="font-semibold">Java</p></div>
      </div>
      <div className="flex items-center justify-center gap-2 text-link"><span className="h-px w-12 bg-line"/><Icon name="swap"/><span className="h-px w-12 bg-line"/></div>
      <div className="flex items-center gap-3 rounded-2xl border border-line bg-surface p-4 shadow-card">
        <span className="grid h-11 w-11 place-items-center rounded-xl bg-tint text-link"><Icon name="target"/></span>
        <div><p className="text-xs text-muted">Skill you learn</p><p className="font-semibold">Python</p></div>
      </div>
      <p className="flex items-center justify-center gap-2 pt-2 text-sm text-muted"><Icon name="calendar"/>Agree on a learning session</p>
    </div>
  </div>;
}
export default function Landing({ signedIn }) {
  const start = signedIn ? '/dashboard' : '/register';
  return <div className="min-h-screen bg-canvas text-ink">
    <a href="#landing-main" className="skip-link ui-button">Skip to content</a>
    <header className="border-b border-line bg-surface">
      <div className="mx-auto flex max-w-7xl flex-wrap items-center justify-between gap-3 px-4 py-4 md:px-8">
        <Brand/>
        <nav aria-label="Landing navigation" className="hidden items-center gap-6 text-sm font-medium text-muted md:flex">
          <a className="hover:text-link" href="#how-it-works">How it works</a><a className="hover:text-link" href="#features">Features</a>
          <a className="hover:text-link" href="#faq">FAQ</a>
        </nav>
        <div className="flex items-center gap-2"><ThemeControl/>
          <AppLink className="ui-secondary" to={signedIn ? '/dashboard' : '/login'}>{signedIn ? 'Dashboard' : 'Login'}</AppLink></div>
      </div>
    </header>
    <main id="landing-main">
      <section className="mx-auto grid max-w-7xl items-center gap-9 px-4 py-12 md:px-8 lg:grid-cols-2 lg:py-20">
        <div>
          <p className="mb-4 inline-flex items-center gap-2 rounded-full bg-tint px-3 py-1.5 text-sm font-semibold text-link"><Icon name="swap" className="h-4 w-4"/> Peer-to-peer learning</p>
          <h1 className="max-w-2xl text-4xl font-bold leading-[1.08] tracking-tight sm:text-5xl lg:text-6xl">Exchange Skills. <span className="text-link">Expand Your Potential.</span></h1>
          <p className="mt-5 max-w-xl text-lg leading-8 text-muted">Discover complementary skills, share your knowledge and organize structured learning experiences through SkillSwap.</p>
          <div className="mt-7 flex flex-wrap gap-3"><AppLink className="ui-button" to={start}>Get Started <Icon name="arrow"/></AppLink>
            {!signedIn && <AppLink className="ui-secondary" to="/login">Login</AppLink>}</div>
          <p className="mt-4 text-sm text-muted">Mutual knowledge exchange, without payments.</p>
        </div><DemoIllustration/>
      </section>
      <section id="how-it-works" className="border-y border-line bg-surface">
        <div className="mx-auto max-w-7xl px-4 py-12 md:px-8">
          <h2 className="ui-title">How SkillSwap Works</h2>
          <div className="mt-6 grid gap-4 md:grid-cols-3">
            {[['Build your profile','Add teaching and learning skills, and set your weekly availability.'],
              ['Discover a match','Explore complementary skills and understand each recommendation.'],
              ['Learn together','Agree on an exchange, schedule online sessions and review completed learning.']].map(([title,body],i) =>
              <article key={title} className="ui-card"><span className="text-sm font-bold text-link">0{i+1}</span>
                <h3 className="mt-2 text-lg font-bold">{title}</h3><p className="mt-2 text-muted">{body}</p></article>)}
          </div>
        </div>
      </section>
      <section id="features" className="mx-auto max-w-7xl px-4 py-12 md:px-8">
        <h2 className="ui-title">Tools for structured learning</h2>
        <div className="mt-6 grid gap-4 sm:grid-cols-2 lg:grid-cols-4">{features.map(([icon,title,body]) =>
          <article className="ui-card" key={title}><Icon name={icon} className="mb-3 h-6 w-6 text-link"/>
            <h3 className="font-bold">{title}</h3><p className="mt-2 text-sm leading-6 text-muted">{body}</p></article>)}</div>
        <h3 className="mt-8 text-lg font-bold">Explore skill categories</h3>
        <div className="mt-3 flex flex-wrap gap-2">{categories.map(c => <span key={c} className="rounded-full border border-line bg-surface px-3 py-1.5 text-sm">{c}</span>)}</div>
      </section>
      <section id="faq" className="border-t border-line bg-surface">
        <div className="mx-auto max-w-3xl px-4 py-12 md:px-8"><h2 className="ui-title">Frequently asked questions</h2>
          <div className="mt-5 space-y-3">{questions.map(([q,a]) => <details key={q} className="rounded-xl border border-line p-4">
            <summary className="font-semibold">{q}</summary><p className="mt-2 text-muted">{a}</p></details>)}</div></div>
      </section>
    </main>
    <footer className="border-t border-line bg-canvas"><div className="mx-auto flex max-w-7xl flex-wrap justify-between gap-4 px-4 py-7 md:px-8">
      <div><Brand/><p className="mt-2 text-sm text-muted">Learn together. Grow together.</p></div>
      <p className="max-w-md text-sm text-muted">Privacy and safety matter. Public deployment requires additional moderation, age-appropriate access controls and privacy safeguards.</p>
    </div></footer>
  </div>;
}
