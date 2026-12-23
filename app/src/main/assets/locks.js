// Closes sensors, microphone, camera, location, clipboard and WebRTC for the page. Runs before Instagram's own code, in every frame.
// Takes: REPORTS (paths of usage reports; empty = reports are allowed), filled in by PageScript.java.
// Gives: nothing; the page finds the features missing or refused.
// Errors: none; a feature the phone lacks is skipped.
// Proved by: webtest/many.test.js, webtest/filter.test.js, webtest/gate.test.js.
// Not inside: network rules (GuardProxy.java), Android permissions (Refusals.java).
(() => {
  'use strict';
  const REPORTS = /*REPORTS*/[]/*END*/;

  // Sensors and side doors. Android refuses microphone, camera and location anyway;
  //    here the page does not even get the question. WebRTC could go around the gate.
  const gone = (o, k) => { try { delete o[k]; if (k in o) Object.defineProperty(o, k, { value: undefined, configurable: false }); } catch (e) { /* not there */ } };
  for (const k of ['RTCPeerConnection', 'webkitRTCPeerConnection', 'RTCDataChannel', 'WebTransport', 'DeviceMotionEvent', 'DeviceOrientationEvent',
    'Accelerometer', 'Gyroscope', 'LinearAccelerationSensor', 'AbsoluteOrientationSensor', 'RelativeOrientationSensor', 'GravitySensor',
    'Magnetometer', 'AmbientLightSensor', 'SpeechRecognition', 'webkitSpeechRecognition', 'IdleDetector', 'NDEFReader']) gone(window, k);
  for (const k of ['ondevicemotion', 'ondeviceorientation', 'ondeviceorientationabsolute']) gone(window, k);
  for (const k of ['getBattery', 'connection', 'bluetooth', 'usb', 'serial', 'hid', 'xr', 'requestMIDIAccess', 'contacts', 'getInstalledRelatedApps', 'joinAdInterestGroup', 'runAdAuction']) gone(Navigator.prototype, k);
  const listen = EventTarget.prototype.addEventListener;
  EventTarget.prototype.addEventListener = function (type, ...rest) {
    if (type === 'devicemotion' || type === 'deviceorientation' || type === 'deviceorientationabsolute') return undefined;
    return listen.call(this, type, ...rest);
  };
  const no = () => Promise.reject(new DOMException('Permission denied', 'NotAllowedError'));
  if (window.MediaDevices) for (const k of ['getUserMedia', 'getDisplayMedia']) if (k in MediaDevices.prototype) MediaDevices.prototype[k] = no;
  if (window.MediaDevices) MediaDevices.prototype.enumerateDevices = () => Promise.resolve([]);
  if (window.Clipboard) for (const k of ['read', 'readText']) if (k in Clipboard.prototype) Clipboard.prototype[k] = no;
  if (window.Geolocation) {
    const deny = (ok, fail) => { if (fail) setTimeout(() => fail({ code: 1, message: 'Permission denied', PERMISSION_DENIED: 1 }), 0); return 0; };
    Geolocation.prototype.getCurrentPosition = deny;
    Geolocation.prototype.watchPosition = deny;
  }
  if (!REPORTS.length) return;
  // Usage reports: time on each post, taps, scrolling. The page is told "sent", nothing leaves. MainActivity stops the same paths a second time.
  if (Navigator.prototype.sendBeacon) Navigator.prototype.sendBeacon = () => true;
  const isReport = (address) => {
    try {
      const u = new URL(address, location.href);
      const path = u.pathname.replace(/\/{2,}/g, '/');
      return /(^|\.)instagram\.com$/.test(u.hostname) && REPORTS.some((r) => path === r || path.startsWith(r + '/'));
    } catch (e) { return false; }
  };
  const fetch0 = window.fetch;
  window.fetch = function (input, init) {
    if (isReport(input instanceof Request ? input.url : input)) return Promise.resolve(new Response('', { status: 200 }));
    return fetch0.call(this, input, init);
  };
  // The older way to send. The request is answered here with an empty "200 OK" and never starts.
  const X = XMLHttpRequest.prototype; const open0 = X.open; const send0 = X.send; const answered = new WeakSet(); const stopped = new WeakSet(); const pending = new WeakMap();
  const answer = { readyState: 4, status: 200, statusText: 'OK', responseText: '', response: '' };
  X.open = function (method, address, ...rest) {
    for (const k of Object.keys(answer)) if (answered.has(this)) delete this[k];
    pending.delete(this); answered.delete(this); if (isReport(address)) stopped.add(this); else stopped.delete(this);
    return open0.call(this, method, address, ...rest);
  };
  X.send = function (body) {
    if (!stopped.has(this)) return send0.call(this, body);
    const turn = {};
    pending.set(this, turn);
    setTimeout(() => {
      if (pending.get(this) !== turn || !stopped.has(this)) return;
      const empty = this.responseType === '' || this.responseType === 'text' ? '' : null;
      for (const [k, v] of Object.entries(answer)) Object.defineProperty(this, k, { value: k === 'response' ? empty : v, configurable: true });
      answered.add(this);
      this.dispatchEvent(new Event('readystatechange'));
      for (const t of ['load', 'loadend']) this.dispatchEvent(new ProgressEvent(t));
    }, 0);
    return undefined;
  };
  const abort0 = X.abort;
  X.abort = function () { pending.delete(this); return abort0.call(this); };
})();
