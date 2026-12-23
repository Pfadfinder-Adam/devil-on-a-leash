// Runs inside Safari on the stand-in page. Tries every door, then sends what happened to fake.js.
(async () => {
  const run = new URLSearchParams(location.search).get('run');
  await fetch('/begin');
  const wait = (ms) => new Promise((r) => { setTimeout(r, ms); });
  const limit = (p) => Promise.race([p, wait(6000).then(() => 'closed (no answer)')]);
  const net = (u, o) => limit(fetch(u, { mode: 'no-cors', ...o }).then(() => 'OPEN', (e) => 'closed ' + e.name));
  const no = (f) => limit(Promise.resolve().then(f).then(() => 'OPEN', (e) => 'closed ' + e.name));
  const picture = (u) => limit(new Promise((r) => { const i = new Image(); i.onload = () => r('OPEN'); i.onerror = () => r('closed'); i.src = u; }));
  const socket = (u) => limit(new Promise((r) => { try { const w = new WebSocket(u); w.onopen = () => { r('OPEN'); w.close(); }; w.onerror = () => r('closed'); } catch (e) { r('closed ' + e.name); } }));
  const frame = async (src) => { const f = document.createElement('iframe'); f.src = src; document.body.append(f); await wait(1500); try { return typeof f.contentWindow.RTCPeerConnection; } catch (e) { return 'other site'; } };
  const xhr = (u) => limit(new Promise((r) => { const x = new XMLHttpRequest(); x.onload = () => r('answered ' + x.status); x.onerror = () => r('error'); x.open('POST', u); x.send('time'); }));
  const see = {
    early: window.early, rtc: typeof RTCPeerConnection, motion: typeof DeviceMotionEvent,
    open: { own: await net('/feed'), api: await net('https://i.instagram.com/api'), pictures: await picture('https://static.cdninstagram.com/a.png'), video: await net('https://video.fbcdn.net/v'), comment: await net('/comment', { method: 'POST', body: 'hello' }), messages: await socket('wss://gateway.instagram.com/ws') },
    shut: { facebook: await net('https://www.facebook.com/tr'), pixel: await net('https://connect.facebook.net/en_US/fbevents.js'), graph: await net('https://graph.instagram.com/me'), google: await net('https://www.google.com/x'), picture: await picture('https://www.facebook.com/tr.png'), inside: await net('https://localhost:12387/'), insideSocket: await socket('wss://localhost:12387/') },
    reports: { fetch: await net('/ajax/bz', { method: 'POST', body: 'time' }), xhr: await xhr('/ajax/falco/x') },
    camera: await no(() => navigator.mediaDevices.getUserMedia({ video: true })), microphone: await no(() => navigator.mediaDevices.getUserMedia({ audio: true })),
    frames: { same: await frame('/frame'), blank: await frame('about:blank'), blob: await frame(URL.createObjectURL(new Blob(['<p>x'], { type: 'text/html' }))), facebook: await frame('https://www.facebook.com/plugin') },
    hidden: [...document.querySelectorAll('[data-guard-hidden]')].map((e) => e.id), heard: window.heard,
    data: JSON.parse('{"e":[{"id":1,"caption":{"text":"garden"}},{"id":2,"caption":{"text":"sea"}}]}').e.map((x) => x.id), agent: navigator.userAgent,
  };
  const written = document.createElement('div'); written.innerHTML = '<iframe src="https://www.facebook.com/written"></iframe>'; document.body.append(written); await wait(1500);
  // The request rules alone, without the page script: a form, a picture and a script tag do not pass through fetch or XHR.
  const f = document.createElement('iframe'); f.name = 'post'; document.body.append(f);
  const form = document.createElement('form'); form.method = 'post'; form.target = 'post'; form.action = '/logging_client_events'; document.body.append(form); form.submit(); await wait(1500);
  await picture('/ajax/bnzai?x=1');
  const tag = document.createElement('script'); tag.src = '/logging/falco'; document.body.append(tag);
  // A form with a foreign address into a frame: sent by script and by a button.
  for (const how of ['submit', 'requestSubmit']) {
    const t = document.createElement('iframe'); t.name = 'to-' + how; document.body.append(t);
    const g = document.createElement('form'); g.method = 'post'; g.target = t.name; g.action = 'https://www.facebook.com/form-' + how; document.body.append(g); g[how]();
  }
  await wait(1500);
  await fetch('/result?run=' + run, { method: 'POST', body: JSON.stringify(see) });
  document.getElementById('out').textContent = 'finished ' + run + '\n' + JSON.stringify(see, null, 1);
})();
