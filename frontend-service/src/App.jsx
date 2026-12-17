import { useCallback, useEffect, useState } from 'react';
import { api } from './api.js';
import Collections from './components/Collections.jsx';
import Environments from './components/Environments.jsx';
import Reports from './components/Reports.jsx';

const VIEWS = [
  ['collections', 'Collections'],
  ['environments', 'Environments'],
  ['reports', 'Reports'],
];

export default function App() {
  const [view, setView] = useState('collections');
  const [environments, setEnvironments] = useState([]);
  const [envId, setEnvId] = useState('');
  const [notice, setNotice] = useState(null); // { text, tone }

  const notify = useCallback((text, tone = 'error') => setNotice({ text, tone, at: Date.now() }), []);

  const loadEnvironments = useCallback(async () => {
    try {
      setEnvironments(await api.environments());
    } catch (e) {
      notify(e.full ?? e.message);
    }
  }, [notify]);

  useEffect(() => {
    loadEnvironments();
  }, [loadEnvironments]);

  useEffect(() => {
    if (!notice) return undefined;
    const t = setTimeout(() => setNotice(null), 6000);
    return () => clearTimeout(t);
  }, [notice]);

  return (
    <div className="app">
      <header className="topbar">
        <div className="brand">
          API<span>Forge</span>
        </div>
        <nav>
          {VIEWS.map(([id, label]) => (
            <button key={id} className={view === id ? 'tab active' : 'tab'} onClick={() => setView(id)}>
              {label}
            </button>
          ))}
        </nav>
        <label className="env-picker">
          Environment
          <select value={envId} onChange={(e) => setEnvId(e.target.value)}>
            <option value="">None</option>
            {environments.map((env) => (
              <option key={env.id} value={env.id}>
                {env.name}
              </option>
            ))}
          </select>
        </label>
      </header>

      {notice && (
        <div className={`notice ${notice.tone}`} role="alert" onClick={() => setNotice(null)}>
          {notice.text}
        </div>
      )}

      <main>
        {view === 'collections' && <Collections envId={envId} notify={notify} />}
        {view === 'environments' && (
          <Environments environments={environments} onChanged={loadEnvironments} notify={notify} />
        )}
        {view === 'reports' && <Reports notify={notify} />}
      </main>
    </div>
  );
}
