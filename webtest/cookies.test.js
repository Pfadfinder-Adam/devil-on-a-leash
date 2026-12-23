// Tests of assets/cookies.js. node webtest/cookies.test.js        : small copy of the window
//                              node webtest/cookies.test.js live   : Instagram's real window (needs network; no login)
const { chromium } = require('playwright'); const assert = require('assert');
const js = require('./script.js')();
const live = process.argv[2] === 'live';
const phone = { viewport: { width: 400, height: 860 }, isMobile: true, hasTouch: true, userAgent: 'Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/140.0.0.0 Mobile Safari/537.36' };
const vars = (r) => { const v = new URLSearchParams(r.postData() || '').get('variables'); return v && v.includes('third_party_tracking_opt_in') ? JSON.parse(v) : null; };
const noToAll = (v) => { assert.equal(v.third_party_tracking_opt_in, false); assert.equal(v.consent_to_everything, false); assert.deepEqual(v.opted_in_categories, []); assert.deepEqual(v.opted_in_controls, []); };
const win = (o = {}) => `<form><input name=user></form><div role=dialog id=d><div data-polaris-cookie-consent=true>Куки <input type=checkbox role=switch checked id=s1><input type=checkbox role=switch checked id=s2><input type=checkbox role=switch checked disabled id=s3><button>?</button></div>
<button onclick="go(true)">Разрешить</button><button ${o.off ? 'disabled' : ''} onclick="go(false)">Отклонить</button>${o.third ? '<button onclick="go(true)">x</button>' : ''}</div>
<script>window.log=[];function go(t){log.push([t,s1.checked,s2.checked]);const b=new URLSearchParams({fb_api_req_friendly_name:'PolarisCookieMutation',variables:JSON.stringify({consent_to_everything:t,first_party_tracking_opt_in:true,ig_did:'x',opted_in_categories:t?['a']:[],opted_in_controls:t?['b']:[],third_party_tracking_opt_in:t})}).toString();
if(window.viaFetch)fetch('/graphql',{method:'POST',body:b});else{const x=new XMLHttpRequest();x.open('POST','/graphql');x.send(b)};if(!${!!o.stuck})d.remove()}</script>`;
(async () => {
  const b = await chromium.launch(live && process.env.HTTPS_PROXY ? { proxy: { server: process.env.HTTPS_PROXY } } : {}); let n = 0;
  const ok = (name) => { n++; console.log('ok', name); };
  if (live) {
    const c = await b.newContext({ ...phone, locale: process.argv[3] || 'en-US' });
    await c.addInitScript(() => { const o = JSON.parse; JSON.parse = function (t, r) { return o.call(JSON, typeof t === 'string' ? t.replace('"should_show_consent_dialog":false', '"should_show_consent_dialog":true') : t, r); }; });
    await c.addInitScript(js);
    const p = await c.newPage(); const sent = []; const answers = [];
    p.on('request', (r) => { const v = vars(r); if (v) sent.push(v); });
    p.on('response', async (r) => { if (vars(r.request())) answers.push(r.status() + ' ' + (await r.text().catch(() => '')).slice(0, 160)); });
    await p.goto('https://www.instagram.com/accounts/login/');
    await p.waitForSelector('#guard-cookies', { timeout: 35000 }).catch(() => {});
    if (process.argv[4]) await p.screenshot({ path: process.argv[4] });
    console.log('sent', JSON.stringify(sent.map((v) => ({ ...v, ig_did: '-' }))), 'answer', answers, 'window left:', await p.locator('[data-polaris-cookie-consent]').count());
    assert.ok(sent.length); sent.forEach(noToAll); assert.equal(await p.locator('[data-polaris-cookie-consent]').count(), 0); assert.ok(await p.locator('input[type=password]').count());
    ok('real window refused, login form is there');
  } else {
    const open = async (html, before = '') => { const c = await b.newContext(phone); await c.addInitScript(js); const p = await c.newPage(); p.sent = []; p.on('pageerror', (e) => { throw e; });
      await c.route('**/*', (r) => { const v = vars(r.request()); if (v) p.sent.push(v); return r.fulfill({ contentType: 'text/html; charset=utf-8', body: '<!doctype html><body><script>' + before + '</script>' + html }); });
      await p.goto('https://www.instagram.com/accounts/login/'); await p.waitForTimeout(1200); return p; };
    let p = await open(win());
    assert.deepEqual(await p.evaluate(() => log), [[false, false, false]]); p.sent.forEach(noToAll); assert.equal(p.sent.length, 1); assert.equal(p.sent[0].first_party_tracking_opt_in, true); assert.equal(await p.locator('#guard-cookies').count(), 1); ok('switches off, refuse pressed once, user told');
    for (const f of [false, true]) { p = await open(win({ off: true }), f ? 'window.viaFetch=true' : ''); assert.deepEqual(await p.evaluate(() => log), []); await p.evaluate(() => go(true)); await p.waitForTimeout(200); assert.equal(p.sent.length, 1); noToAll(p.sent[0]); ok('even "allow" is sent as "no", ' + (f ? 'fetch' : 'xhr')); }
    p = await open(win({ third: true })); assert.deepEqual(await p.evaluate(() => log), []); ok('unknown shape: nothing pressed');
    p = await open('<div role=dialog><input type=checkbox role=switch checked id=s><button onclick="window.hit=1">A</button><button onclick="window.hit=1">B</button></div>'); assert.deepEqual(await p.evaluate(() => [window.hit, s.checked]), [undefined, true]); ok('other windows untouched');
    p = await open('<p>x</p>'); assert.equal(await p.evaluate(async () => { const x = new XMLHttpRequest(); return new Promise((r) => { x.onload = () => r(x.status); x.open('POST', '/a'); x.send(new Blob(['a'])); }); }), 200); assert.equal(await p.evaluate(async () => (await fetch(new Request('/b', { method: 'POST', body: 'q' }))).status), 200); assert.equal(await p.locator('#guard-cookies').count(), 0); ok('other requests pass unchanged');
    p = await open(win({ stuck: true })); await p.waitForTimeout(8500); assert.equal((await p.evaluate(() => log)).length, 3); assert.equal(await p.locator('#guard-cookies').count(), 0); ok('stuck window: three tries, no false message');
  }
  console.log(n + ' passed'); await b.close();
})().catch((e) => { console.error(e); process.exit(1); });
