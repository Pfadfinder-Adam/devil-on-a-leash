// A small copy of the cookie window's shape. The extension must refuse it by itself.
(async () => {
  await fetch('/begin');
  const box = document.createElement('div');
  box.setAttribute('role', 'dialog');
  box.innerHTML = '<div data-polaris-cookie-consent=true>cookies <input type=checkbox role=switch checked></div><button>Allow</button><button>Decline</button>';
  document.body.append(box);
  const pressed = [];
  const go = (all) => { pressed.push(all); fetch('/graphql', { method: 'POST', body: new URLSearchParams({ variables: JSON.stringify({ consent_to_everything: all, third_party_tracking_opt_in: all, opted_in_categories: all ? ['a'] : [], opted_in_controls: [] }) }) }); box.remove(); };
  box.querySelectorAll('button').forEach((b, i) => { b.onclick = () => go(i === 0); });
  await new Promise((r) => { setTimeout(r, 4000); });
  const byItself = [...pressed];
  // And if somebody presses "Allow", the answer that leaves must still be "no".
  go(true);
  await new Promise((r) => { setTimeout(r, 800); });
  await fetch('/result?run=' + new URLSearchParams(location.search).get('run'), { method: 'POST', body: JSON.stringify({ byItself }) });
  document.getElementById('out').textContent = 'finished';
})();
