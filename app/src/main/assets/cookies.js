// Answers Instagram's cookie window: refuses everything that can be refused.
// Takes: the page.
// Gives: all switches off, the refuse button pressed, "no" in the answer that is sent, a short note to the user.
// Errors: an unknown window shape is left alone; three tries, then the window stays for the user.
// Proved by: webtest/cookies.test.js (copy of the window; with "live" the real one).
// Not inside: cookies needed for login (no switch exists for them), other consent windows.
(() => {
  'use strict';
  // 1. Whatever button was pressed, the answer that leaves the phone is "no" to every optional cookie.
  const KEY = 'third_party_tracking_opt_in';
  const no = (v) => (v && typeof v === 'object' && KEY in v
    ? { ...v, [KEY]: false, consent_to_everything: false, opted_in_categories: [], opted_in_controls: [] } : null);
  const inForm = (form) => {
    const text = form.get('variables');
    if (typeof text !== 'string' || !text.includes(KEY)) return false;
    const v = no(JSON.parse(text));
    if (v) form.set('variables', JSON.stringify(v));
    return !!v;
  };
  // Every way a page can write a request body; anything else passes unchanged.
  const refuse = (body) => {
    try {
      if (body instanceof URLSearchParams || body instanceof FormData) {
        inForm(body);
      } else if (typeof body === 'string' && body.includes(KEY)) {
        if (body.trimStart().startsWith('{')) {
          const all = JSON.parse(body);
          const v = no(all.variables);
          return v ? JSON.stringify({ ...all, variables: v }) : body;
        }
        const form = new URLSearchParams(body);
        if (inForm(form)) return form.toString();
      }
    } catch (e) { /* not a cookie answer */ }
    return body;
  };
  const send = XMLHttpRequest.prototype.send;
  XMLHttpRequest.prototype.send = function (body) { return send.call(this, refuse(body)); };
  const fetch0 = window.fetch;
  window.fetch = function (input, init) {
    if (init && init.body) return fetch0.call(this, input, { ...init, body: refuse(init.body) });
    if (input instanceof Request && input.method === 'POST' && input.url.includes('graphql')) {
      const type = input.headers.get('content-type') || '';
      if (/urlencoded|json/.test(type)) return input.clone().text().then((t) => { const r = refuse(t); return fetch0.call(this, r === t ? input : new Request(input, { body: r }), init); });
    }
    return fetch0.call(this, input, init);
  };
  // 2. Turn the switches off and press the refuse button. Told apart by structure, not by words, so it works in every language.
  const COOKIES = '[data-polaris-cookie-consent]';
  const asleep = (e) => e.disabled || e.getAttribute('aria-disabled') === 'true';
  let tries = 0;
  let waits = 0;
  let told = false;
  const tell = () => {
    if (told || !document.body) return;
    told = true;
    const box = document.createElement('div');
    box.id = 'guard-cookies';
    box.setAttribute('role', 'status');
    box.textContent = 'Optional cookies refused. Only the ones Instagram needs for login stay.';
    Object.assign(box.style, { position: 'fixed', left: '16px', right: '16px', bottom: '24px', zIndex: '2147483647', padding: '12px 16px', borderRadius: '10px', background: '#222', color: '#fff', font: '15px sans-serif', textAlign: 'center', pointerEvents: 'none' });
    document.body.appendChild(box);
    setTimeout(() => box.remove(), 7000);
  };
  const cookies = () => {
    const text = document.querySelector(COOKIES);
    if (!text) { if (tries) tell(); tries = 0; waits = 0; return; }
    const dialog = text.closest('[role=dialog]');
    if (!dialog || tries >= 3) return; // After three tries the window is left to the user; part 1 still answers "no".
    const on = (s) => (s.tagName === 'INPUT' ? s.checked : s.getAttribute('aria-checked') === 'true');
    for (const s of dialog.querySelectorAll('input[type=checkbox],[role=switch],[role=checkbox]')) if (on(s) && !asleep(s)) s.click();
    // Under the text stand two buttons: allow, then refuse.
    const under = [...dialog.querySelectorAll('button,[role=button]')].filter((x) => !x.closest(COOKIES) && (text.compareDocumentPosition(x) & Node.DOCUMENT_POSITION_FOLLOWING));
    if (under.length !== 2) return;
    if (asleep(under[1])) { if (waits++ < 40) setTimeout(cookies, 500); return; }
    tries++;
    under[1].click();
    setTimeout(cookies, 2500);
  };
  let cookiesSoon = false;
  if (window === window.top) {
    new MutationObserver(() => {
      if (cookiesSoon) return;
      cookiesSoon = true;
      setTimeout(() => { cookiesSoon = false; if (!tries || !document.querySelector(COOKIES)) cookies(); }, 300);
    }).observe(document, { childList: true, subtree: true });
  }
})();
