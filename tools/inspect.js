// Runs JavaScript inside the guard's page on a connected test phone or emulator (debug build only).
// Usage: adb forward tcp:9333 localabstract:webview_devtools_remote_<pid> ; node tools/inspect.js "<js>" [screenshot.png]
const [, , js, shot] = process.argv;
(async () => {
  const pages = await (await fetch('http://127.0.0.1:9333/json')).json();
  console.log(pages.map((p) => p.type + ' ' + p.url).join('\n'));
  const p = pages.find((x) => x.type === 'page'); const ws = new WebSocket(p.webSocketDebuggerUrl.replace(/ws:\/\/[^/]*/, 'ws://127.0.0.1:9333')); let id = 0; const wait = {};
  ws.onmessage = (m) => { const d = JSON.parse(m.data); if (wait[d.id]) wait[d.id](d); };
  const send = (method, params = {}) => new Promise((r) => { wait[++id] = r; ws.send(JSON.stringify({ id, method, params })); });
  await new Promise((r) => { ws.onopen = r; });
  const r = await send('Runtime.evaluate', { expression: js, awaitPromise: true, returnByValue: true });
  console.log(JSON.stringify(r.result.result.value ?? r.result, null, 1));
  if (shot) { const s = await send('Page.captureScreenshot', { format: 'png' }); if (s.result && s.result.data) require('fs').writeFileSync(shot, Buffer.from(s.result.data, 'base64')); else console.log(JSON.stringify(s).slice(0, 300)); }
  process.exit(0);
})().catch((e) => { console.error(e); process.exit(1); });
