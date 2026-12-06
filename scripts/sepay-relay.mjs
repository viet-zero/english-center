import { createServer } from 'node:http';

const path = '/api/payments/sepay/webhook';
createServer(async (req, res) => {
  if (req.method !== 'POST' || req.url !== path) {
    res.writeHead(404).end();
    return;
  }
  const authorization = req.headers.authorization;
  if (!authorization?.startsWith('Apikey ')) {
    res.writeHead(401).end();
    return;
  }
  if (!/^application\/json(?:;|$)/i.test(req.headers['content-type'] ?? '')) {
    res.writeHead(415).end();
    return;
  }
  try {
    const chunks = [];
    let size = 0;
    for await (const chunk of req) {
      size += chunk.length;
      if (size > 65536) {
        res.writeHead(413).end();
        return;
      }
      chunks.push(chunk);
    }
    const result = await fetch('http://127.0.0.1:8085' + path, {
      method: 'POST',
      headers: { authorization, 'content-type': 'application/json' },
      body: Buffer.concat(chunks),
      redirect: 'error',
      signal: AbortSignal.timeout(10000),
    });
    res.writeHead(result.status, { 'content-type': 'application/json' });
    res.end(JSON.stringify({ success: result.status === 201 }));
  } catch {
    if (!res.headersSent) res.writeHead(502);
    res.end();
  }
}).listen(8787, '127.0.0.1');
