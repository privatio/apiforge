// APIForge sandbox: a self-contained target API for demos and tests (no Internet needed).
// REST:  /health, /api/users, /api/users/:id, /status/:code, /delay/:ms, /echo, /bytes/:n, /redirect
// SOAP:  POST /soap  (SOAPAction header + <name> element in the body)
import http from 'node:http';

const PORT = Number(process.env.PORT ?? 8084);

const USERS = [
  { id: 1, name: 'Alice', role: 'admin' },
  { id: 2, name: 'Bob', role: 'user' },
  { id: 3, name: 'Chloe', role: 'user' },
];

function send(res, status, body, headers = {}) {
  const isString = typeof body === 'string';
  const payload = isString ? body : JSON.stringify(body);
  res.writeHead(status, {
    'Content-Type': isString ? 'text/plain; charset=utf-8' : 'application/json',
    'Content-Length': Buffer.byteLength(payload),
    ...headers,
  });
  res.end(payload);
}

function readBody(req, limit = 1_000_000) {
  return new Promise((resolve, reject) => {
    const chunks = [];
    let size = 0;
    req.on('data', (c) => {
      size += c.length;
      if (size > limit) {
        reject(new Error('payload too large'));
        req.destroy();
        return;
      }
      chunks.push(c);
    });
    req.on('end', () => resolve(Buffer.concat(chunks).toString('utf8')));
    req.on('error', reject);
  });
}

function escapeXml(s) {
  return s.replace(/[<>&'"]/g, (c) => ({ '<': '&lt;', '>': '&gt;', '&': '&amp;', "'": '&apos;', '"': '&quot;' })[c]);
}

function soapEnvelope(inner) {
  return (
    '<?xml version="1.0" encoding="UTF-8"?>' +
    '<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/"><soapenv:Body>' +
    inner +
    '</soapenv:Body></soapenv:Envelope>'
  );
}

async function handleSoap(req, res) {
  const body = await readBody(req);
  const action = req.headers['soapaction'] ?? '';
  res.setHeader('X-Received-SOAPAction', String(action));
  const xml = { 'Content-Type': 'text/xml; charset=utf-8' };

  if (!/<(\w+:)?Envelope[\s>]/.test(body)) {
    const fault =
      '<soapenv:Fault><faultcode>soapenv:Client</faultcode><faultstring>Not a SOAP envelope</faultstring></soapenv:Fault>';
    return send(res, 500, soapEnvelope(fault), xml);
  }
  const name = /<(?:\w+:)?name>([^<]*)<\/(?:\w+:)?name>/.exec(body)?.[1]?.trim() || 'world';
  const reply = `<GreetResponse xmlns="http://apiforge.com/sandbox"><message>Hello, ${name}!</message></GreetResponse>`;
  return send(res, 200, soapEnvelope(reply), xml);
}

const server = http.createServer(async (req, res) => {
  const url = new URL(req.url, `http://${req.headers.host ?? 'localhost'}`);
  const path = url.pathname;
  const method = req.method;

  try {
    if (path === '/health') return send(res, 200, { status: 'UP' });

    if (path === '/api/users' && method === 'GET') return send(res, 200, USERS);

    if (path === '/api/users' && method === 'POST') {
      let data;
      try {
        data = JSON.parse((await readBody(req)) || '{}');
      } catch {
        return send(res, 400, { error: 'invalid JSON' });
      }
      if (!data.name) return send(res, 422, { error: 'name is required' });
      return send(res, 201, { id: USERS.length + 1, name: data.name, role: data.role ?? 'user' });
    }

    const user = /^\/api\/users\/(\d+)$/.exec(path);
    if (user && method === 'GET') {
      const found = USERS.find((u) => u.id === Number(user[1]));
      return found ? send(res, 200, found) : send(res, 404, { error: 'user not found' });
    }

    // /status/418 answers with that HTTP status (useful for 4xx/5xx result colouring)
    const status = /^\/status\/(\d{3})$/.exec(path);
    if (status) {
      const code = Number(status[1]);
      if (code < 200 || code > 599) return send(res, 400, { error: 'status must be 200-599' });
      return send(res, code, code === 204 || code === 304 ? '' : { status: code });
    }

    // /delay/3000 answers after 3 s (useful for the timeout demo), capped at 30 s
    const delay = /^\/delay\/(\d+)$/.exec(path);
    if (delay) {
      const ms = Math.min(Number(delay[1]), 30_000);
      return setTimeout(() => send(res, 200, { delayedMs: ms }), ms);
    }

    // /bytes/N returns N bytes (useful for response size), capped at 5 MB
    const bytes = /^\/bytes\/(\d+)$/.exec(path);
    if (bytes) {
      const n = Math.min(Number(bytes[1]), 5_000_000);
      return send(res, 200, 'x'.repeat(n));
    }

    if (path === '/echo') {
      const body = await readBody(req);
      return send(res, 200, { method, path, query: Object.fromEntries(url.searchParams), headers: req.headers, body });
    }

    if (path === '/redirect') return send(res, 302, '', { Location: '/health' });

    if (path === '/soap' && method === 'POST') return await handleSoap(req, res);

    return send(res, 404, { error: 'not found', path });
  } catch (e) {
    console.error('request failed', e.message);
    if (!res.headersSent) send(res, 500, { error: 'internal error' });
  }
});

server.listen(PORT, '0.0.0.0', () => console.log(`sandbox listening on ${PORT}`));

for (const signal of ['SIGINT', 'SIGTERM']) {
  process.on(signal, () => server.close(() => process.exit(0)));
}
