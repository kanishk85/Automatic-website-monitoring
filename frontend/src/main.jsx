import React, { useCallback, useEffect, useRef, useState } from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter, Link, Navigate, NavLink, Route, Routes, useLocation, useNavigate, useParams } from 'react-router-dom';
import { api } from './api';
import { AccountGate } from './AccountGate';
import './styles.css';

const emptySettings = { name: '', url: '', intervalMinutes: 5 };
const dateFormat = new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeStyle: 'short' });

function Timestamp({ value }) {
  return value ? <time dateTime={value}>{dateFormat.format(new Date(value))}</time> : <span className="muted">Never</span>;
}

function useMonitorData(load, key) {
  const [state, setState] = useState({ data: null, error: '' });
  const pending = useRef(null);
  const refresh = useCallback(async () => {
    pending.current?.abort();
    const request = new AbortController();
    pending.current = request;
    try {
      const data = await load(request.signal);
      if (!request.signal.aborted) setState({ data, error: '' });
    } catch (error) {
      if (!request.signal.aborted) setState(previous => ({ ...previous, error: error.message }));
    }
  }, [load]);
  useEffect(() => {
    setState({ data: null, error: '' });
    refresh();
    const timer = setInterval(() => { if (!document.hidden) refresh(); }, 10000);
    const onFocus = () => refresh();
    window.addEventListener('focus', onFocus);
    return () => {
      clearInterval(timer);
      window.removeEventListener('focus', onFocus);
      pending.current?.abort();
    };
  }, [refresh, key]);
  return { ...state, refresh };
}

function Feedback({ message, error = false }) {
  return message && <p className={error ? 'feedback error' : 'feedback'} role={error ? 'alert' : 'status'}>{message}</p>;
}

function WebsiteForm({ website, onSave, onCancel }) {
  const [settings, setSettings] = useState(website || emptySettings);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');

  function update(event) {
    const { name, value } = event.target;
    setSettings(previous => ({ ...previous, [name]: value }));
  }

  async function submit(event) {
    event.preventDefault();
    setSaving(true);
    setError('');
    try {
      await onSave({
        name: settings.name.trim(),
        url: settings.url.trim(),
        intervalMinutes: Number(settings.intervalMinutes),
      });
      if (!website) setSettings(emptySettings);
    } catch (failure) {
      setError(failure.message);
    } finally {
      setSaving(false);
    }
  }

  return (
    <section className="settings" aria-label={website ? 'Edit monitor' : 'Add a website'}>
      <div>
        <h2>{website ? 'Edit monitor' : 'Add a website'}</h2>
        {website && <p>Changing the URL starts a fresh baseline. Existing change history is kept.</p>}
      </div>
      <form className="website-form" onSubmit={submit}>
        <label>Website name
          <input autoFocus name="name" value={settings.name} onChange={update} required maxLength={120} placeholder="Example website" />
        </label>
        <label>Website URL
          <input name="url" value={settings.url} onChange={update} type="text" inputMode="url" required maxLength={2048} placeholder="www.example.com" />
        </label>
        <label>Interval (min)
          <input name="intervalMinutes" value={settings.intervalMinutes} onChange={update} type="number" required min={1} max={1440} />
        </label>
        <button className="button primary" type="submit" disabled={saving}>
          {!website && <span aria-hidden="true">+</span>} {saving ? 'Saving…' : website ? 'Save settings' : 'Add website'}
        </button>
        <button className="button" type="button" onClick={onCancel} disabled={saving}>Cancel</button>
      </form>
      <Feedback message={error} error />
    </section>
  );
}

function WebsiteActions({ website, run, pending, edit }) {
  return (
    <div className="actions">
      <fieldset className="check-mode" disabled={pending}>
        <legend>Check mode</legend>
        <div className="mode-options">
          <label>
            <input type="radio" name="check-mode" checked={!website.active} onChange={() => run(website, 'pause')} />
            <span>Manual</span>
          </label>
          <label>
            <input type="radio" name="check-mode" checked={website.active} onChange={() => run(website, 'resume')} />
            <span>Automatic</span>
          </label>
        </div>
      </fieldset>
      <button className="button compact" disabled={pending} onClick={() => run(website, 'check')}>Check now</button>
      {edit && <button className="button compact" disabled={pending} onClick={edit}>Settings</button>}
    </div>
  );
}

function useActions(refresh, afterDelete) {
  const [pending, setPending] = useState(null);
  const [notice, setNotice] = useState(null);

  async function run(website, action) {
    if (action === 'delete' && !window.confirm(`Delete "${website.name}" and its change history?`)) return;
    setPending({ id: website.id, action });
    setNotice(null);
    const path = '/websites/' + website.id;
    try {
      if (action === 'delete') {
        await api(path, { method: 'DELETE' });
        await refresh();
        afterDelete?.(website);
        return;
      } else if (action === 'check') {
        const result = await api(path + '/check', { method: 'POST' });
        setNotice({ message: `${website.name} · ${result.message}`, error: result.outcome === 'failed' });
      } else {
        await api(path + '/' + action, { method: 'PATCH' });
        setNotice({ message: action === 'pause'
          ? 'Manual mode enabled. Use Check now to run a check.'
          : 'Automatic checks enabled.' });
      }
      await refresh();
    } catch (error) {
      setNotice({ message: error.message, error: true });
    } finally {
      setPending(null);
    }
  }

  return { pending, notice, run, setNotice };
}

const loadWebsites = signal => api('/websites', { signal });

function Sidebar({ websites, error, pending, onDelete, account, onSignOut }) {
  return (
    <aside className="sidebar">
      <Link to="/" className="brand">Automatic Website Monitoring</Link>
      <NavLink to="/new" className="button add-link">+ Add Website</NavLink>
      <nav className="site-list" aria-label="Tracked websites">
        <h2>Websites</h2>
        <Feedback message={error} error />
        {!websites && !error && <p role="status">Loading websites?</p>}
        {websites?.length === 0 && <p>No websites yet</p>}
        <ul>
          {websites?.map(site => (
            <li key={site.id}>
              <NavLink to={'/websites/' + site.id} end title={site.name}>{site.name}</NavLink>
              <button className="delete-button" type="button" title="Delete website"
                aria-label={'Delete ' + site.name} disabled={Boolean(pending)}
                onClick={() => onDelete(site, 'delete')}>&times;</button>
            </li>
          ))}
        </ul>
      </nav>
      <div className="account-summary">
        <span className="muted" title={account.email}>{account.email}</span>
        <button className="button compact" type="button" onClick={onSignOut}>Sign out</button>
      </div>
    </aside>
  );
}

function Screenshot({ path, title, onOpen }) {
  const [failed, setFailed] = useState(false);
  const src = '/api/screenshots/' + path;
  return (
    <figure className="screenshot">
      <figcaption>{title}</figcaption>
      {failed ? <p className="screenshot-missing">Screenshot unavailable</p> :
        <button type="button" aria-label={'Enlarge ' + title.toLowerCase()} onClick={() => onOpen({ src, title })}>
          <img src={src} alt={title} loading="lazy" onError={() => setFailed(true)} />
        </button>}
    </figure>
  );
}

function ScreenshotViewer({ image, onClose }) {
  const dialog = useRef(null);
  useEffect(() => {
    if (image && !dialog.current.open) dialog.current.showModal();
  }, [image]);

  return (
    <dialog ref={dialog} className="image-dialog" aria-label={image?.title} onClose={onClose}
      onClick={event => { if (event.target === event.currentTarget) event.currentTarget.close(); }}>
      {image && <div className="image-view">
        <div className="image-heading">
          <strong>{image.title}</strong>
          <button type="button" className="button compact" onClick={() => dialog.current.close()}>Close</button>
        </div>
        <img src={image.src} alt={image.title} />
      </div>}
    </dialog>
  );
}

function ContentDetails({ id }) {
  const [detail, setDetail] = useState(null);
  const [error, setError] = useState('');
  async function load(event) {
    if (!event.currentTarget.open || detail) return;
    setError('');
    try { setDetail(await api('/changes/' + id)); } catch (failure) { setError(failure.message); }
  }

  return (
    <details onToggle={load} className="content-details">
      <summary>View captured text</summary>
      <Feedback message={error} error />
      {detail ? <div className="comparison">
        <div><h4>Previous text</h4><pre>{detail.previousContent}</pre></div>
        <div><h4>Current text</h4><pre>{detail.newContent}</pre></div>
      </div> : !error && <p role="status">Loading text…</p>}
    </details>
  );
}

function WebsiteDetails({ id }) {
  const [editing, setEditing] = useState(false);
  const [image, setImage] = useState(null);
  const load = useCallback(async signal => {
    const [website, changes] = await Promise.all([
      api('/websites/' + id, { signal }), api('/websites/' + id + '/changes', { signal }),
    ]);
    return { website, changes };
  }, [id]);
  const { data, error, refresh } = useMonitorData(load, id);
  const { pending, notice, run, setNotice } = useActions(refresh);
  const website = data?.website;

  return (
    <>
      <Feedback message={error} error />
      {!website && !error && <p role="status">Loading website…</p>}
      {website && <>
        <header className="detail-heading">
          <h1>{website.name}</h1>
          <a className="external" href={website.url} target="_blank" rel="noreferrer">{website.url}</a>
          <div className="monitor-meta">
            <span>Last checked <Timestamp value={website.lastCheckedAt} /></span>
            {website.active && <span>Every {website.intervalMinutes} min</span>}
          </div>
          <WebsiteActions website={website} run={run} pending={Boolean(pending)} edit={() => setEditing(value => !value)} />
        </header>
        {website.lastError && <Feedback error message={`Last attempt failed on ${dateFormat.format(new Date(website.lastAttemptAt))}. ${website.lastError}`} />}
        <Feedback message={pending?.action === 'check' ? 'Checking website…' : notice?.message} error={notice?.error} />
        {editing && <WebsiteForm website={website} onCancel={() => setEditing(false)} onSave={async settings => {
          await api('/websites/' + id, { method: 'PUT', body: settings });
          setEditing(false);
          setNotice({ message: 'Monitoring settings saved.' });
          await refresh();
        }} />}
        <section className="history" aria-labelledby="history-heading">
          <h2 id="history-heading">Change history</h2>
          {data.changes.map(change => (
            <article key={change.id} className="change">
              <h3><Timestamp value={change.detectedAt} /></h3>
              <div className="comparison">
                <Screenshot path={change.previousScreenshotPath} title="Previous screenshot" onOpen={setImage} />
                <Screenshot path={change.newScreenshotPath} title="Current screenshot" onOpen={setImage} />
              </div>
              <ContentDetails id={change.id} />
            </article>
          ))}
          {data.changes.length === 0 && <p className="muted empty">No changes detected yet</p>}
        </section>
        {website.screenshotPath && data.changes[0]?.newScreenshotPath !== website.screenshotPath &&
          <section className="baseline">
            <Screenshot key={website.screenshotPath} path={website.screenshotPath} title="Latest screenshot" onOpen={setImage} />
          </section>}
        <ScreenshotViewer image={image} onClose={() => setImage(null)} />
      </>}
    </>
  );
}

function DetailsRoute() {
  const { id } = useParams();
  return <WebsiteDetails key={id} id={id} />;
}

function Workspace({ account, signOut, accountError }) {
  const navigate = useNavigate();
  const location = useLocation();
  const main = useRef(null);
  const { data: websites, error, refresh } = useMonitorData(loadWebsites);
  const { pending, notice, run } = useActions(refresh, website => {
    if (location.pathname === '/websites/' + website.id) navigate('/');
  });

  useEffect(() => {
    main.current.scrollTop = 0;
  }, [location.pathname]);

  async function addWebsite(settings) {
    const website = await api('/websites', { method: 'POST', body: settings });
    navigate('/websites/' + website.id);
    await refresh();
  }

  return (
    <div className="workspace">
      <Sidebar websites={websites} error={accountError || error} pending={pending} onDelete={run}
        account={account} onSignOut={signOut} />
      <main ref={main} className="main">
        <div className="content">
          <Feedback message={notice?.message} error={notice?.error} />
          <Routes>
            <Route path="/" element={websites?.length
              ? <Navigate replace to={'/websites/' + websites[0].id} />
              : <div className="start"><h1>Website monitoring</h1>
                {websites && <p className="muted">Add a website to start monitoring changes.</p>}
              </div>} />
            <Route path="/new" element={<WebsiteForm onSave={addWebsite} onCancel={() => navigate('/')} />} />
            <Route path="/websites/:id" element={<DetailsRoute />} />
            <Route path="*" element={<><h1>Page not found</h1><Link to="/">Back to Automatic Website Monitoring</Link></>} />
          </Routes>
        </div>
      </main>
    </div>
  );
}

createRoot(document.getElementById('root')).render(
  <BrowserRouter>
    <AccountGate>{props => <Workspace {...props} />}</AccountGate>
  </BrowserRouter>
);
