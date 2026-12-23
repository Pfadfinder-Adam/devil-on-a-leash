// Builds the Safari extension from the Android version's page scripts, so both phones share one set of locks.
// Takes: the output folder. Reads ../app/src/main (the Android version).
// Gives: a folder with manifest.json that Apple's packager accepts.
// Errors: stops if a placeholder or a list is missing in the DOL source.
// Proved by: test/extension.test.js.
// Not inside: signing, the app around the extension.
const fs = require('fs');
const path = require('path');
const out = process.argv[2];
if (!out) { console.error('node make.js <output folder>'); process.exit(2); }
const dol = path.join(__dirname, '..');
const main = path.join(dol, 'app/src/main');
const policy = fs.readFileSync(path.join(main, 'java/app/guard/web/HostPolicy.java'), 'utf8');
const list = (rx) => { const m = rx.exec(policy); if (!m) throw new Error('list not found: ' + rx); return JSON.parse('[' + m[1] + ']'); };
const ALLOWED = list(/ALLOWED = \{([^}]*)\}/);
const CLOSED = list(/CLOSED = \{([^}]*)\}/);
const REPORTS = list(/REPORTS = List\.of\(([^;]*)\);/);
const asset = (f) => fs.readFileSync(path.join(main, 'assets', f), 'utf8');
const fill = (text, mark, value) => { if (!text.includes(mark)) throw new Error('placeholder missing: ' + mark); return text.replace(mark, () => value); };

// The words come later than the page starts. The listener stands before Instagram's code and lets nobody else hear the event.
const words = `window.addEventListener('dol-words', (event) => {
  event.stopImmediatePropagation();
  const DOL_WORDS = JSON.parse(event.detail);
${fill(asset('words.js'), '/*WORDS*/[]/*END*/', 'DOL_WORDS')}
  // words.js looks at the page only after a change. The page may be ready before the words come, so one harmless change starts it.
  const start = document.createComment('');
  document.documentElement.append(start);
  start.remove();
}, { once: true, capture: true });\n`;
const files = {
  'locks.js': fill(asset('locks.js'), '/*REPORTS*/[]/*END*/', JSON.stringify(REPORTS)),
  'frames.js': fill(fs.readFileSync(path.join(__dirname, 'frames.js'), 'utf8'), '/*ALLOWED*/[]/*END*/', JSON.stringify(ALLOWED)),
  'cookies.js': asset('cookies.js'),
  'words.js': words,
};

// Safari turns an excluded domain into "ignore the rules that follow". So the narrow rules must come first (higher priority), the wide one last.
const types = ['sub_frame', 'stylesheet', 'script', 'image', 'font', 'xmlhttprequest', 'ping', 'media', 'websocket', 'other'];
// A form sent into an empty frame has the frame (about:blank) as its sender in Safari, not Instagram. So the narrow rules name no sender: they hold only Instagram's own addresses.
const own = { resourceTypes: types };
const rules = [
  { priority: 2, condition: { ...own, requestDomains: CLOSED } },
  ...REPORTS.map((r) => ({ priority: 2, condition: { ...own, urlFilter: `||instagram.com${r}^` } })),
  // A report address can also stand at the very end; "^" does not match there in every Safari.
  ...REPORTS.map((r) => ({ priority: 2, condition: { ...own, urlFilter: `||instagram.com${r}|` } })),
  { priority: 1, condition: { ...own, initiatorDomains: ['instagram.com'], excludedRequestDomains: ALLOWED } },
].map((r, i) => ({ id: i + 1, action: { type: 'block' }, ...r }));

const site = ['*://*.instagram.com/*'];
const frames = { matches: site, all_frames: true, match_origin_as_fallback: true, run_at: 'document_start' };
const manifest = {
  manifest_version: 3,
  name: 'Devil on a Leash',
  version: '0.1',
  description: 'Instagram in Safari gets only what you give it. Not connected with Meta.',
  icons: { 48: 'icon-48.png', 128: 'icon-128.png', 512: 'icon-512.png' },
  action: { default_popup: 'popup.html', default_title: 'Devil on a Leash' },
  permissions: ['storage', 'declarativeNetRequest'],
  host_permissions: site,
  content_scripts: [
    { ...frames, js: ['locks.js', 'frames.js', 'cookies.js', 'words.js'], world: 'MAIN' },
    { ...frames, js: ['words-bridge.js'] },
  ],
  declarative_net_request: { rule_resources: [{ id: 'gate', enabled: true, path: 'rules.json' }] },
  browser_specific_settings: { safari: { strict_min_version: '18.4' } },
};
fs.mkdirSync(out, { recursive: true });
for (const [name, text] of Object.entries(files)) fs.writeFileSync(path.join(out, name), text);
fs.writeFileSync(path.join(out, 'rules.json'), JSON.stringify(rules, null, 1));
fs.writeFileSync(path.join(out, 'manifest.json'), JSON.stringify(manifest, null, 2));
for (const f of fs.readdirSync(path.join(__dirname, 'extension'))) fs.copyFileSync(path.join(__dirname, 'extension', f), path.join(out, f));
console.log(`made ${out}: ${rules.length} rules`);
