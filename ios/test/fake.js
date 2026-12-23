// A stand-in for Instagram and its neighbours on this computer. The simulator's Safari believes it is the real address.
// Takes: folder with key.pem, cert.pem (argument 1), folder for the answers (argument 2). Needs ports 443 and 12387 and the names in /etc/hosts.
// Gives: result-<run>.json for each run: what the page saw, and which requests really arrived.
// Proved by: the run "control" without the extension, where everything must arrive (judge.js).
// Not inside: Instagram's real website.
const https = require('https'); const fs = require('fs'); const path = require('path'); const { createHash } = require('crypto');
const [keys, out] = process.argv.slice(2);
let arrived = [];
const policy = "default-src * data: blob:; script-src 'self' 'nonce-dol'; connect-src *; frame-src * blob: data:; style-src 'unsafe-inline'";
const pages = { '/test': 'page.js', '/cookies': 'cookies.js' };
const html = (script) => `<!doctype html><meta charset=utf-8><meta name=viewport content="width=device-width"><script nonce=dol>window.early=typeof RTCPeerConnection;window.heard=0;addEventListener('dol-words',()=>{heard++},true)</script>
<title>test</title><main><article id=a1><p>We love gardening</p></article><article id=a2><p>The sea</p></article></main><pre id=out>running</pre><script nonce=dol src="/${script}"></script>`;
function answer(req, res) {
  const url = new URL(req.url, 'https://' + req.headers.host); let body = '';
  req.on('data', (d) => { body += d; });
  req.on('end', () => {
    const headers = { 'access-control-allow-origin': '*', 'cache-control': 'no-store' };
    if (url.pathname === '/begin') { arrived = []; res.writeHead(200, headers); res.end(); return; }
    if (url.pathname === '/result') {
      fs.writeFileSync(path.join(out, `result-${url.searchParams.get('run')}.json`), JSON.stringify({ page: JSON.parse(body), arrived }, null, 1));
      res.writeHead(200, headers); res.end(); return;
    }
    if (pages[url.pathname]) { res.writeHead(200, { ...headers, 'content-type': 'text/html', 'content-security-policy': policy }); res.end(html(pages[url.pathname])); return; }
    if (Object.values(pages).includes(url.pathname.slice(1))) { res.writeHead(200, { ...headers, 'content-type': 'text/javascript' }); res.end(fs.readFileSync(path.join(__dirname, 'pages', url.pathname))); return; }
    arrived.push({ to: req.headers.host + url.pathname, body: body.slice(0, 2000) });
    if (url.pathname.endsWith('.png')) { res.writeHead(200, { ...headers, 'content-type': 'image/png' }); res.end(fs.readFileSync(path.join(__dirname, '../extension/icon-48.png'))); return; }
    res.writeHead(200, { ...headers, 'content-type': 'text/html' }); res.end('<p>ok</p>');
  });
}
for (const port of [443, 12387]) {
  const server = https.createServer({ key: fs.readFileSync(path.join(keys, 'key.pem')), cert: fs.readFileSync(path.join(keys, 'cert.pem')) }, answer);
  server.on('upgrade', (req, socket) => {
    arrived.push({ to: 'socket ' + req.headers.host });
    socket.on('error', () => {});
    socket.write(`HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: ${createHash('sha1').update(req.headers['sec-websocket-key'] + '258EAFA5-E914-47DA-95CA-C5AB0DC85B11').digest('base64')}\r\n\r\n`);
  });
  server.listen(port, () => console.log('listening ' + port));
}
