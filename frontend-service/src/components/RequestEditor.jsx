import { useState } from 'react';

const METHODS = ['GET', 'POST', 'PUT', 'PATCH', 'DELETE', 'HEAD', 'OPTIONS'];

function toRows(headers) {
  const rows = Object.entries(headers ?? {}).map(([k, v]) => ({ k, v }));
  return rows.length ? rows : [{ k: '', v: '' }];
}

export default function RequestEditor({ initial, onSave, onCancel }) {
  const [name, setName] = useState(initial.name ?? '');
  const [type, setType] = useState(initial.type ?? 'REST');
  const [method, setMethod] = useState(initial.method ?? 'GET');
  const [url, setUrl] = useState(initial.url ?? '');
  const [rows, setRows] = useState(toRows(initial.headers));
  const [body, setBody] = useState(initial.body ?? '');
  const [soapAction, setSoapAction] = useState(initial.soapAction ?? '');
  const [timeoutMs, setTimeoutMs] = useState(initial.timeoutMs || '');

  const soap = type === 'SOAP';

  function changeType(next) {
    setType(next);
    if (next === 'SOAP') setMethod('POST');
  }

  function setRow(i, patch) {
    setRows(rows.map((r, idx) => (idx === i ? { ...r, ...patch } : r)));
  }

  function submit(e) {
    e.preventDefault();
    const headers = {};
    rows.forEach(({ k, v }) => {
      if (k.trim()) headers[k.trim()] = v;
    });
    onSave({
      name,
      type,
      method,
      url,
      headers,
      body: body || null,
      soapAction: soap && soapAction ? soapAction : null,
      timeoutMs: timeoutMs ? Number(timeoutMs) : null,
    });
  }

  return (
    <form className="editor" onSubmit={submit}>
      <div className="grid">
        <label>
          Name
          <input required value={name} onChange={(e) => setName(e.target.value)} />
        </label>
        <label>
          Type
          <select value={type} onChange={(e) => changeType(e.target.value)}>
            <option>REST</option>
            <option>SOAP</option>
          </select>
        </label>
        <label>
          Method
          <select value={method} onChange={(e) => setMethod(e.target.value)}>
            {METHODS.map((m) => (
              <option key={m}>{m}</option>
            ))}
          </select>
        </label>
        <label>
          Timeout (ms)
          <input
            type="number"
            min="0"
            max="60000"
            placeholder="default"
            value={timeoutMs}
            onChange={(e) => setTimeoutMs(e.target.value)}
          />
        </label>
      </div>

      <label>
        URL
        <input
          required
          className="mono"
          placeholder="{{baseUrl}}/users"
          value={url}
          onChange={(e) => setUrl(e.target.value)}
        />
      </label>

      {soap && (
        <label>
          SOAPAction
          <input className="mono" value={soapAction} onChange={(e) => setSoapAction(e.target.value)} />
        </label>
      )}

      <fieldset>
        <legend>Headers</legend>
        {rows.map((r, i) => (
          <div className="inline" key={i}>
            <input placeholder="Name" value={r.k} onChange={(e) => setRow(i, { k: e.target.value })} />
            <input placeholder="Value" value={r.v} onChange={(e) => setRow(i, { v: e.target.value })} />
            <button
              type="button"
              className="icon"
              title="Remove header"
              onClick={() => setRows(rows.length > 1 ? rows.filter((_, idx) => idx !== i) : [{ k: '', v: '' }])}
            >
              ×
            </button>
          </div>
        ))}
        <button type="button" onClick={() => setRows([...rows, { k: '', v: '' }])}>
          Add header
        </button>
      </fieldset>

      <label>
        Body
        <textarea
          className="mono"
          rows={soap ? 8 : 5}
          placeholder={soap ? '<soapenv:Envelope ...>' : '{ "key": "value" }'}
          value={body}
          onChange={(e) => setBody(e.target.value)}
        />
      </label>

      <div className="actions">
        <button type="submit" className="primary">
          {initial.id ? 'Save changes' : 'Add request'}
        </button>
        <button type="button" onClick={onCancel}>
          Cancel
        </button>
      </div>
    </form>
  );
}
