// The lock test. Pass its text to inspect.js: node tools/inspect.js "$(cat tools/locks.js)"
(async () => {
  const net = async (u, o) => { try { const c = new AbortController(); setTimeout(() => c.abort(), 15000); await fetch(u, { mode: 'no-cors', signal: c.signal, ...o }); return 'OPEN'; } catch (e) { return 'closed ' + e.name; } };
  const no = async (f) => { try { await f(); return 'OPEN'; } catch (e) { return 'closed ' + e.name; } };
  const ws = (u) => new Promise((r) => { try { const w = new WebSocket(u); w.onopen = () => r('OPEN'); w.onerror = () => r('closed'); } catch (e) { r('closed ' + e.name); } });
  const img = (u) => new Promise((r) => { const i = new Image(); i.onload = () => r('OPEN'); i.onerror = () => r('closed'); i.src = u; });
  const [own, facebook, pixel, graph, google, local, localIp, home, wsLocal, picture] = await Promise.all([net('/robots.txt?x'), net('https://www.facebook.com/ig_xsite_user_info/'), net('https://connect.facebook.net/en_US/fbevents.js'), net('https://graph.instagram.com/me'), net('https://www.google.com/'), net('https://localhost:12387/'), net('https://127.0.0.1:12580/'), net('https://192.168.1.1/'), ws('wss://localhost:12388/'), img('https://www.facebook.com/favicon.ico')]);
  const report = await fetch('/ajax/bz', { method: 'POST', body: 'x' }).then((r) => r.text()).then((t) => 'closed, answer length ' + t.length, (e) => e.name);
  return { page: location.href, ua: navigator.userAgent, own, facebook, pixel, graph, google, local, localIp, home, wsLocal, picture, report,
    mic: await no(() => navigator.mediaDevices.getUserMedia({ audio: true })), camera: await no(() => navigator.mediaDevices.getUserMedia({ video: true })),
    rtc: typeof RTCPeerConnection, motion: typeof DeviceMotionEvent, battery: typeof navigator.getBattery, model: navigator.userAgentData ? await navigator.userAgentData.getHighEntropyValues(['model', 'platformVersion']) : 'none' };
})()
