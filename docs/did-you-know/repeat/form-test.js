// Shows what Instagram's autofill script hands to the app while a form is being filled in.
// Run: npm i playwright && npx playwright install chromium && node form-test.js
// It loads the script from Meta's public address, opens a page made here, types invented data and prints what the script hands over.
// The page plays the part of the app; nothing typed leaves this computer. It does not show what the real app does with the text.
const { chromium } = require('playwright');
const SCRIPT = 'https://connect.facebook.net/en_US/' + (process.argv[2] || 'iab.autofill.beta.enhanced.js');
const FIELDS = {
  name: ['autocomplete=given-name', 'Inventedname'], email: ['type=email autocomplete=email', 'invented@example.com'],
  phone: ['type=tel autocomplete=tel', '+4915100000001'], street: ['autocomplete=street-address', 'Inventedstreet 77'],
  password: ['type=password', 'InventedPass9'], card: ['autocomplete=cc-number', '4111111111111111'],
  search: ['type=search', 'inventedsearch'],
};
const page = '<!doctype html><title>Test</title><form onsubmit="return false">' + Object.entries(FIELDS)
  .map(([n, [a]]) => `<label>${n} <input id=${n} name=${n} ${a}></label><br>`).join('') + '<button id=send>Send</button></form>';
(async () => {
  const script = await (await fetch(SCRIPT)).text();
  const browser = await chromium.launch();
  const context = await browser.newContext({ userAgent: 'Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/143.0 Mobile Safari/537.36' });
  await context.route('**/*', r => r.request().url() === 'https://shop.test/' ? r.fulfill({ contentType: 'text/html', body: page }) : r.abort());
  const tab = await context.newPage(), seen = [];
  let step = 'opening';
  await tab.exposeFunction('record', text => { seen.push({ step, text }); });
  await tab.addInitScript(() => { window.__iabjs_unified_bridge_nonce = 'x'; window.__call_iabjs_unified_bridge = (n, x, d) => window.record(JSON.stringify([n, d])); });
  await tab.goto('https://shop.test/');
  await tab.addScriptTag({ content: script });
  await tab.waitForTimeout(1000);
  for (const [n, [, text]] of Object.entries(FIELDS)) { step = 'typing ' + n; await tab.click('#' + n); await tab.keyboard.type(text, { delay: 20 }); await tab.waitForTimeout(700); }
  step = 'after Send'; await tab.click('#send'); await tab.waitForTimeout(800);
  for (const [n, [, text]] of Object.entries(FIELDS)) { const hit = seen.find(s => s.text.includes(text)); console.log(n.padEnd(9), hit ? 'handed over, step: ' + hit.step : 'not handed over'); }
  await browser.close();
})();
