export async function api(path, { method = 'GET', body, signal } = {}) {
  const headers = new Headers();
  if (method !== 'GET' && method !== 'HEAD') {
    const { headerName, token } = await api('/auth/csrf', { signal });
    headers.set(headerName, token);
  }
  const isForm = body instanceof URLSearchParams;
  if (body && !isForm) headers.set('Content-Type', 'application/json');
  const response = await fetch('/api' + path, {
    method,
    signal,
    headers,
    body: isForm ? body : body ? JSON.stringify(body) : undefined,
  });
  const isJson = response.headers.get('content-type')?.includes('application/json');
  const data = isJson ? await response.json() : null;
  if (!response.ok) {
    const messages = {
      401: path === '/auth/login' ? 'Check your email and password.' : 'Sign in to continue.',
      403: 'The request could not be verified. Try again.',
    };
    if (response.status === 401 && !path.startsWith('/auth/')) {
      window.dispatchEvent(new Event('monitor-session-expired'));
    }
    const error = new Error(data?.message || messages[response.status] || (response.status >= 500
      ? 'The backend could not complete the request. Verify that Automatic Website Monitoring is running.'
      : 'The request could not be completed.'));
    error.status = response.status;
    throw error;
  }
  if (response.status !== 204 && !isJson) throw new Error('The Automatic Website Monitoring API is unavailable.');
  return data;
}
