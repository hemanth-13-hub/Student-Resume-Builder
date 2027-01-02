const form = document.getElementById('details');
const paper = document.getElementById('paper');
const layout = document.getElementById('layout');
const requested = new URLSearchParams(location.search).get('layout');
if (Object.hasOwn(layouts, requested)) layout.value = requested;

function element(parent, tag, text = '', className = '') {
  const child = document.createElement(tag);
  child.textContent = text;
  child.className = className;
  parent.append(child);
  return child;
}

function validURL(text) {
  try {
    const url = new URL(text);
    return /^https?:$/.test(url.protocol) && !url.username && !url.password;
  } catch {
    return false;
  }
}

function addLink(parent, text) {
  if (!validURL(text)) return;
  const link = element(parent, 'a', text);
  link.href = text;
  link.target = '_blank';
  link.rel = 'noopener noreferrer';
}

function renderRows(section, group) {
  const fields = form.querySelectorAll('input[name^="' + group + '["][name$=".title"]');
  for (const field of fields) {
    const row = field.closest('fieldset');
    const value = key => row.querySelector('[name$=".' + key + '"]')?.value.trim() || '';
    const title = value('title'), subtitle = value('subtitle'), detail = value('description');
    const url = value('link');
    if (!title && !subtitle && !detail && !url) continue;
    const entry = element(section, 'div', '', 'resume-entry');
    if (title) element(entry, 'strong', title);
    if (subtitle) element(entry, 'p', subtitle);
    if (detail) element(entry, 'p', detail, 'experience');
    addLink(entry, url);
  }
}

function schedulePreview() {
  const data = new FormData(form);
  const get = name => data.get(name)?.trim() || '';
  for (const field of form.querySelectorAll('input[type=url]')) {
    const value = field.value.trim();
    const valid = field.name === 'github'
      ? /^https:\/\/github\.com\/[a-z0-9](?:[a-z0-9-]{0,37}[a-z0-9])?\/?$/i.test(value)
      : validURL(value);
    field.setCustomValidity(!value || valid ? '' : field.name === 'github'
      ? 'Use a profile like https://github.com/username.' : 'Enter a complete http or https link.');
  }
  for (const field of form.querySelectorAll('input')) {
    if (field.type !== 'url') field.setCustomValidity(field.required && !field.value.trim() ? 'Please fill in this field.' : '');
  }

  const sheet = document.createElement('article');
  sheet.className = 'sheet ' + layout.value;
  element(sheet, 'h1', get('name') || 'Your name');
  element(sheet, 'p', get('role') || 'Target role', 'role');
  const contact = element(sheet, 'div', '', 'contact');
  for (const key of ['email', 'phone', 'location']) {
    if (get(key)) element(contact, 'span', get(key));
  }
  for (const key of ['linkedin', 'portfolio', 'github']) addLink(contact, get(key));
  if (get('summary')) {
    element(sheet, 'h3', 'Summary');
    element(sheet, 'p', get('summary'), 'experience');
  }

  for (const title of layouts[layout.value]) {
    const section = document.createElement('section');
    element(section, 'h3', title);
    switch (title) {
      case 'Education':
        element(section, 'strong', get('college') || 'College or university');
        element(section, 'p', [get('program'), get('specialization'), get('graduation'),
          get('cgpa') && 'CGPA ' + get('cgpa')].filter(Boolean).join(' · '));
        renderRows(section, 'education');
        break;
      case 'Skills':
        if (get('technicalSkills')) element(section, 'p', 'Technical skills · ' + get('technicalSkills'));
        if (get('softSkills')) element(section, 'p', 'Soft skills · ' + get('softSkills'));
        break;
      case 'Projects':
        renderRows(section, 'projects');
        break;
      case 'Experience':
        if (get('experience')) element(section, 'p', get('experience'), 'experience');
        renderRows(section, 'jobs');
        break;
      case 'Certifications':
        renderRows(section, 'certificates');
        break;
      case 'Achievements':
        if (get('achievements')) element(section, 'p', get('achievements'), 'experience');
        break;
    }
    if (section.childElementCount > 1) sheet.append(section);
  }
  paper.replaceChildren(sheet);
}

form.addEventListener('submit', event => {
  event.preventDefault();
  schedulePreview();
  if (form.reportValidity()) window.print();
});
layout.addEventListener('change', () => history.replaceState(null, '', '?layout=' + layout.value));
schedulePreview();
for (const button of document.querySelectorAll('.full-preview, button[form="details"]')) button.disabled = false;
