// Hands the user's own words from the extension's storage to the page script.
// Takes: browser.storage.local key "words" (text, one word or phrase per line).
// Gives: one event "dol-words" with a JSON list; the wrapper in make.js catches it before Instagram can.
// Errors: storage not readable = no words, the other locks still work.
// Proved by: test/extension.test.js.
// Not inside: the filter itself (words.js of the Android version).
(async () => {
  'use strict';
  const api = globalThis.browser || globalThis.chrome;
  let words = [];
  try {
    const { words: text } = await api.storage.local.get('words');
    words = String(text || '').split('\n').map((w) => w.trim()).filter(Boolean);
  } catch (e) { /* no words */ }
  window.dispatchEvent(new CustomEvent('dol-words', { detail: JSON.stringify(words) }));
})();
