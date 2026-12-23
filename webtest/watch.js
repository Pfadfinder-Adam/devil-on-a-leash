// Has Instagram changed its website? Opens two public pages once, without a login, with DOL's page script.
// Takes: webtest/known.json (hosts and sending paths seen before). Gives: exit 0 = as before, 1 = changed (reasons on the screen), 2 = could not look.
// Run: node webtest/watch.js          after a check by a person: node webtest/watch.js --learn (adds what is new to known.json)
// Proved by: webtest/watch.test.js. Not inside: the gate in the phone and everything behind the login.
const fs = require('fs');
const file = __dirname + '/known.json';
const REPORT = require('./script.js').reports;

/** Numbers and names of single servers and pages are removed, so that only the kind of address stays. */
function kind(method, url) {
  const u = new URL(url); if (!/^https?:$/.test(u.protocol)) return null;
  const host = /(^|\.)(fbcdn\.net|cdninstagram\.com)$/.test(u.hostname) ? '*.' + u.hostname.split('.').slice(-2).join('.') : u.hostname;
  if (method !== 'POST') return host;
  return 'POST ' + host + u.pathname.replace(/\/+$/, '').split('/').map((p) => (/\d{3,}|^[\w-]{25,}$/.test(p) ? '*' : p)).join('/');
}

/** seen: { kinds, login, windowShown, windowLeft, answers } from one look. Gives the list of reasons; empty = as before. */
function judge(seen, known) {
  const why = [];
  if (!seen.login) why.push('The login form was not found.');
  if (!seen.answers.length) why.push('The cookie window was not answered.');
  for (const v of seen.answers) if (v.third_party_tracking_opt_in !== false || v.consent_to_everything !== false || (v.opted_in_categories || []).length || (v.opted_in_controls || []).length) why.push('The cookie window was not refused completely.');
  if (seen.windowLeft) why.push('The cookie window did not go away.');
  for (const k of seen.kinds) {
    const path = /^POST [^/]+(\/.*)$/.exec(k);
    if (path && REPORT.some((r) => path[1] === r || path[1].startsWith(r + '/'))) why.push('A usage report was not stopped: ' + k);
    else if (!known.includes(k)) why.push('New address: ' + k);
  }
  return [...new Set(why)];
}

async function look() {
  const { chromium } = require('playwright'); const b = await chromium.launch(process.env.HTTPS_PROXY ? { proxy: { server: process.env.HTTPS_PROXY } } : {});
  try {
    const c = await b.newContext({ viewport: { width: 400, height: 860 }, isMobile: true, hasTouch: true, locale: 'en-US', userAgent: 'Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/140.0.0.0 Mobile Safari/537.36' });
    // The cookie window is shown only in some countries. This asks the page to show it here too.
    await c.addInitScript(() => { const o = JSON.parse; JSON.parse = function (t, r) { return o.call(JSON, typeof t === 'string' ? t.replace('"should_show_consent_dialog":false', '"should_show_consent_dialog":true') : t, r); }; });
    await c.addInitScript(require('./script.js')());
    const p = await c.newPage(); const kinds = new Set(); const answers = [];
    p.on('request', (r) => {
      const k = kind(r.method(), r.url()); if (k) kinds.add(k);
      const v = new URLSearchParams(r.postData() || '').get('variables'); if (v && v.includes('third_party_tracking_opt_in')) answers.push(JSON.parse(v));
    });
    const first = await p.goto('https://www.instagram.com/accounts/login/', { timeout: 60000 });
    if (!first || first.status() !== 200) return { cannot: 'answer ' + (first && first.status()) };
    await p.waitForSelector('#guard-cookies', { timeout: 35000 }).catch(() => {});
    const seen = { login: await p.locator('input[type=password]').count() > 0, windowLeft: await p.locator('[data-polaris-cookie-consent]').count() > 0 };
    await p.waitForTimeout(15000); await p.goto('https://www.instagram.com/instagram/', { timeout: 60000 }); await p.waitForTimeout(8000); await p.mouse.wheel(0, 1500); await p.waitForTimeout(5000);
    return { ...seen, answers, kinds: [...kinds].sort() };
  } finally { await b.close(); }
}

module.exports = { kind, judge };
if (require.main === module) look().then((seen) => {
  if (seen.cannot) { console.log('Could not look: ' + seen.cannot); process.exit(2); }
  const known = fs.existsSync(file) ? JSON.parse(fs.readFileSync(file, 'utf8')) : [];
  if (process.argv[2] === '--learn') { fs.writeFileSync(file, JSON.stringify([...new Set([...known, ...seen.kinds.filter((k) => !judge(seen, []).includes('A usage report was not stopped: ' + k))])].sort(), null, 1) + '\n'); console.log('learned ' + seen.kinds.length); }
  const why = judge(seen, process.argv[2] === '--learn' ? JSON.parse(fs.readFileSync(file, 'utf8')) : known);
  console.log(why.length ? why.map((w) => '- ' + w).join('\n') : 'As before.'); process.exit(why.length ? 1 : 0);
}, (e) => { console.log('Could not look: ' + e.message.split('\n')[0]); process.exit(2); });
