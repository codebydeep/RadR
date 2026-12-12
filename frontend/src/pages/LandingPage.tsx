import { Radar, Bell, Bookmark, CalendarClock, Check, BriefcaseBusiness, Search, LayoutDashboard, Building2, ListChecks, ShieldCheck } from 'lucide-react'

export function LandingPage({ onNavigate }: { onNavigate: (route: 'login' | 'register') => void }) {
  return <div className="landing">
    <a className="landing-skip" href="#main">Skip to content</a>
    <header className="landing-nav landing-container">
      <a href="/" className="landing-brand" aria-label="RadR home"><span className="brand-icon"><Radar size={23} /></span>RadR<span className="landing-brand-dot">.</span></a>
      <nav aria-label="Main navigation"><a href="#features">Why RadR</a><a href="#how-it-works">How it works</a></nav>
      <div className="landing-nav-actions"><button className="landing-login" onClick={() => onNavigate('login')}>Log in</button><button className="landing-button landing-button-small" onClick={() => onNavigate('register')}>Create account</button></div>
    </header>
    <main id="main">
      <section className="landing-hero landing-container" aria-labelledby="hero-title">
        <div className="landing-hero-copy">
          <p className="landing-kicker"><Radar size={16} />Your next move, on your radar</p>
          <h1 id="hero-title">Less searching.<br />More <span>possibility.</span></h1>
          <p className="landing-lead">Your job hunt has enough moving parts. Keep companies, opportunities, applications, and deadlines together in one calm workspace.</p>
          <div className="landing-hero-actions"><button className="landing-button" onClick={() => onNavigate('register')}>Start tracking your next move</button><a className="landing-secondary" href="#how-it-works">See how it works</a></div>
          <p className="landing-reassurance"><ShieldCheck size={16} />A personal workspace. No profile setup required.</p>
          <div className="landing-hero-facts"><div><strong>One link</strong><span>to watch a company</span></div><div><strong>Every 6 hours</strong><span>checks for new openings</span></div><div><strong>One place</strong><span>for your next chapter</span></div></div>
        </div>
        <div className="landing-preview-wrap">
          <div className="landing-preview" aria-label="Illustrative RadR workspace preview">
            <div className="landing-preview-bar"><span className="landing-window-dots"><i /><i /><i /></span><span>YOUR CAREER WORKSPACE</span><span className="landing-demo-label">Example</span></div>
            <div className="landing-preview-body">
              <aside aria-hidden="true"><span className="landing-mini-logo"><Radar size={21} /></span><LayoutDashboard size={18} /><BriefcaseBusiness size={18} /><span className="landing-mini-active"><Building2 size={18} /></span><CalendarClock size={18} /></aside>
              <div className="landing-preview-content"><div className="landing-preview-heading"><div><p>Your next chapter</p><h2>Looking ahead looks good.</h2></div><span className="landing-preview-avatar">YOU</span></div>
                <div className="landing-preview-stats"><div><span>Saved opportunities</span><strong>12</strong></div><div><span>Companies watched</span><strong>4</strong></div><div><span>Interviews</span><strong>2</strong></div></div>
                <div className="landing-preview-list-head"><strong>Your opportunities</strong><Search size={16} /></div>
                {[
                  { company: 'Acme Studio', role: 'Product Designer', location: 'Remote', status: 'Interview', letter: 'A', color: 'violet' },
                  { company: 'Northstar', role: 'Software Engineer', location: 'Bengaluru', status: 'Applied', letter: 'N', color: 'blue' },
                  { company: 'Orbit Labs', role: 'Frontend Developer', location: 'Hybrid', status: 'Saved', letter: 'O', color: 'green' },
                ].map(job => <div className="landing-preview-job" key={job.company}><span className={`landing-company-mark ${job.color}`}>{job.letter}</span><div><strong>{job.role}</strong><span>{job.company} · {job.location}</span></div><span className={`landing-preview-status ${job.color}`}>{job.status}</span></div>)}
                <div className="landing-preview-reminder"><CalendarClock size={18} /><div><strong>A little heads-up goes a long way.</strong><span>Keep verified deadlines and reminders in view.</span></div></div>
              </div>
            </div>
          </div>
          <div className="landing-alert"><span><Bell size={19} /></span><div><strong>A new opportunity, on your radar.</strong><p>Get email alerts when watched companies post new jobs.</p></div></div>
        </div>
      </section>
      <section className="landing-support landing-container" aria-label="Supported careers sources"><p>Follow the companies you care about.</p><div><span>Lever</span><span>Greenhouse</span><span>Ashby</span><span>Workday</span><span>Supported careers sites</span></div><small>Availability depends on each site's public listings and access restrictions.</small></section>
      <section id="features" className="landing-features landing-container" aria-labelledby="features-title">
        <div className="landing-section-heading"><p className="landing-kicker">A clearer way to job hunt</p><h2 id="features-title">Keep the opportunity.<br />Lose the scattered tabs.</h2><p>From the first opening to your next offer, give every opportunity a place to land.</p></div>
        <div className="landing-feature-grid">
          {[
            { icon: Radar, title: 'Watch companies, not endless tabs.', text: 'Add a supported careers link once. RadR imports existing jobs and checks for new openings every six hours.' },
            { icon: ListChecks, title: 'Know where every application stands.', text: 'Move opportunities from saved to applied, interview, and offer. Keep job details, links, and your notes together.' },
            { icon: CalendarClock, title: 'Keep your next deadline in sight.', text: 'Add a verified deadline to an opportunity and enable reminders. See upcoming dates in your deadlines view.' },
          ].map(({ icon: Icon, title, text }) => <article className="landing-feature" key={title}><span className="landing-feature-icon"><Icon size={24} /></span><h3>{title}</h3><p>{text}</p></article>)}
        </div>
      </section>
      <section id="how-it-works" className="landing-how landing-container" aria-labelledby="how-title"><div className="landing-section-heading"><p className="landing-kicker">From link to next move</p><h2 id="how-title">A small start.<br />A lot more clarity.</h2><p>Set up your radar, then focus on the opportunities that matter.</p><button className="landing-button" onClick={() => onNavigate('register')}>Create your workspace</button></div><ol className="landing-steps">
        <li><span><Building2 size={21} /></span><div><h3>Add a company careers link</h3><p>Choose a company you want to follow. Existing jobs are saved without new-job email alerts.</p></div></li>
        <li><span><Bookmark size={21} /></span><div><h3>Make the opportunity yours</h3><p>Browse imported roles, keep notes, update application status, and add verified deadlines.</p></div></li>
        <li><span><Bell size={21} /></span><div><h3>Stay ready for what comes next</h3><p>Enable email alerts for newly discovered jobs and reminders for your upcoming deadlines.</p></div></li>
      </ol></section>
      <section className="landing-final landing-container"><span className="landing-final-icon"><Radar size={32} /></span><h2>Your next chapter<br />starts with a little clarity.</h2><p>Bring your job search into focus with RadR.</p><button className="landing-button" onClick={() => onNavigate('register')}>Get started with RadR</button><span className="landing-final-login">Already have an account? <button onClick={() => onNavigate('login')}>Log in</button></span></section>
    </main>
    <footer className="landing-footer landing-container"><a href="/" className="landing-brand"><Radar size={21} />RadR.</a><span>Built for the next chapter of your career.</span><span><Check size={14} />Your workspace. Your opportunities.</span></footer>
  </div>
}
