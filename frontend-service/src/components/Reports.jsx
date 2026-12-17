import { useCallback, useEffect, useState } from 'react';
import { api } from '../api.js';

const TONE = { SUBMITTED: 'ok', PENDING: 'warn', REJECTED: 'bad' };

/**
 * Reports are listed with their submission status. While the Report Service is down they stay
 * PENDING; the list refreshes itself so the move to SUBMITTED is visible.
 */
export default function Reports({ notify }) {
  const [reports, setReports] = useState([]);
  const [detail, setDetail] = useState(null);

  const load = useCallback(async () => {
    try {
      setReports(await api.reports());
    } catch (e) {
      notify(e.full ?? e.message);
    }
  }, [notify]);

  useEffect(() => {
    load();
    const t = setInterval(load, 4000);
    return () => clearInterval(t);
  }, [load]);

  async function open(executionId) {
    try {
      setDetail(await api.report(executionId)); // archived reports come from the Report Service (SOAP)
    } catch (e) {
      notify(e.status === 503 ? 'Report Service is unavailable right now' : (e.full ?? e.message));
    }
  }

  return (
    <div className="split">
      <section className="panel grow-2">
        <div className="panel-head">
          <h2>Reports</h2>
          <button onClick={load}>Refresh</button>
        </div>
        <table className="table">
          <thead>
            <tr>
              <th>Campaign</th>
              <th>Requests</th>
              <th>Report</th>
              <th>Submission</th>
              <th>Attempts</th>
            </tr>
          </thead>
          <tbody>
            {reports.map((r) => (
              <tr key={r.executionId} className="clickable" onClick={() => open(r.executionId)}>
                <td>{r.campaignName}</td>
                <td>
                  {r.successCount}/{r.totalRequests} ok
                </td>
                <td>{r.reportStatus}</td>
                <td>
                  <span className={`badge ${TONE[r.submissionStatus] ?? ''}`}>{r.submissionStatus}</span>
                </td>
                <td>{r.attempts}</td>
              </tr>
            ))}
            {reports.length === 0 && (
              <tr>
                <td colSpan="5" className="muted">
                  No report yet. Run a collection to generate one.
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </section>

      <aside className="panel side wide">
        <h2>Report details</h2>
        {!detail && <p className="muted">Select a report.</p>}
        {detail && (
          <dl className="facts">
            <dt>Execution</dt>
            <dd className="mono">{detail.executionId}</dd>
            <dt>Campaign</dt>
            <dd>{detail.campaignName}</dd>
            <dt>Requests</dt>
            <dd>
              {detail.totalRequests} total · {detail.successCount} ok · {detail.failureCount} failed
            </dd>
            <dt>Total duration</dt>
            <dd>{detail.totalDurationMs} ms</dd>
            <dt>Report status</dt>
            <dd>{detail.reportStatus}</dd>
            <dt>Submission</dt>
            <dd>
              <span className={`badge ${TONE[detail.submissionStatus] ?? ''}`}>{detail.submissionStatus}</span>
            </dd>
            <dt>Archived at</dt>
            <dd>{detail.archivedAt ? new Date(detail.archivedAt).toLocaleString() : 'not archived yet'}</dd>
            {detail.lastError && (
              <>
                <dt>Last error</dt>
                <dd>{detail.lastError}</dd>
              </>
            )}
          </dl>
        )}
      </aside>
    </div>
  );
}
