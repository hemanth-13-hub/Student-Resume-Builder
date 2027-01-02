import {extract} from './reader.js';

const picker = document.querySelector('#local-file');
const form = picker.form;
const text = form.elements.resume;
const status = document.querySelector('#read-status');
const submit = form.querySelector('button.action');
document.querySelector('#local-upload').hidden = false;

// The picker has no name. Only text explicitly submitted by the student is sent.
picker.addEventListener('change', async () => {
  const file = picker.files[0];
  picker.value = '';
  if (!file) return;
  if (text.value.trim() && !confirm('Replace the current résumé text with text from this file?')) return;
  picker.disabled = text.readOnly = submit.disabled = true;
  status.textContent = 'Reading your résumé on this device…';
  try {
    const result = await extract(file, new AbortController().signal);
    if (result.text.length > text.maxLength) throw Error('Use up to 20,000 characters of résumé text.');
    text.value = result.text;
    const warnings = [];
    if (result.tables) warnings.push('tables');
    if (result.boxes) warnings.push('text boxes');
    if (result.columns) warnings.push('multiple columns');
    status.textContent = warnings.length
      ? 'Check the reading order. This document contains ' + warnings.join(', ') + '.'
      : 'Text ready. Review it below before checking your score.';
  } catch (error) {
    status.textContent = error.message || 'Please paste your résumé text instead.';
  } finally {
    picker.disabled = text.readOnly = submit.disabled = false;
  }
});
