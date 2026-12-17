import { useEffect, useState } from 'react';
import { api } from '../api.js';

/** HTTP status / execution status -> colour. */
export function tone(r) {
  if (r.status !== 'SUCCESS') return 'bad'; // FAILED, TIMEOUT, BLOCKED
  if (r.httpStatus >= 500) return 'bad';
  if (r.httpStatus >= 400) return 'warn';
  return 'ok';
}

/**
 * Live view of one run. Results arrive through Server-Sent Events as the Runner produces them.
 * SSE events: result, failure, completed, report.
 */
export default function RunPanel({ run }) {
  const { runId, total, label } = run;
  const [results, setResults] = useState([]);
  const [state, setState] = useState({ status: 'RUNNING', error: null });
  const [reportStatus, setReportStatus] = useState(null);
  const [open, setOpen] = useState(null);

  useEffect(() => {
    let finished = false;
    const es = new EventSource(api.eventsUrl(runId));

    es.addEventListener('result', (e) => {
      const r = JSON.parse(e.data);
      // the server replays history when a client reconnects: ignore what we already have
      setResults((prev) => (prev.some((x) => x.index === r.index) ? prev : [...prev, r].sort((a, b) => a.index - b.index)));
    });
    es.addEventListener('failure', (e) => {
      setState((s) => ({ ...s, error: JSON.parse(e.data).message }));
    });
    es.addEventListener('completed', (e) => {
      const done = JSON.parse(e.data);
      setState((s) => ({ ...s, status: done.status, error: done.error ?? s.error }));
      if (done.reportStatus) setReportStatus(done.reportStatus);
    });
    es.addEventListener('report', (e) => {
      setReportStatus(JSON.parse(e.data).submissionStatus);
      finished = true;
      es.close(); // otherwise EventSource would reconnect when the server ends the stream
    });
    // 'error' without data = connection problem or end of stream (not our 'failure' event)
    es.addEventListener('error', async () => {
      es.close();
      if (finished) return;
      try {
        const status = await api.run(runId);
        setState({ status: status.status, error: status.error });
        setReportStatus(status.reportStatus);
      } catch {
        setState((s) => ({ ...s, error: s.error ?? 'Connection to the gateway lost' }));
      }
    });

    return () => es.close();
  }, [runId]);

  const success = results.filter((r) => tone(r) === 'ok').length;
  const failed = results.length - success;
  const running = state.status === 'RUNNING';
  const pct = total ? Math.round((results.length / total) * 100) : 0;

  return (
    <div className="panel">
      <div className="panel-head">
        <h2>
          Run: {label} <span className={`badge ${running ? 'warn' : state.status === 'FAILED' ? 'bad' : 'ok'}`}>{state.status}</span>
        </h2>
        <div className="muted">
          {results.length}/{total} results · {success} ok · {failed} failed
          {reportStatus && (
            <>
              {' '}
              · report <span className={`badge ${reportStatus === 'SUBMITTED' ? 'ok' : reportStatus === 'PENDING' ? 'warn' : 'bad'}`}>{reportStatus}</span>
            </>
          )}
        </div>
      </div>

      <div className="progress" aria-label="progress">
        <div style={{ width: `${pct}%` }} />
      </div>

      {state.error && <div className="notice error inline-notice">{state.error}</div>}

      <table className="table">
        <thead>
          <tr>
            <th>#</th>
            <th>Request</th>
            <th>Result</th>
            <th>Time</th>
            <th>Size</th>
          </tr>
        </thead>
        <tbody>
          {results.map((r) => (
            <ResultRow key={r.index} r={r} expanded={open === r.index} onToggle={() => setOpen(open === r.index ? null : r.index)} />
          ))}
          {results.length === 0 && (
            <tr>
              <td colSpan="5" className="muted">
                {running ? 'Waiting for results…' : 'No result received.'}
              </td>
            </tr>
          )}
        </tbody>
      </table>
    </div>
  );
}

function ResultRow({ r, expanded, onToggle }) {
  const t = tone(r);
  return (
    <>
      <tr className="clickable" onClick={onToggle}>
        <td>{r.index + 1}</td>
        <td>{r.requestName}</td>
        <td>
          <span className={`badge ${t}`}>{r.status === 'SUCCESS' ? r.httpStatus : r.status}</span>
          {r.errorMessage && <span className="muted"> {r.errorMessage}</span>}
        </td>
        <td>{r.durationMs} ms</td>
        <td>{r.responseSizeBytes} B</td>
      </tr>
      {expanded && (
        <tr>
          <td colSpan="5">
            <div className="detail">
              {Object.keys(r.headers ?? {}).length > 0 && (
                <>
                  <h4>Response headers</h4>
                  <pre>{Object.entries(r.headers).map(([k, v]) => `${k}: ${v}`).join('\n')}</pre>
                </>
              )}
              <h4>Body preview</h4>
              <pre>{r.bodyPreview || '(empty)'}</pre>
            </div>
          </td>
        </tr>
      )}
    </>
  );
}
