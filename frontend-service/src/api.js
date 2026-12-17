// The frontend talks to the API Gateway only (never to the services directly).
const BASE = (import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080').replace(/\/$/, '');

export class ApiError extends Error {
  constructor(message, status, details = []) {
    super(message);
    this.status = status;
    this.details = details;
  }

  /** Message for the user, with the validation details when the API sent some. */
  get full() {
    return this.details.length ? `${this.message}: ${this.details.join('; ')}` : this.message;
  }
}

async function call(method, path, body) {
  let res;
  try {
    res = await fetch(`${BASE}${path}`, {
      method,
      headers: body !== undefined ? { 'Content-Type': 'application/json' } : {},
      body: body !== undefined ? JSON.stringify(body) : undefined,
    });
  } catch {
    throw new ApiError('Cannot reach the API gateway', 0);
  }
  if (res.status === 204) return null;

  const text = await res.text();
  let data = null;
  try {
    data = text ? JSON.parse(text) : null;
  } catch {
    // non-JSON body (e.g. a gateway error page)
  }
  if (!res.ok) {
    throw new ApiError(data?.message ?? `${res.status} ${res.statusText}`, res.status, data?.details ?? []);
  }
  return data;
}

const V1 = '/api/v1';

export const api = {
  collections: () => call('GET', `${V1}/collections`),
  createCollection: (input) => call('POST', `${V1}/collections`, input),
  deleteCollection: (id) => call('DELETE', `${V1}/collections/${id}`),

  requests: (cid) => call('GET', `${V1}/collections/${cid}/requests`),
  createRequest: (cid, input) => call('POST', `${V1}/collections/${cid}/requests`, input),
  updateRequest: (cid, rid, input) => call('PUT', `${V1}/collections/${cid}/requests/${rid}`, input),
  deleteRequest: (cid, rid) => call('DELETE', `${V1}/collections/${cid}/requests/${rid}`),

  environments: () => call('GET', `${V1}/environments`),
  createEnvironment: (input) => call('POST', `${V1}/environments`, input),

  runCollection: (cid, environmentId) =>
    call('POST', `${V1}/collections/${cid}/runs`, environmentId ? { environmentId } : undefined),
  runRequest: (cid, rid, environmentId) =>
    call('POST', `${V1}/collections/${cid}/requests/${rid}/runs`, environmentId ? { environmentId } : undefined),
  run: (runId) => call('GET', `${V1}/runs/${runId}`),
  eventsUrl: (runId) => `${BASE}${V1}/runs/${runId}/events`,

  reports: () => call('GET', `${V1}/reports`),
  report: (executionId) => call('GET', `${V1}/reports/${executionId}`),
};
