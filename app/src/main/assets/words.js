// Word filter: hides posts whose text holds a word the user filled in.
// Takes: WORDS (list of texts), filled in by PageScript.java.
// Gives: posts removed from the data, drawn ones covered.
// Errors: none; if the data has a new shape, the cover still works.
// Proved by: webtest/filter.test.js.
// Not inside: messages (/direct is never touched), words only spoken or drawn in a video.
(() => {
  'use strict';
  const WORDS = /*WORDS*/[]/*END*/;
  const norm = (s) => String(s).replace(/[\u00ad\u200b-\u200d\u2060\ufeff]/g, '').normalize('NFKC').toLowerCase();
  const list = WORDS.map((w) => norm(w).trim().replace(/\s+/g, ' ')).filter(Boolean);
  if (!list.length) return;
  const rx = new RegExp('(?:^|[^\\p{L}\\p{N}])(?:' + list.map((w) => w.replace(/[.*+?^${}()|[\]\\\/-]/g, '\\$&').replace(/ /g, '\\s+')).join('|') + ')', 'u');
  const hit = (s) => typeof s === 'string' && s !== '' && rx.test(norm(s));
  const inMessages = () => /^\/direct(\/|$)/.test(location.pathname);

  // 1. Drop posts from the data before Instagram draws them.
  const words = (m) => {
    const c = m.caption;
    return [typeof c === 'string' ? c : c && c.text, m.accessibility_caption, m.title];
  };
  const isPost = (m) => m && typeof m === 'object' && !Array.isArray(m) && 'caption' in m && ('pk' in m || 'id' in m || 'code' in m);
  const postIn = (el) => {
    if (!el || typeof el !== 'object') return null;
    const n = el.node || {};
    for (const m of [el, el.media, n, n.media, n.explore_story && n.explore_story.media]) if (isPost(m)) return m;
    return null;
  };
  const prune = (v, depth) => {
    if (!v || typeof v !== 'object' || depth > 40) return;
    if (Array.isArray(v)) {
      // A single post was opened on purpose; removing it would break the page. It is covered below instead.
      if (v.length > 1) {
        let keep = 0;
        for (const el of v) {
          const post = postIn(el);
          if (!(post && words(post).some(hit))) v[keep++] = el;
        }
        v.length = keep;
      }
      for (const el of v) prune(el, depth + 1);
    } else {
      for (const k in v) prune(v[k], depth + 1);
    }
  };
  const parse = JSON.parse;
  JSON.parse = function (text, reviver) {
    const v = parse.call(JSON, text, reviver);
    try {
      if (typeof text === 'string' && text.includes('caption') && !inMessages()) prune(v, 0);
    } catch (e) { /* the cover below still works */ }
    return v;
  };
  Response.prototype.json = function () { return this.text().then((t) => JSON.parse(t)); };

  // 2. Cover what was drawn anyway.
  const MARK = 'data-guard-hidden';
  const css = `[${MARK}]{position:relative!important;pointer-events:none!important}[${MARK}]>*{visibility:hidden!important}[${MARK}] *{visibility:hidden!important}`
    + `[${MARK}]::after{content:"Hidden by your word filter";visibility:visible;position:absolute;inset:0;display:flex;align-items:center;justify-content:center;text-align:center;font:14px sans-serif;color:#888;background:rgba(128,128,128,.12)}`;
  const hush = (box) => box.querySelectorAll('video,audio').forEach((m) => { m.muted = true; m.pause(); });
  const altHit = (box) => [...box.querySelectorAll('img[alt]')].some((i) => hit(i.alt));
  const reelBox = (video) => {
    let box = null;
    for (let e = video.parentElement; e && e !== document.body && e.getBoundingClientRect().height <= innerHeight * 1.3; e = e.parentElement) {
      if (e.tagName === 'MAIN' || e.querySelectorAll('video').length > 1) break;
      box = e;
    }
    return box;
  };
  const check = () => {
    waiting = false;
    const root = document.documentElement;
    if (!root) return;
    if (!document.getElementById('guard-style')) {
      const s = document.createElement('style');
      s.id = 'guard-style';
      s.textContent = css;
      (document.head || root).appendChild(s);
    }
    const bad = new Set();
    if (!inMessages()) {
      for (const a of document.querySelectorAll('article')) if (hit(a.textContent) || altHit(a)) bad.add(a);
      for (const a of document.querySelectorAll('a[href*="/p/"],a[href*="/reel/"]')) if (!a.closest('article') && altHit(a)) bad.add(a);
      for (const v of document.querySelectorAll('video')) {
        if (v.closest('article')) continue;
        const box = reelBox(v);
        if (box && hit(box.textContent)) bad.add(box);
      }
    }
    for (const e of document.querySelectorAll(`[${MARK}]`)) if (!bad.has(e)) e.removeAttribute(MARK);
    for (const e of bad) { if (!e.hasAttribute(MARK)) e.setAttribute(MARK, ''); hush(e); }
  };
  let waiting = false;
  const soon = () => { if (!waiting) { waiting = true; setTimeout(check, 60); } };
  new MutationObserver(soon).observe(document, { childList: true, subtree: true, characterData: true, attributes: true, attributeFilter: ['alt', 'src'] });
  document.addEventListener('play', (e) => { const b = e.target.closest && e.target.closest(`[${MARK}]`); if (b) hush(b); else soon(); }, true);
})();
