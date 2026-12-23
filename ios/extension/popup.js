// The small window of the extension: shows and saves the word list.
// Takes: what the user types. Gives: storage key "words".
// Errors: a failed save is said in the window.
// Proved by: test/extension.test.js. Not inside: the filter (words.js).
(async () => {
  'use strict';
  const api = globalThis.browser || globalThis.chrome;
  const box = document.getElementById('words');
  const note = document.getElementById('note');
  box.value = (await api.storage.local.get('words')).words || '';
  document.getElementById('save').addEventListener('click', async () => {
    try {
      await api.storage.local.set({ words: box.value });
      note.textContent = 'Saved. Reload the Instagram page.';
    } catch (e) {
      note.textContent = 'Not saved: ' + e.message;
    }
  });
})();
