import { useCallback, useEffect, useState } from 'react';
import { api } from '../api.js';
import RequestEditor from './RequestEditor.jsx';
import RunPanel from './RunPanel.jsx';

export default function Collections({ envId, notify }) {
  const [collections, setCollections] = useState([]);
  const [selectedId, setSelectedId] = useState(null);
  const [requests, setRequests] = useState([]);
  const [editing, setEditing] = useState(null); // null | {} (new) | saved request
  const [newName, setNewName] = useState('');
  const [run, setRun] = useState(null); // { runId, total, label }

  const fail = useCallback((e) => notify(e.full ?? e.message), [notify]);

  const loadCollections = useCallback(async () => {
    try {
      setCollections(await api.collections());
    } catch (e) {
      fail(e);
    }
  }, [fail]);

  const loadRequests = useCallback(
    async (id) => {
      try {
        setRequests(await api.requests(id));
      } catch (e) {
        fail(e);
      }
    },
    [fail],
  );

  useEffect(() => {
    loadCollections();
  }, [loadCollections]);

  useEffect(() => {
    setEditing(null);
    setRun(null);
    if (selectedId) loadRequests(selectedId);
    else setRequests([]);
  }, [selectedId, loadRequests]);

  const selected = collections.find((c) => c.id === selectedId);

  async function createCollection(e) {
    e.preventDefault();
    if (!newName.trim()) return;
    try {
      const created = await api.createCollection({ name: newName.trim() });
      setNewName('');
      await loadCollections();
      setSelectedId(created.id);
    } catch (err) {
      fail(err);
    }
  }

  async function removeCollection(c) {
    if (!window.confirm(`Delete collection "${c.name}" and all its requests?`)) return;
    try {
      await api.deleteCollection(c.id);
      if (selectedId === c.id) setSelectedId(null);
      await loadCollections();
    } catch (err) {
      fail(err);
    }
  }

  async function saveRequest(input) {
    try {
      if (editing?.id) await api.updateRequest(selectedId, editing.id, input);
      else await api.createRequest(selectedId, input);
      setEditing(null);
      await loadRequests(selectedId);
    } catch (err) {
      fail(err);
    }
  }

  async function removeRequest(r) {
    try {
      await api.deleteRequest(selectedId, r.id);
      await loadRequests(selectedId);
    } catch (err) {
      fail(err);
    }
  }

  async function runCollection() {
    try {
      const created = await api.runCollection(selectedId, envId);
      setRun({ runId: created.runId, total: created.total, label: selected.name });
    } catch (err) {
      fail(err);
    }
  }

  async function runOne(r) {
    try {
      const created = await api.runRequest(selectedId, r.id, envId);
      setRun({ runId: created.runId, total: created.total, label: r.name });
    } catch (err) {
      fail(err);
    }
  }

  return (
    <div className="split">
      <aside className="panel side">
        <h2>Collections</h2>
        <ul className="list">
          {collections.map((c) => (
            <li key={c.id} className={c.id === selectedId ? 'row selected' : 'row'}>
              <button className="link grow" onClick={() => setSelectedId(c.id)}>
                {c.name}
              </button>
              <button className="icon" title="Delete collection" onClick={() => removeCollection(c)}>
                ×
              </button>
            </li>
          ))}
          {collections.length === 0 && <li className="muted">No collection yet.</li>}
        </ul>
        <form className="inline" onSubmit={createCollection}>
          <input
            value={newName}
            onChange={(e) => setNewName(e.target.value)}
            placeholder="New collection name"
            aria-label="New collection name"
          />
          <button type="submit">Add</button>
        </form>
      </aside>

      <section className="stack">
        {!selected && <div className="panel muted">Select or create a collection to get started.</div>}

        {selected && (
          <div className="panel">
            <div className="panel-head">
              <h2>{selected.name}</h2>
              <div className="actions">
                <button onClick={() => setEditing({})}>New request</button>
                <button className="primary" disabled={requests.length === 0} onClick={runCollection}>
                  Run collection
                </button>
              </div>
            </div>

            {editing && (
              <RequestEditor
                key={editing.id ?? 'new'}
                initial={editing}
                onSave={saveRequest}
                onCancel={() => setEditing(null)}
              />
            )}

            <table className="table">
              <thead>
                <tr>
                  <th>#</th>
                  <th>Name</th>
                  <th>Type</th>
                  <th>Method</th>
                  <th>URL</th>
                  <th />
                </tr>
              </thead>
              <tbody>
                {requests.map((r) => (
                  <tr key={r.id}>
                    <td>{r.position}</td>
                    <td>{r.name}</td>
                    <td>
                      <span className="tag">{r.type}</span>
                    </td>
                    <td>{r.method}</td>
                    <td className="mono url">{r.url}</td>
                    <td>
                      <div className="actions">
                        <button onClick={() => runOne(r)}>Run</button>
                        <button onClick={() => setEditing(r)}>Edit</button>
                        <button className="danger" onClick={() => removeRequest(r)}>
                          Delete
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
                {requests.length === 0 && (
                  <tr>
                    <td colSpan="6" className="muted">
                      This collection has no requests.
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
        )}

        {run && <RunPanel key={run.runId} run={run} />}
      </section>
    </div>
  );
}
