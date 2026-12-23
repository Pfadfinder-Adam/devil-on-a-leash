// Keeps frames of other sites out of the page. Safari's rules cannot do it: there a frame counts as its own site, not as Instagram's.
// Takes: ALLOWED (hosts), filled in by make.js.
// Gives: a foreign address never reaches a frame; the frame stays empty.
// Errors: an address that cannot be read is treated as foreign.
// Proved by: test/extension.test.js, test/simulator.sh (frames).
// Not inside: requests that are not frames (rules.json).
(() => {
  'use strict';
  const ALLOWED = /*ALLOWED*/[]/*END*/;
  const own = (address) => {
    try {
      const u = new URL(address, document.baseURI);
      return !/^https?:$/.test(u.protocol) || ALLOWED.some((a) => u.hostname === a || u.hostname.endsWith('.' + a));
    } catch (e) { return false; }
  };
  const Frame = HTMLIFrameElement.prototype;
  const src = Object.getOwnPropertyDescriptor(Frame, 'src');
  const set = Element.prototype.setAttribute;
  Object.defineProperty(Frame, 'src', { ...src, set(v) { src.set.call(this, own(String(v)) ? v : 'about:blank'); } });
  Element.prototype.setAttribute = function (name, value) {
    const foreign = this instanceof HTMLIFrameElement && String(name).toLowerCase() === 'src' && !own(String(value));
    return set.call(this, name, foreign ? 'about:blank' : value);
  };
  // Frames written as HTML: seen a moment after they are added.
  const clean = (e) => { if (e.src && !own(e.src)) e.src = 'about:blank'; };
  new MutationObserver((list) => {
    for (const { addedNodes } of list) for (const e of addedNodes) {
      if (e instanceof HTMLIFrameElement) clean(e);
      else if (e.querySelectorAll) e.querySelectorAll('iframe').forEach(clean);
    }
  }).observe(document, { childList: true, subtree: true });
})();
