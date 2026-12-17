import { useState } from 'react';
import { api } from '../api.js';

export default function Environments({ environments, onChanged, notify }) {
  const [name, setName] = useState('');
  const [rows, setRows] = useState([{ k: 'baseUrl', v: '' }]);

  function setRow(i, patch) {
    setRows(rows.map((r, idx) => (idx === i ? { ...r, ...patch } : r)));
  }

  async function submit(e) {
    e.preventDefault();
    const variables = {};
    rows.forEach(({ k, v }) => {
      if (k.trim()) variables[k.trim()] = v;
    });
    try {
      await api.createEnvironment({ name: name.trim(), variables });
      setName('');
      setRows([{ k: 'baseUrl', v: '' }]);
      await onChanged();
      notify('Environment created', 'info');
    } catch (err) {
      notify(err.full ?? err.message);
    }
  }

  return (
    <div className="split">
      <section className="panel side wide">
        <h2>New environment</h2>
        <form className="editor" onSubmit={submit}>
          <label>
            Name
            <input required value={name} onChange={(e) => setName(e.target.value)} placeholder="Sandbox" />
          </label>
          <fieldset>
            <legend>Variables, used as {'{{name}}'}</legend>
            {rows.map((r, i) => (
              <div className="inline" key={i}>
                <input placeholder="name" value={r.k} onChange={(e) => setRow(i, { k: e.target.value })} />
                <input placeholder="value" value={r.v} onChange={(e) => setRow(i, { v: e.target.value })} />
                <button
                  type="button"
                  className="icon"
                  title="Remove variable"
                  onClick={() => setRows(rows.length > 1 ? rows.filter((_, idx) => idx !== i) : [{ k: '', v: '' }])}
                >
                  ×
                </button>
              </div>
            ))}
            <button type="button" onClick={() => setRows([...rows, { k: '', v: '' }])}>
              Add variable
            </button>
          </fieldset>
          <button type="submit" className="primary">
            Create environment
          </button>
        </form>
      </section>

      <section className="panel">
        <h2>Environments</h2>
        {environments.length === 0 && <p className="muted">No environment yet.</p>}
        {environments.map((env) => (
          <div key={env.id} className="env-card">
            <h3>{env.name}</h3>
            <table className="table compact">
              <tbody>
                {Object.entries(env.variables ?? {}).map(([k, v]) => (
                  <tr key={k}>
                    <td className="mono">{`{{${k}}}`}</td>
                    <td className="mono">{v}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ))}
        <p className="muted">Pick an environment in the top bar before running requests that use variables.</p>
      </section>
    </div>
  );
}
