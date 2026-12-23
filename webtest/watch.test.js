// Tests of watch.js without network. node webtest/watch.test.js
const assert = require('assert'); const { kind, judge } = require('./watch.js'); let n = 0;
const no = { third_party_tracking_opt_in: false, consent_to_everything: false, opted_in_categories: [], opted_in_controls: [] };
const good = { login: true, windowLeft: false, answers: [no], kinds: ['www.instagram.com', 'POST www.instagram.com/graphql/query'] };
const is = (a, b, name) => { assert.deepEqual(a, b, name); n++; };
is(judge(good, good.kinds), [], 'nothing changed');
is(judge({ ...good, login: false }, good.kinds), ['The login form was not found.']);
is(judge({ ...good, answers: [] }, good.kinds), ['The cookie window was not answered.']);
is(judge({ ...good, windowLeft: true }, good.kinds), ['The cookie window did not go away.']);
for (const bad of [{ third_party_tracking_opt_in: true }, { consent_to_everything: true }, { opted_in_categories: ['a'] }, { opted_in_controls: ['b'] }, { third_party_tracking_opt_in: undefined }]) is(judge({ ...good, answers: [no, { ...no, ...bad }] }, good.kinds), ['The cookie window was not refused completely.']);
for (const r of require('./script.js').reports) for (const e of ['', '/x']) is(judge({ ...good, kinds: ['POST www.instagram.com' + r + e] }, ['POST www.instagram.com' + r + e]), ['A usage report was not stopped: POST www.instagram.com' + r + e], 'known or not, a report is a report');
is(judge({ ...good, kinds: ['new.instagram.com'] }, good.kinds), ['New address: new.instagram.com']);
is(kind('GET', 'https://scontent-fra3-1.cdninstagram.com/v/1.jpg'), '*.cdninstagram.com'); is(kind('GET', 'https://static.xx.fbcdn.net/a'), '*.fbcdn.net');
is(kind('GET', 'https://evil-fbcdn.net/a'), 'evil-fbcdn.net'); is(kind('GET', 'data:text/plain,x'), null); is(kind('GET', 'blob:https://www.instagram.com/1'), null);
is(kind('POST', 'https://www.instagram.com/api/v1/media/123456/seen/?a=1'), 'POST www.instagram.com/api/v1/media/*/seen'); is(kind('POST', 'https://www.instagram.com/ajax/bz?__a=1'), 'POST www.instagram.com/ajax/bz');
console.log(n + ' passed');
