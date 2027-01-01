// Shared by the Java and browser editions. Each supplies form and schedulePreview().
function numberEntries(group) {
  const rows = group.querySelectorAll('fieldset');
  rows.forEach((row, index) => {
    row.querySelector('legend').textContent = group.dataset.item + ' ' + (index + 1);
    row.querySelector('.remove-entry').hidden = rows.length === 1;
    for (const field of row.querySelectorAll('[name]')) {
      field.name = field.name.replace(/\[\d+\]/, '[' + index + ']');
    }
  });
}

function appendEntry(group) {
  const row = group.querySelector('fieldset').cloneNode(true);
  for (const field of row.querySelectorAll('[name]')) field.value = '';
  group.querySelector('.add-entry').before(row);
  numberEntries(group);
  return row;
}

for (const group of form.querySelectorAll('.entries')) {
  const addButton = group.querySelector('.add-entry');
  numberEntries(group);
  addButton.addEventListener('click', () => {
    appendEntry(group).querySelector('input').focus();
  });
  group.addEventListener('click', event => {
    if (!event.target.matches('.remove-entry')) return;
    event.target.closest('fieldset').remove();
    numberEntries(group);
    addButton.focus();
    schedulePreview();
  });
}

// Reveal a collapsed section before the browser focuses an invalid field.
form.addEventListener('invalid', event => {
  const section = event.target.closest('details');
  if (section) section.open = true;
}, true);
form.addEventListener('input', schedulePreview);
form.addEventListener('change', schedulePreview);
window.addEventListener('pageshow', schedulePreview);
