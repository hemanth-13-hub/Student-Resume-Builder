// Shared by the server-rendered gallery and the account-free export.
const $ = selector => document.querySelector(selector);
const all = selector => [...document.querySelectorAll(selector)];
const samples = all('.papers [data-sample]');
const reduced = matchMedia('(prefers-reduced-motion: reduce)');
const base = $('.intro .builder-link').getAttribute('href').split('?')[0];
// The two carousels use this order, even with markup from an older server.
const palettes = {
  CLASSIC:     {name:'Midnight Emerald',            night:'#071d16', tone:'#5ebe97', glow:'#2e7d5b'},
  ENGINEERING: {name:'Arctic Ice',                  night:'#061b2d', tone:'#adf2ff', glow:'#3dbcff'},
  EDITORIAL:   {name:'Sunset Coral',                night:'#2d1113', tone:'#ff9480', glow:'#ff5942'},
  MODERN:      {name:'Amethyst',                    night:'#1b0d31', tone:'#c296ff', glow:'#9742f6'},
  CLINICAL:    {name:'Pistachio',                   night:'#12220f', tone:'#c3ef98', glow:'#84c950'},
  BUSINESS:    {name:'Champagne Gold',              night:'#251c0d', tone:'#ffe1a1', glow:'#e3a647'},
  RESEARCH:    {name:'Lavender',                    night:'#191838', tone:'#e1d5ff', glow:'#a79afc'},
  PORTFOLIO:   {name:'Sunset Coral + Champagne Gold', night:'#30180e', tone:'#ffcb86', glow:'#ff7259'}
};
const order = Object.keys(palettes);
const choices = all('.choices a').sort((a,b) => order.indexOf(a.dataset.layout) - order.indexOf(b.dataset.layout));
const cards = choices.map(choice => $('.deck button[data-key="' + choice.dataset.layout + '"]'));
$('.choices').append(...choices);
$('.deck').append(...cards);
const themes = choices.map(choice => palettes[choice.dataset.layout] ?? palettes.CLASSIC);
const descriptions = {
  CLASSIC: 'Education first, with a serif name and green headings.',
  ENGINEERING: 'Lead with technical skills and project results.',
  EDITORIAL: 'A centered headline and serif type introduce your education.',
  MODERN: 'Clean type and blue section headings highlight your education and skills.',
  CLINICAL: 'Start with your education, certifications and clinical experience.',
  BUSINESS: 'Put work experience and achievements first.',
  RESEARCH: 'Show education, research projects and achievements together.',
  PORTFOLIO: 'Lead with your projects, skills and achievements.'
};
// Three lines on the desktop. The first two phrases share a line on a phone.
const headlines = {
  CLASSIC: ['Your first', 'résumé,', 'made simple.'],
  ENGINEERING: ['Show what', 'you built', 'and how.'],
  EDITORIAL: ['Your story,', 'in your', 'own words.'],
  MODERN: ['Your skills,', 'clear at', 'a glance.'],
  CLINICAL: ['Show how', 'you care', 'for patients.'],
  BUSINESS: ['Make your', 'results', 'stand out.'],
  RESEARCH: ['From a', 'question', 'to a finding.'],
  PORTFOLIO: ['Put your', 'best work', 'up front.']
};
const words = document.createElement('span');
words.className = 'headline-words';
const phrases = ['span','span','em'].map(tag => document.createElement(tag));
words.append(phrases[0], ' ', phrases[1], ' ', document.createElement('br'), phrases[2]);
$('.intro h1').replaceChildren(words);

let active = Math.max(0, choices.findIndex(link => link.search === location.search ||
  (!location.search && link.getAttribute('aria-current') === 'true')));
let scene, energy;
const title = $('.backtype');
const sampleFor = key => samples.find(sample => sample.dataset.sample === key) || samples[0];
const ring = i => (i + choices.length) % choices.length;
const clamp = n => Math.min(1, Math.max(0,n));

// The preview, gallery and countdown restart together after a manual pick.
const rotationMs = 5000;
const turnMs = 1250;
const controls = all('.autoplay');
let paused = reduced.matches;
let timer;
function scheduleRotation() {
  clearTimeout(timer);
  const label = paused ? 'Play template slideshow' : 'Pause template slideshow';
  const running = !paused && !document.hidden && !$('dialog[open]');
  for (const button of controls) {
    button.hidden = false;
    button.classList.toggle('paused', paused);
    button.setAttribute('aria-label', label);
    button.title = label;
    const countdown = button.querySelector('circle');
    for (const animation of countdown.getAnimations()) animation.cancel();
    if (running && !reduced.matches) {
      countdown.animate([{strokeDashoffset:100}, {strokeDashoffset:0}], rotationMs);
    }
  }
  if (running) timer = setTimeout(() => select(active+1, 1, 'auto'), rotationMs);
}
for (const button of controls) {
  button.onclick = () => { paused = !paused; scheduleRotation(); };
}

function select(index, direction, source = 'manual') {
  const previous = active;
  active = ring(index);
  const choice = choices[active];
  const name = choice.getAttribute('aria-label');
  const key = choice.dataset.layout;
  const next = sampleFor(key);
  const theme = themes[active];
  document.body.dataset.theme = theme.name;
  document.body.style.setProperty('--night', theme.night);
  document.body.style.setProperty('--tone', theme.tone);
  document.body.style.setProperty('--glow', theme.glow);
  for (const sample of samples) sample.hidden = sample !== next;
  next.className = 'sheet ' + key;
  for (const item of choices) item.setAttribute('aria-current', String(item === choice));
  for (const link of all('.builder-link')) link.href = base + choice.search;
  if ($('.register-link')) $('.register-link').href = '/register' + choice.search;
  const live = source === 'auto' ? 'off' : 'polite';
  $('#current').parentElement.setAttribute('aria-live', live);
  $('#chosen').setAttribute('aria-live', live);
  $('#current').textContent = $('#chosen').textContent = name;
  $('#description').textContent = descriptions[key];
  phrases.forEach((part,i) => { part.textContent = headlines[key][i]; });
  title.replaceChildren();
  for (const word of name.split(' ')) {
    const line = document.createElement('span');
    line.textContent = word;
    title.append(line);
  }
  title.classList.toggle('one', !name.includes(' '));
  title.classList.toggle('long', name.length > 9 && !name.includes(' '));
  if (source !== 'initial' && previous !== active && !reduced.matches) {
    title.animate([
      {opacity:0, translate:(direction*42)+'px 20px', filter:'blur(12px)', scale:'.86'},
      {opacity:1, translate:'0 0', filter:'blur(0)', scale:'1'}
    ], {duration:650,easing:'cubic-bezier(.16,.68,.29,1)'});
  }
  cards.forEach((button,i) => {
    button.setAttribute('aria-pressed', String(i === active));
    const relative = ring(i-active);
    const offset = relative > 4 ? relative-8 : relative;
    button.style.setProperty('--d', offset);
    button.style.setProperty('--depth', Math.abs(offset));
  });
  if (source === 'manual') history.replaceState(null, '', choice.search + location.hash);
  scene?.choose(active, direction);
  if (source !== 'initial') scheduleRotation();
}

function jump(i) {
  select(i, ring(i-active) <= 4 ? 1 : -1);
}
function previous() { select(active-1, -1); }
function next() { select(active+1, 1); }
$('#previous').onclick = $('.back').onclick = previous;
$('#next').onclick = $('.forward').onclick = next;
for (const button of all('[data-dialog]')) {
  const dialog = document.getElementById(button.dataset.dialog);
  button.onclick = () => { dialog.showModal(); scheduleRotation(); };
  dialog.addEventListener('close', scheduleRotation);
}
choices.forEach((link, i) => {
  link.onclick = event => { event.preventDefault(); jump(i); };
  cards[i].onclick = () => jump(i);
  const sheet = sampleFor(link.dataset.layout).cloneNode(true);
  sheet.hidden = false;
  sheet.removeAttribute('data-sample');
  sheet.setAttribute('aria-hidden','true');
  sheet.className = 'sheet ' + link.dataset.layout;
  cards[i].querySelector('.mini').append(sheet);
});
select(active, 1, 'initial');
for (const area of [$('#templates'),$('.collection-scene')]) {
  let start;
  area.addEventListener('pointerdown', event => {
    if (event.isPrimary) start = [event.clientX, event.clientY];
  });
  area.addEventListener('pointercancel', () => { start = null; });
  area.addEventListener('pointerup', event => {
    if (!start) return;
    const dx = event.clientX-start[0], dy = event.clientY-start[1];
    start = null;
    if (Math.abs(dx) < 44 || Math.abs(dy) >= Math.abs(dx)) return;
    if (dx > 0) previous(); else next();
    const cancel = click => { click.stopImmediatePropagation(); click.preventDefault(); };
    area.addEventListener('click',cancel,{capture:true,once:true});
    setTimeout(()=>area.removeEventListener('click',cancel,true),350);
  });
}
for (const area of [$('#templates'), $('#collection')]) {
  area.addEventListener('keydown', event => {
    if (event.key === 'ArrowLeft') previous();
    if (event.key === 'ArrowRight') next();
  });
}

// The page uses native scrolling. Each pose is a function of position, in both directions.
const intro = $('.intro'), stage = $('#templates'), collection = $('#collection'), guide = $('#guide');
const plane = $('.flight').cloneNode(true);
$('.finale').append(plane);
for (const [i,step] of all('#guide li').entries()) {
  const art = document.createElement('div');
  art.className = 'illustration';
  art.setAttribute('aria-hidden','true');
  art.append(document.createElement('i'), document.createElement('i'), document.createElement('i'));
  if (i === 1) {
    const pencil = $('.pencil').cloneNode(true);
    pencil.querySelector('linearGradient').id = 'ferrule2';
    pencil.querySelectorAll('[fill="url(#ferrule)"]').forEach(s => s.setAttribute('fill','url(#ferrule2)'));
    art.append(pencil);
  }
  step.prepend(art);
}
const deck = $('.deck'), textPath = $('.ribbon textPath'), finale = $('.finale');
let previousReveal;
function scrollPose() {
  const progress = element => clamp(1-element.getBoundingClientRect().top / innerHeight);
  // On phones the intro precedes the paper. Only move the camera as the paper scrolls away.
  const travel = reduced.matches ? 0 : clamp(-stage.getBoundingClientRect().top / stage.offsetHeight);
  const reveal = reduced.matches ? 1 : progress(collection);
  const how = reduced.matches ? 1 : progress(guide);
  const rise = reduced.matches ? 1 : progress(finale);
  intro.style.translate = '0 ' + (innerWidth>760 ? travel*72 : 0) + 'px';
  title.style.translate = '0 ' + travel*95 + 'px';
  if (reveal !== previousReveal) {
    deck.style.setProperty('--reveal', reveal);
    textPath.setAttribute('startOffset', -reveal*27 + '%');
    previousReveal = reveal;
  }
  guide.style.setProperty('--steps',how);
  finale.style.setProperty('--rise',rise);
  scene?.scroll(travel);
}
window.addEventListener('scroll',scrollPose,{passive:true});
window.addEventListener('resize',scrollPose);
scrollPose();

const loader = $('#loader');
function progress(value) {
  loader.querySelector('circle').style.strokeDashoffset = 100-value;
  loader.querySelector('strong').textContent = value + '%';
}
function fallback() {
  loader.hidden = true;
  document.body.classList.remove('ready');
  energy?.stop();
  energy = null;
  scene?.stop();
  scene = null;
}
async function start() {
  if (reduced.matches || !window.WebGL2RenderingContext) return;
  loader.hidden = false;
  progress(0);
  const timeout = setTimeout(() => { loader.hidden = true; }, 3500);
  try {
    const module = await import('./scene.js');
    progress(25);
    await document.fonts.ready;
    progress(35);
    scene = await module.createScene($('#scene'), cards, themes, () => active, progress, turnMs);
    if (reduced.matches) return fallback();
    document.body.classList.add('ready');
    scrollPose();
    progress(100);
    loader.animate([{opacity:1},{opacity:0, transform:'scale(1.2)'}],{duration:330})
      .finished.then(() => { loader.hidden = true; });
    // Keep the preview and its controls usable even if a second GL context is unavailable.
    import('./energy.js').then(({createEnergy}) => {
      if (scene && !reduced.matches) energy = createEnergy(scene.palette);
    }).catch(error => console.info('Using the lightweight gallery background.', error.message));
  } catch (error) {
    fallback();
    console.info('Using accessible HTML preview.', error.message);
  } finally {
    clearTimeout(timeout);
  }
}
$('#scene').addEventListener('webglcontextlost',fallback);
reduced.addEventListener('change', () => {
  if (reduced.matches) { paused = true; fallback(); }
  else if (!scene) start();
  scrollPose();
  scheduleRotation();
});
document.addEventListener('visibilitychange', scheduleRotation);
start().then(scheduleRotation);
