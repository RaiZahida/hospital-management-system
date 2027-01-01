const $ = id => document.getElementById(id);
const START = [['Book an appointment', 'Book an appointment'], ['My appointments and bills', 'Show my appointments'], ['Our doctors', 'Show me the doctors']];
const LOST = 'No connection. Please try again. In an emergency, call 1122.';
let session = '';  // the server gives one when the chat opens

const post = (path, data) => fetch(path, {method: 'POST', body: new URLSearchParams(data)});
const scrollDown = () => { $('log').scrollTop = $('log').scrollHeight; };

async function openChat(firstMessage) {
  $('panel').hidden = false; $('open').hidden = true; $('open').setAttribute('aria-expanded', 'true');
  $('text').focus();
  if (!session) {
    let hello;
    try { [session, hello] = (await (await post('/chat/start', {})).text()).split('\n'); } catch { add(LOST, 'bot'); return; }
    add(hello, 'bot');
    if (!firstMessage) addChoices(START);
  }
  if (firstMessage) say(firstMessage);
}

function closeChat() {
  $('panel').hidden = true; $('open').hidden = false; $('open').setAttribute('aria-expanded', 'false');
  $('open').focus();
}

$('open').onclick = () => openChat();
$('close').onclick = closeChat;
document.addEventListener('keydown', event => { if (event.key === 'Escape' && !$('panel').hidden) closeChat(); });
// Buttons on the page, such as "Book" under a doctor
document.addEventListener('click', event => {
  const button = event.target.closest('[data-say]');
  if (button) openChat(button.dataset.say);
});

// Shows the new name, appointments and bills without closing the chat
async function refreshPage() {
  try {
    const fresh = new DOMParser().parseFromString(await (await fetch(location.pathname)).text(), 'text/html');
    for (const part of ['header nav', '#visits']) {
      if (document.querySelector(part)) document.querySelector(part).replaceWith(fresh.querySelector(part));
    }
  } catch { /* the page still works, it only shows the old details */ }
}

function add(text, who) {
  const box = document.createElement('div');
  box.className = 'msg ' + who; box.textContent = text;
  $('log').append(box); scrollDown();
  return box;
}

// Shows buttons under a reply. Each choice is [words on the button, message to send].
function addChoices(choices) {
  if (!choices.length) return;
  const row = document.createElement('div'); row.className = 'choices';
  for (const [label, message] of choices) {
    const button = document.createElement('button');
    button.textContent = label; button.onclick = () => say(message, label); row.append(button);
  }
  $('log').append(row); scrollDown();
}

// Lines like "1) 10:00 AM" and "- Dr. Maryam: skin" become buttons
function showReply(box, text) {
  const needsSignIn = text.startsWith('[sign-in]');
  const choices = [], rest = [];
  for (const line of text.replace('[sign-in]', '').split('\n')) {
    const time = line.match(/^(\d)\) (.+)$/), doctor = line.match(/^- (Dr\. [^:]+): (.+)$/);
    if (time) choices.push([time[2], time[1]]);
    else if (doctor) choices.push([doctor[1] + ' (' + doctor[2] + ')', doctor[1]]);
    else rest.push(line);
  }
  box.textContent = rest.join('\n');
  addChoices(choices);
  if (text.startsWith('Booked:')) {
    box.classList.add('good');
    if ($('visits')) refreshPage();
    else {
      const row = document.createElement('div'); row.className = 'choices';
      row.innerHTML = '<a href="/my">See my appointments and bills</a>'; $('log').append(row);
    }
  }
  if (needsSignIn) addSignIn();
  scrollDown();
}

function addSignIn() {
  const form = signInForm(text => {
    const [hello, ...reply] = text.split('\n');
    form.remove(); add(hello, 'bot'); showReply(add('', 'bot'), reply.join('\n')); $('text').focus();
    refreshPage();
  });
  $('log').append(form); scrollDown(); form.querySelector('input').focus({preventScroll: true});
}

// The small form for "I have a Patient ID" and "I am new". It is used in the chat and on My appointments.
function signInForm(onDone, inChat = true) {
  const form = document.createElement('form'); form.className = 'sign';
  form.innerHTML = `<div class="tabs"><button type="button" aria-pressed="true">I have a Patient ID</button><button type="button" aria-pressed="false">I am new</button></div>
    <div class="known"><label>Patient ID<input name="id" placeholder="P002" autocomplete="off"></label></div>
    <div class="new" hidden><label>Full name<input name="name" autocomplete="name"></label><label>Age<input name="age" inputmode="numeric"></label></div>
    <label>Phone number<input name="phone" type="tel" placeholder="03XXXXXXXXX" autocomplete="tel"></label>
    <button class="button">Continue</button><p class="error" role="alert"></p>`;
  const [known, fresh] = form.querySelectorAll('.tabs button');
  const choose = isNew => {
    known.setAttribute('aria-pressed', !isNew); fresh.setAttribute('aria-pressed', isNew);
    form.querySelector('.known').hidden = isNew; form.querySelector('.new').hidden = !isNew;
    form.querySelector('.error').textContent = ''; scrollDown();
  };
  known.onclick = () => choose(false); fresh.onclick = () => choose(true);
  form.onsubmit = async event => {
    event.preventDefault();
    const isNew = fresh.getAttribute('aria-pressed') === 'true', button = form.querySelector('.button');
    button.disabled = true;
    try {
      const answer = await post(isNew ? '/chat/register' : '/chat/signin',
        {...Object.fromEntries(new FormData(form)), session: inChat ? session : ''});
      const text = await answer.text();
      if (answer.ok) onDone(text);
      else { form.querySelector('.error').textContent = text; scrollDown(); }
    } catch { form.querySelector('.error').textContent = LOST; }
    button.disabled = false;
  };
  return form;
}
if ($('signin')) $('signin').append(signInForm(() => location.reload(), false));

async function say(message, label = message) {
  if ($('send').disabled || !session) return;
  document.querySelectorAll('.choices, .sign').forEach(old => old.remove());
  add(label, 'me'); $('send').disabled = true;
  const box = add('Typing...', 'bot');
  $('text').focus();
  try { showReply(box, await (await post('/chat/message', {session, message})).text()); }
  catch { box.textContent = LOST; }
  $('send').disabled = false;
}

$('form').onsubmit = event => {
  event.preventDefault();
  const message = $('text').value.trim();
  if (message && !$('send').disabled) { $('text').value = ''; say(message); }
};
