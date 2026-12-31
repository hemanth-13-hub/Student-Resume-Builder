// Keep the original input as the submitted value, including for custom entries.
function createPicker(id, prompt) {
  const input = document.getElementById(id);
  const label = input.labels[0];
  const required = input.required;
  const select = document.createElement('select');
  select.id = id + '-choice';
  select.required = required;
  select.autocomplete = 'off';
  input.before(select);
  label.htmlFor = select.id;
  input.setAttribute('aria-label', input.placeholder);

  function syncInput() {
    const custom = select.value === 'Other';
    input.hidden = !custom;
    input.required = custom && required;
    if (!custom) input.value = select.value;
  }

  function populate(options, value = '', waiting = false) {
    select.disabled = waiting;
    select.replaceChildren(new Option(waiting ? 'Choose a program first' : prompt, ''));
    for (const option of options) select.add(new Option(option, option));
    select.add(new Option('Other', 'Other'));
    select.value = value && !options.includes(value) ? 'Other' : value;
    input.value = value;
    syncInput();
  }

  select.addEventListener('change', () => {
    input.value = '';
    syncInput();
  });
  return { input, select, populate };
}

const program = createPicker('program', 'Choose a program');
const specialization = createPicker('specialization', 'Skip or choose a specialization');
const role = createPicker('role', 'Choose a target role');

function showTip() {
  const title = role.input.value.trim();
  document.getElementById('role-tip').textContent = Object.hasOwn(roleTips, title) ? roleTips[title] : '';
}
role.select.addEventListener('change', showTip);
role.input.addEventListener('input', showTip);

function updateRoles(previousRole = '') {
  const subjects = programs[program.select.value] ?? {};
  const matching = subjects[specialization.select.value] ?? Object.values(subjects).flat();
  role.populate([...new Set(matching)], previousRole, !program.select.value);
  showTip();
}

function updateProgram(previousSubject = '', previousRole = '') {
  const subjects = programs[program.select.value] ?? {};
  specialization.populate(Object.keys(subjects).sort(), previousSubject, !program.select.value);
  updateRoles(previousRole);
}

program.select.addEventListener('change', () => updateProgram());
specialization.select.addEventListener('change', () => updateRoles());

// Rebuild the dropdowns from Thymeleaf values or the browser's restored form.
function restoreDraft() {
  program.populate(Object.keys(programs), program.input.value);
  updateProgram(specialization.input.value, role.input.value);
}

restoreDraft();
window.addEventListener('pageshow', restoreDraft);
