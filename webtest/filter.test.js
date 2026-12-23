// Runs the page script in real Chromium against a small copy of the shapes Instagram uses.
const { chromium } = require('playwright'); const assert = require('assert');
const make = require('./script.js');
const page0 = `<main><article id=a1><p>We love gardening</p><video id=v1></video></article><article id=a2><p>A party at the sea</p></article>
<a id=g1 href="/x/p/1/"><img alt="Photo of a Garden"></a><a id=g2 href="/x/p/2/"><img alt="Cat"></a></main>
<div id=reel style="height:500px"><div><video></video><span>мой САД</span></div></div>`;
(async () => {
  const b = await chromium.launch(); let n = 0;
  const open = async (words, path = '/', html = page0) => { const c = await b.newContext({ viewport: { width: 400, height: 800 }, permissions: ['geolocation', 'microphone', 'camera'] }); await c.addInitScript(make(words));
    await c.route('**/*', (r) => r.fulfill({ contentType: r.request().url().endsWith('.json') ? 'application/json' : 'text/html; charset=utf-8', body: r.request().url().endsWith('.json') ? '{"items":[{"id":1,"caption":{"text":"garden"}},{"id":2,"caption":{"text":"sea"}}]}' : '<!doctype html><body>' + html })); const p = await c.newPage(); p.on('pageerror', (e) => { throw e; }); await p.goto('https://www.instagram.com' + path); await p.waitForTimeout(250); return p; };
  const t = async (name, f) => { await f(); n++; console.log('ok', name); };
  const hid = (p) => p.evaluate(() => [...document.querySelectorAll('[data-guard-hidden]')].map((e) => e.id || e.parentElement.id));
  let p = await open(['garden', 'art', 'сад']);
  await t('covers matching posts, not parts of other words', async () => assert.deepEqual(await hid(p), ['a1', 'g1', 'reel']));
  await t('late post is covered, recycled post is uncovered', async () => { await p.evaluate(() => { document.querySelector('#a2 p').textContent = 'My GARDEN'; document.querySelector('#a1 p').textContent = 'Cats'; }); await p.waitForTimeout(250); assert.deepEqual(await hid(p), ['a2', 'g1', 'reel']); });
  await t('data: posts removed, rest untouched', async () => { const r = await p.evaluate(() => { const post = (t, i) => ({ node: { media: { pk: i, caption: { text: t } } } });
    return JSON.parse(JSON.stringify({ feed: { edges: [post('a garden', 1), post('party', 2), post(null, 3)] }, sections: [{ layout_content: { medias: [{ media: { pk: 4, caption: { text: '#garden' } } }, { media: { pk: 5, caption: null } }] } }], items: [{ id: 6, caption: { text: 'garden' } }], msgs: [{ id: 7, text: 'garden' }, { id: 8, text: 'x' }] })); });
    assert.deepEqual(r.feed.edges.map((e) => e.node.media.pk), [2, 3]); assert.deepEqual(r.sections[0].layout_content.medias.map((m) => m.media.pk), [5]); assert.equal(r.items.length, 1); assert.equal(r.msgs.length, 2); });
  await t('fetch().json() is filtered', async () => assert.deepEqual(await p.evaluate(async () => (await (await fetch('/a.json')).json()).items.map((i) => i.id)), [2]));
  await t('bad JSON still throws', async () => assert.equal(await p.evaluate(() => { try { JSON.parse('{caption'); return 0; } catch (e) { return e.name; } }), 'SyntaxError'));
  await t('messages are never filtered', async () => { const q = await open(['garden'], '/direct/inbox/'); assert.deepEqual(await hid(q), []); });
  await t('no words: page and data unchanged', async () => { const q = await open([]); assert.deepEqual(await hid(q), []); assert.ok(await q.evaluate(() => JSON.parse.toString().includes('native code'))); });
  await t('special characters are plain text', async () => { const q = await open(['a+b (c)', '"];alert(1)//', '\\'], '/', '<article id=z>A+B (C)</article><article>aab c</article>'); assert.deepEqual(await hid(q), ['z']); });
  await t('sensors are gone, even with browser permission', async () => { const r = await p.evaluate(async () => { const no = async (f) => { try { await f(); return 'OPEN'; } catch (e) { return e.name; } };
    return { rtc: typeof RTCPeerConnection, motion: typeof DeviceMotionEvent, bat: typeof navigator.getBattery, mic: await no(() => navigator.mediaDevices.getUserMedia({ audio: true })), cam: await no(() => navigator.mediaDevices.getUserMedia({ video: true })), clip: await no(() => navigator.clipboard.readText()), geo: await new Promise((r) => navigator.geolocation.getCurrentPosition(() => r('OPEN'), (e) => r(e.code))) }; });
    assert.deepEqual(r, { rtc: 'undefined', motion: 'undefined', bat: 'undefined', mic: 'NotAllowedError', cam: 'NotAllowedError', clip: 'NotAllowedError', geo: 1 }); });
  await t('a frame does not bring them back', async () => assert.equal(await p.evaluate(async () => { const f = document.createElement('iframe'); f.src = '/frame'; document.body.append(f); await new Promise((r) => { f.onload = r; }); return typeof f.contentWindow.RTCPeerConnection; }), 'undefined'));
  console.log(n + ' passed'); await b.close();
})().catch((e) => { console.error(e); process.exit(1); });
