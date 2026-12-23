// The built extension in desktop Chromium. Safari itself is not tested here.
// node ios/test/extension.test.js <built folder>         : local copies, no network
// node ios/test/extension.test.js <built folder> live    : Instagram's login page once, without a login
const { chromium } = require('playwright'); const assert = require('assert'); const fs = require('fs'); const os = require('os'); const path = require('path');
const ext = path.resolve(process.argv[2]); const live = process.argv[3] === 'live';
const rules = JSON.parse(fs.readFileSync(ext + '/rules.json', 'utf8'));
// Found in Safari: a rule with excluded domains switches off every rule after it. It must be the only one of its kind, and the last.
const wide = rules.filter((r) => r.condition.excludedRequestDomains); assert.equal(wide.length, 1); assert.ok(rules.every((r) => r === wide[0] || r.priority > wide[0].priority)); assert.equal(rules.at(-1), wide[0]);
let n = 0; const ok = (name) => { n++; console.log('ok', name); };
const no = async (f) => { try { await f(); return 'OPEN'; } catch (e) { return e.name; } };
(async () => {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'dol-'));
  const c = await chromium.launchPersistentContext(dir, { channel: 'chromium', args: [`--disable-extensions-except=${ext}`, `--load-extension=${ext}`], viewport: { width: 400, height: 860 },
    ...(live && process.env.HTTPS_PROXY ? { proxy: { server: process.env.HTTPS_PROXY } } : {}) });
  try {
    const mgr = await c.newPage(); await mgr.goto('chrome://extensions'); await mgr.waitForTimeout(800);
    const id = await mgr.evaluate(async () => (await chrome.developerPrivate.getExtensionsInfo())[0].id);
    const pop = await c.newPage(); await pop.goto(`chrome-extension://${id}/popup.html`);
    // 1. The gate: the browser's own rule engine says which rule it would use.
    const blocked = (url, type = 'xmlhttprequest', initiator = 'https://www.instagram.com') => pop.evaluate((q) => new Promise((r, bad) => { chrome.declarativeNetRequest.testMatchOutcome(q, (x) => (chrome.runtime.lastError ? bad(new Error(chrome.runtime.lastError.message)) : r(x.matchedRules.length > 0))); }), { url, type, initiator });
    const open = ['https://www.instagram.com/', 'https://www.instagram.com/graphql/query', 'https://i.instagram.com/api/v1/feed/', 'https://static.cdninstagram.com/a.js', 'https://scontent-fra3-1.cdninstagram.com/v/a.jpg', 'https://video.fbcdn.net/a.mp4', 'https://www.instagram.com/ajax/bzz', 'https://www.instagram.com/ajax/route-definition/', 'https://www.instagram.com/p/ajax/', 'wss://edge-chat.instagram.com/chat', 'https://gateway.instagram.com/ws'];
    for (const u of open) assert.equal(await blocked(u, u.startsWith('wss') ? 'websocket' : 'xmlhttprequest'), false, u); ok(`${open.length} needed addresses open`);
    const shut = ['https://www.facebook.com/tr', 'https://connect.facebook.net/en_US/fbevents.js', 'https://graph.instagram.com/logging_client_events', 'https://z-p4.graph.instagram.com/x', 'https://od.instagram.com/', 'https://www.google.com/', 'https://localhost:12387/', 'https://127.0.0.1:12580/', 'http://192.168.1.1/', 'https://instagram.com.evil.example/', 'https://notinstagram.com/', 'https://meta.privacy-gateway.cloudflare.com/relay', 'https://web.whatsapp.com/'];
    for (const u of shut) for (const t of ['xmlhttprequest', 'image', 'script', 'sub_frame', 'ping']) assert.equal(await blocked(u, t), true, t + ' ' + u);
    for (const u of ['wss://localhost:12388/', 'ws://127.0.0.1:12387/', 'wss://gateway.facebook.com/']) assert.equal(await blocked(u, 'websocket'), true, u); ok(`${shut.length * 5 + 3} other requests closed`);
    const paths = rules.map((r) => r.condition.urlFilter).filter((f) => f && f.endsWith('^')).map((f) => f.slice('||instagram.com'.length, -1)); assert.ok(paths.length >= 10);
    for (const p of paths) for (const tail of ['', '/', '?a=1', '/x?a=1']) for (const h of ['www', 'i']) assert.equal(await blocked(`https://${h}.instagram.com${p}${tail}`), true, h + p + tail); ok(`${paths.length * 8} usage reports closed`);
    for (const u of ['https://www.facebook.com/', 'https://www.google.com/']) assert.equal(await blocked(u, 'xmlhttprequest', 'https://example.org'), false); ok('other sites in Safari are not touched');
    assert.equal(await blocked('https://example.org/', 'main_frame'), false); ok('a tapped link to another site still opens');
    // Found in Safari: a form sent into an empty frame has no Instagram sender. The report rules must work without one.
    for (const p of paths) assert.equal(await blocked(`https://www.instagram.com${p}`, 'sub_frame', 'https://example.org'), true, p); ok('report rules need no sender');
    // 2. The word list: typed in the small window, used on the page, not heard by the page.
    await pop.fill('#words', 'garden\n\n сад '); await pop.click('#save'); await pop.waitForFunction(() => document.getElementById('note').textContent.startsWith('Saved'));
    if (!live) {
      const page = async (html, where = '/') => { const p = await c.newPage(); p.on('pageerror', (e) => { throw e; }); await p.goto('https://www.instagram.com' + where); await p.waitForTimeout(100); return p; };
      let html = '<script>window.heard=0;addEventListener("dol-words",()=>{heard++},true)</script><main><article id=a1><p>We love gardening</p></article><article id=a2><p>The sea</p></article><article id=a3><p>мой САД</p></article></main>';
      const sent = [];
      await c.route('https://www.instagram.com/**', (r) => { if (r.request().method() === 'POST') sent.push(new URL(r.request().url()).pathname + ' ' + (r.request().postData() || '')); return r.fulfill({ contentType: 'text/html; charset=utf-8', headers: { 'content-security-policy': "script-src 'self' 'unsafe-inline'" }, body: '<!doctype html><body>' + html }); });
      let p = await page(html); await p.waitForTimeout(500);
      assert.deepEqual(await p.evaluate(() => [...document.querySelectorAll('[data-guard-hidden]')].map((e) => e.id)), ['a1', 'a3']); assert.equal(await p.evaluate(() => window.heard), 0); ok('word filter hides posts; the page cannot hear the words');
      assert.deepEqual(await p.evaluate(() => JSON.parse('{"e":[{"id":1,"caption":{"text":"garden"}},{"id":2,"caption":{"text":"sea"}}]}').e.map((x) => x.id)), [2]); ok('word filter cleans the data');
      const q = await page(html, '/direct/inbox/'); await q.waitForTimeout(500); assert.equal(await q.locator('[data-guard-hidden]').count(), 0); ok('messages are not filtered');
      // 3. Locks, under a strict page policy like Instagram's own.
      const locks = `(async()=>{const no=${no.toString()};return{rtc:typeof RTCPeerConnection,motion:typeof DeviceMotionEvent,mic:await no(()=>navigator.mediaDevices.getUserMedia({audio:true})),camera:await no(()=>navigator.mediaDevices.getUserMedia({video:true})),clip:await no(()=>navigator.clipboard.readText()),place:await new Promise(r=>navigator.geolocation.getCurrentPosition(()=>r('OPEN'),e=>r(e.code)))}})()`;
      const want = { rtc: 'undefined', motion: 'undefined', mic: 'NotAllowedError', camera: 'NotAllowedError', clip: 'NotAllowedError', place: 1 };
      assert.deepEqual(await p.evaluate(locks), want); ok('microphone, camera, place, clipboard, motion, WebRTC closed');
      for (const src of ['/frame', 'about:blank', 'blob']) { const r = await p.evaluate(async (s) => { const f = document.createElement('iframe'); if (s === 'blob') f.src = URL.createObjectURL(new Blob(['<p>x'], { type: 'text/html' })); else f.src = s; document.body.append(f); await new Promise((d) => { setTimeout(d, 400); }); return typeof f.contentWindow.RTCPeerConnection; }, src); console.log('   frame', src, r); if (src !== 'about:blank') assert.equal(r, 'undefined', src); } ok('frames do not bring WebRTC back');
      sent.length = 0; await p.evaluate(async () => { await fetch('/ajax/bz', { method: 'POST', body: 'time' }); navigator.sendBeacon('/x', 'time'); await new Promise((d) => { const x = new XMLHttpRequest(); x.onload = d; x.open('POST', '//www.instagram.com//ajax//falco'); x.send('t'); }); await fetch('/comment', { method: 'POST', body: 'hello' }); }); assert.deepEqual(sent, ['/comment hello']); ok('reports answered inside the page, a comment goes out');
      const foreign = await p.evaluate(async () => { const by = {}; const a = document.createElement('iframe'); a.src = 'https://www.facebook.com/a'; const b = document.createElement('iframe'); b.setAttribute('SRC', 'https://www.facebook.com/b'); const d = document.createElement('div'); d.innerHTML = '<iframe src="https://www.facebook.com/c"></iframe>'; const e = document.createElement('iframe'); e.src = '/own'; document.body.append(a, b, d, e); await new Promise((r) => { setTimeout(r, 200); }); Object.assign(by, { a: a.src, b: b.src, c: d.firstChild.src, own: e.src }); return by; });
      assert.deepEqual(foreign, { a: 'about:blank', b: 'about:blank', c: 'about:blank', own: 'https://www.instagram.com/own' }); ok('frames of other sites stay empty');
      const forms = []; const hear = (r) => { if (r.url().includes('/form-')) forms.push(new URL(r.url()).pathname); }; c.on('request', hear);
      await p.evaluate(async () => { for (const host of ['https://www.facebook.com', '']) for (const how of ['submit', 'requestSubmit']) { const t = document.createElement('iframe'); t.name = 'to' + host + how; const g = document.createElement('form'); g.method = 'post'; g.target = t.name; g.action = host + '/form-' + (host ? 'foreign' : 'own-' + how); document.body.append(t, g); g[how](); } await new Promise((r) => { setTimeout(r, 400); }); });
      c.off('request', hear); assert.deepEqual(forms.sort(), ['/form-own-requestSubmit', '/form-own-submit']); ok('a form does not carry data to another site through a frame');
      // 4. The cookie window.
      html = `<div role=dialog id=d><div data-polaris-cookie-consent=true><input type=checkbox role=switch checked id=s1></div><button onclick="go(true)">Allow</button><button onclick="go(false)">Decline</button></div><script>function go(t){const x=new XMLHttpRequest();x.open('POST','/graphql');x.send(new URLSearchParams({variables:JSON.stringify({consent_to_everything:t,third_party_tracking_opt_in:t,opted_in_categories:t?['a']:[],opted_in_controls:[]})}).toString());d.remove()}</script>`;
      sent.length = 0; p = await page(html, '/accounts/login/'); await p.waitForTimeout(1200); assert.equal(sent.length, 1); assert.equal(JSON.parse(new URLSearchParams(sent[0].split(' ')[1]).get('variables')).third_party_tracking_opt_in, false); ok('cookie window refused');
    } else {
      const p = await c.newPage(); const went = {}; const cut = {}; const add = (o, r) => { const h = new URL(r.url()).hostname; o[h] = (o[h] || 0) + 1; };
      p.on('requestfinished', (r) => add(went, r)); p.on('requestfailed', (r) => { if (/BLOCKED_BY_CLIENT/.test(r.failure().errorText)) add(cut, r); });
      await p.goto('https://www.instagram.com/accounts/login/'); await p.waitForSelector('input[type=password]', { timeout: 30000 }); await p.waitForTimeout(5000);
      console.log('went', went, 'closed', cut); for (const h of Object.keys(went)) assert.match(h, /(^|\.)(instagram\.com|cdninstagram\.com|fbcdn\.net)$/); ok('real login page is drawn, only Instagram hosts reached');
      const r = await p.evaluate(fs.readFileSync(path.join(__dirname, '../../tools/locks.js'), 'utf8')); console.log(r);
      assert.equal(r.own, 'OPEN'); for (const k of ['facebook', 'pixel', 'graph', 'google', 'local', 'localIp', 'home', 'wsLocal', 'picture', 'mic', 'camera']) assert.match(r[k], /^closed/, k); ok('live lock test');
    }
    console.log(n + ' passed');
  } finally { await c.close(); fs.rmSync(dir, { recursive: true, force: true }); }
})().catch((e) => { console.error(e); process.exit(1); });
