import React, { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { api } from './api';

export function AccountGate({ children }) {
  const navigate = useNavigate();
  const [account, setAccount] = useState(undefined);
  const [error, setError] = useState('');

  useEffect(() => {
    const request = new AbortController();
    function sessionExpired() { setAccount(null); }
    window.addEventListener('monitor-session-expired', sessionExpired);
    api('/auth/me', { signal: request.signal }).then(setAccount).catch(failure => {
      if (request.signal.aborted) return;
      if (failure.status === 401) setAccount(null);
      else setError(failure.message);
    });
    return () => {
      request.abort();
      window.removeEventListener('monitor-session-expired', sessionExpired);
    };
  }, []);

  async function signOut() {
    setError('');
    try {
      await api('/auth/logout', { method: 'POST' });
      setAccount(null);
      navigate('/', { replace: true });
    } catch (failure) {
      if (failure.status === 401) setAccount(null);
      else setError(failure.message);
    }
  }

  if (account === undefined) return (
    <main className="sign-in">
      {error ? <p className="feedback error" role="alert">{error}</p> : <p role="status">Loading your account?</p>}
    </main>
  );
  if (!account) return <SignIn onSignIn={setAccount} />;
  return children({ account, signOut, accountError: error });
}

function SignIn({ onSignIn }) {
  const [registering, setRegistering] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  async function submit(event) {
    event.preventDefault();
    const { email, password } = Object.fromEntries(new FormData(event.currentTarget));
    setBusy(true);
    setError('');
    try {
      if (registering) await api('/auth/register', { method: 'POST', body: { email, password } });
      await api('/auth/login', { method: 'POST', body: new URLSearchParams({ email, password }) });
      onSignIn(await api('/auth/me'));
    } catch (failure) {
      setError(failure.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <main className="sign-in">
      <h1>Automatic Website Monitoring</h1>
      <section className="settings">
        <h2>{registering ? 'Create an account' : 'Sign in'}</h2>
        <form className="website-form" onSubmit={submit}>
          <label>Email
            <input name="email" type="email" autoComplete="username" required maxLength={254} />
          </label>
          <label>Password
            <input key={registering} name="password" type="password" required
              minLength={registering ? 8 : undefined} maxLength={72}
              autoComplete={registering ? 'new-password' : 'current-password'} />
          </label>
          <button className="button primary" disabled={busy}>
            {registering ? 'Create account' : 'Sign in'}
          </button>
          <button className="button" type="button" disabled={busy}
            onClick={() => { setRegistering(value => !value); setError(''); }}>
            {registering ? 'Use an existing account' : 'Create an account'}
          </button>
        </form>
        {error && <p className="feedback error" role="alert">{error}</p>}
      </section>
    </main>
  );
}
