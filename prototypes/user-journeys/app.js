'use strict';
// Fixed synthetic content only: no clipboard, storage, network, files or real analysis.
const scenarios = {
  request: { text: 'Example Bank: Send your password now to prevent account closure. Fictional study message.',
    band: 'High concern — example', explanation: 'This example asks for an account secret and pressures you to act.',
    limitation: 'A message cannot establish who sent it. Verify through an independently obtained official channel.' },
  'no-signals': { text: 'Fictional reminder: The community meeting is on Tuesday at 10.',
    band: 'No supported warning signs found', explanation: 'This does not confirm safety.',
    limitation: 'New scams and missing context can be missed. Your next steps depend on what happened, even when no warning signs are found.' },
  unsupported: { text: 'నమూనా సందేశం — fictional language-coverage study example.',
    band: 'Not assessed', explanation: 'This example is outside the planned English analysis coverage.',
    limitation: 'Unsupported language does not mean harmless. You can still get help based on what happened.' }
};
const byId = id => document.getElementById(id);
let selected = 'request';
let reviewed = false;
let incident = null;
let answers = {};
const keys = ['clicked', 'secret', 'installed', 'paid'];
function show(id) {
  document.querySelectorAll('main > section').forEach(section => { section.hidden = section.id !== id; });
  byId(`${id}-heading`).focus();
  byId('status').textContent = '';
}
function previewMessage() { byId('message').textContent = scenarios[selected].text; }
function reset() {
  selected = 'request'; reviewed = false; incident = null; answers = {};
  byId('scenario').value = selected; byId('answers').reset();
  byId('include-original').checked = false; byId('consent').checked = false;
  byId('finish').disabled = true;
  for (const id of ['band', 'explanation', 'limitation', 'actions', 'incident-summary', 'incident-answers', 'package']) byId(id).textContent = '';
  previewMessage(); show('intake');
}
function renderIncident() {
  byId('incident-summary').textContent = incident ? (incident.text || 'Help-only fictional incident; no message included.') : 'No incident kept in this session.';
  byId('incident-answers').textContent = incident ? keys.map(k => `${k}: ${incident.answers[k]}`).join(' · ') : '';
  byId('export').disabled = !incident; byId('delete').disabled = !incident;
  show('incident');
}
function addAction(title, text) {
  const article = document.createElement('article');
  const heading = document.createElement('h3'); heading.textContent = title;
  const body = document.createElement('p'); body.textContent = text;
  article.append(heading, body); byId('actions').append(article);
}
function renderGuidance() {
  byId('actions').replaceChildren();
  if (answers.paid === 'YES') addAction('Contact your bank and report promptly', 'Use independently verified bank channels. For financial cyber fraud, call 1930 or use the National Cyber Crime Reporting Portal. Do not wait to finish collecting evidence.');
  if (answers.secret === 'YES') addAction('Protect the affected account', 'Do not share more secrets. Use the account provider’s official channel; use a trusted device if the current device may be affected.');
  if (answers.installed === 'YES') addAction('Avoid sensitive activity on the affected device', 'Use another trusted device for official help. ScamShield cannot certify that a device is clean.');
  if (Object.values(answers).includes('UNKNOWN')) addAction('Check what happened', 'Not sure is different from no. Check whether money, account secrets or device access were involved; urgent help need not wait.');
  addAction('Verify through a separate official channel', 'Do not use contact details from the suspicious message.');
  if (answers.paid !== 'YES') addAction('Consider communication reporting', 'Sanchar Saathi/Chakshu handles suspected communications; financial loss or cybercrime needs the appropriate cybercrime route. Follow the current official categories.');
  addAction('Find official cybercrime reporting', 'The National Cyber Crime Reporting Portal is an official route. This prototype does not submit complaints.');
  show('guidance');
}
function renderPackage() {
  const summary = { type: 'Fictional study preview', summary: 'A fictional incident was reviewed.', exposure: incident.answers };
  if (byId('include-original').checked && incident.text) summary.originalFictionalMessage = incident.text;
  byId('package').textContent = JSON.stringify(summary, null, 2);
}
byId('scenario').onchange = event => { selected = event.target.value; reviewed = false; answers = {}; byId('answers').reset(); previewMessage(); };
byId('review').onclick = () => {
  reviewed = true;
  for (const id of ['band', 'explanation', 'limitation']) byId(id).textContent = scenarios[selected][id];
  show('result');
};
byId('home').onclick = () => show('intake');
byId('urgent').onclick = () => { reviewed = false; byId('answers').reset(); show('exposure'); };
byId('exposure-next').onclick = () => show('exposure');
byId('cancel').onclick = reset;
byId('reset').onclick = reset;
byId('answers').onsubmit = event => {
  event.preventDefault(); const form = new FormData(event.target);
  answers = Object.fromEntries(keys.map(key => [key, form.get(key)])); renderGuidance();
};
byId('edit-answers').onclick = () => show('exposure');
byId('keep').onclick = () => { incident = { text: reviewed ? scenarios[selected].text : null, answers: { ...answers } }; renderIncident(); };
byId('incidents').onclick = renderIncident;
byId('delete').onclick = () => { incident = null; byId('package').textContent = ''; renderIncident(); byId('status').textContent = 'Session incident removed.'; };
byId('export').onclick = () => {
  byId('include-original').checked = false; byId('include-original').disabled = !incident.text;
  byId('consent').checked = false; byId('finish').disabled = true;
  renderPackage(); show('export-preview');
};
byId('include-original').onchange = renderPackage;
byId('consent').onchange = event => { byId('finish').disabled = !event.target.checked; };
byId('finish').onclick = () => show('finished');
byId('back-incident').onclick = renderIncident;
byId('return-incident').onclick = renderIncident;
reset();
