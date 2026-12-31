const form = document.getElementById('details');
const paper = document.getElementById('paper');
const statusMessage = document.getElementById('preview-status');
const saveStatus = document.getElementById('save-status');
let timer;
let pending;

// Only the latest form state should update the preview, even on a slow connection.
function schedulePreview(event) {
  if (saveStatus && event?.type !== 'pageshow') saveStatus.textContent = 'Unsaved changes';
  if (event?.target.name === 'draftTitle') return;
  clearTimeout(timer);
  pending?.abort();
  timer = setTimeout(refreshPreview, 300);
}

async function refreshPreview() {
  const request = new AbortController();
  pending = request;
  try {
    const response = await fetch('/preview/live', {
      method: 'POST',
      body: new URLSearchParams(new FormData(form)),
      signal: request.signal,
      redirect: 'error'
    });
    if (!response.ok) {
      statusMessage.textContent = response.status === 403
        ? 'Your session expired. Sign in again to update the preview.'
        : 'Preview unavailable. Edit a field to try again.';
      return;
    }
    const html = await response.text();
    if (request.signal.aborted) return;
    // The same Thymeleaf fragment escapes student text in both previews.
    paper.innerHTML = html;
    statusMessage.textContent = '';
  } catch (error) {
    if (!request.signal.aborted) statusMessage.textContent = 'Could not refresh the preview. Check your connection.';
  }
}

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
