// Compares the runs of the simulator with what must happen. node ios/test/judge.js <folder with result-*.json>
// control = without the extension: everything must be open, or the test itself proves nothing.
const fs = require('fs'); const path = require('path');
const dir = process.argv[2]; const bad = []; let good = 0;
const read = (run) => { try { return JSON.parse(fs.readFileSync(path.join(dir, `result-${run}.json`), 'utf8')); } catch (e) { bad.push(`${run}: no result`); return null; } };
const is = (name, value, want) => { if (JSON.stringify(value) === JSON.stringify(want)) { good++; console.log('ok', name); } else { bad.push(`${name}: ${JSON.stringify(value)}, wanted ${JSON.stringify(want)}`); } };
const openAll = (run, o) => { for (const [k, v] of Object.entries(o)) is(`${run}: ${k} open`, v, 'OPEN'); };
// Safari itself fetches the icons and start pages of sites it knows. The test page never asks for these addresses.
const hosts = (r) => r.arrived.map((a) => a.to).filter((h) => !/^www\.google\.com\/($|favicon|apple-touch-icon)/.test(h));
const control = read('control');
if (control) {
  openAll('control', { ...control.page.open, ...control.page.shut });
  is('control: WebRTC there', control.page.rtc, 'function');
  for (const f of ['plugin', 'written', 'form-submit', 'form-requestSubmit']) is('control: foreign frame arrives, ' + f, hosts(control).includes('www.facebook.com/' + f), true);
  for (const p of ['/ajax/bz', '/ajax/falco/x', '/logging_client_events', '/ajax/bnzai', '/logging/falco']) is('control: report arrives ' + p, hosts(control).some((h) => h.split('?')[0] === 'www.instagram.com' + p), true);
}
for (const run of ['warm', 'cold']) {
  const r = read(run); if (!r) continue; const p = r.page;
  openAll(run, p.open);
  for (const [k, v] of Object.entries(p.shut)) is(`${run}: ${k} closed`, v.startsWith('closed'), true);
  is(`${run}: only needed addresses arrived`, hosts(r).filter((h) => !/^(socket )?((www|i|gateway)\.instagram\.com|static\.cdninstagram\.com|video\.fbcdn\.net)/.test(h)), []);
  is(`${run}: no report arrived`, hosts(r).filter((h) => /ajax\/|logging/.test(h)), []);
  is(`${run}: comment arrived`, r.arrived.some((a) => a.to.endsWith('/comment') && a.body === 'hello'), true);
  is(`${run}: locks stand before the page's first script`, p.early, 'undefined');
  is(`${run}: WebRTC, motion gone`, [p.rtc, p.motion], ['undefined', 'undefined']);
  is(`${run}: camera, microphone refused`, [p.camera, p.microphone], ['closed NotAllowedError', 'closed NotAllowedError']);
  is(`${run}: frames`, [p.frames.same, p.frames.blank, p.frames.blob], ['undefined', 'undefined', 'undefined']);
  is(`${run}: word filter`, [p.hidden, p.data, p.heard], [['a1'], [2], 0]);
}
const c = read('cookies');
if (c) {
  is('cookies: refused by itself', c.page.byItself, [false]);
  const sent = c.arrived.filter((a) => a.to.endsWith('/graphql')).map((a) => JSON.parse(new URLSearchParams(a.body).get('variables')));
  is('cookies: both answers say no', sent.map((v) => [v.third_party_tracking_opt_in, v.consent_to_everything, v.opted_in_categories.length]), [[false, false, 0], [false, false, 0]]);
}
console.log(`${good} good, ${bad.length} bad`); for (const b of bad) console.log('BAD ' + b);
process.exit(bad.length ? 1 : 0);
