export async function api(path, { method = 'GET', body, signal } = {}) {
  const response = await fetch('/api' + path, {
    method,
    signal,
    headers: body ? { 'Content-Type': 'application/json' } : undefined,
    body: body ? JSON.stringify(body) : undefined,
  });
  const isJson = response.headers.get('content-type')?.includes('application/json');
  const data = isJson ? await response.json() : null;
  if (!response.ok) {
    throw new Error(data?.message || (response.status >= 500
      ? 'The backend could not complete the request. Verify that Automatic Website Monitoring is running.'
      : 'The request could not be completed.'));
  }
  if (response.status !== 204 && !isJson) throw new Error('The Automatic Website Monitoring API is unavailable.');
  return data;
}
