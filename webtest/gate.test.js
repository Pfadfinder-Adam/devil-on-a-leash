// The real gate (compiled Java) + the real page script + the real Instagram website, in desktop Chromium.
// node webtest/gate.test.js   (first: gradle :app:compileDebugJavaWithJavac :app:testDebugUnitTest)
const { chromium } = require('playwright'); const { spawn } = require('child_process'); const fs = require('fs'); const assert = require('assert');
const root = __dirname + '/..'; const js = require('./script.js')(['zzzz']);
(async () => {
  const cp = [root + '/app/build/intermediates/javac/debug/compileDebugJavaWithJavac/classes', root + '/app/build/intermediates/javac/debugUnitTest/compileDebugUnitTestJavaWithJavac/classes'].join(':');
  const gate = spawn('java', ['-cp', cp, 'app.guard.web.GateMain', ...(process.env.HTTPS_PROXY ? [process.env.HTTPS_PROXY.replace(/^https?:\/\/(.*?)\/?$/, '$1')] : [])], { stdio: ['pipe', 'pipe', 'ignore'] });
  const seen = {}; let port; await new Promise((ok) => { let rest = ''; gate.stdout.on('data', (d) => { rest += d; const l = rest.split('\n'); rest = l.pop(); for (const x of l) if (x.startsWith('PORT ')) { port = x.slice(5); ok(); } else seen[x] = (seen[x] || 0) + 1; }); });
  const b = await chromium.launch({ proxy: { server: 'http://127.0.0.1:' + port, bypass: '<-loopback>' } });
  const c = await b.newContext({ viewport: { width: 400, height: 860 }, isMobile: true, hasTouch: true, permissions: ['microphone', 'camera'], userAgent: 'Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/140.0.0.0 Mobile Safari/537.36' });
  await c.addInitScript(js);
  const p = await c.newPage(); await p.goto('https://www.instagram.com/robots.txt');
  const r = await p.evaluate(fs.readFileSync(root + '/tools/locks.js', 'utf8')); console.log(r);
  assert.equal(r.own, 'OPEN'); for (const k of ['facebook', 'pixel', 'graph', 'google', 'local', 'localIp', 'home', 'wsLocal', 'picture', 'mic', 'camera']) assert.match(r[k], /^closed/, k);
  assert.equal(r.rtc, 'undefined');
  await p.goto('https://www.instagram.com/accounts/login/'); await p.waitForSelector('input[type=password]', { timeout: 30000 }); await p.waitForTimeout(4000); await p.screenshot({ path: process.argv[2] || '/tmp/login.png' });
  console.log('gate refused:', seen); assert.ok(seen['www.facebook.com']); console.log('login form is drawn, all locks closed'); await b.close(); gate.kill();
})().catch((e) => { console.error(e); process.exit(1); });
