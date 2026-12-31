(() => {
  const form = document.getElementById('review-form');
  const text = form.elements.revised;
  const approval = form.elements.confirmed;
  const status = document.getElementById('edit-status');
  const pairs = document.querySelectorAll('.edit-pair');
  function refresh() {
    const lines = text.value.split('\n');
    text.setCustomValidity(lines.length > 500 ? 'Use up to 500 lines.'
      : !text.value.trim() ? 'Enter your résumé text.' : '');
    for (const pair of pairs) {
      const button = pair.querySelector('button');
      button.hidden = false;
      button.disabled = !lines.includes(pair.querySelector('del').textContent);
      button.textContent = button.disabled ? 'Original line changed' : 'Apply change';
    }
  }
  text.addEventListener('input', () => {
    approval.checked = false;
    if (status) status.textContent = '';
    refresh();
  });
  for (const pair of pairs) {
    pair.querySelector('button').addEventListener('click', () => {
      const before = pair.querySelector('del').textContent;
      const after = pair.querySelector('ins').textContent;
      // Never overwrite a line the student has already changed.
      const lines = text.value.split('\n');
      const index = lines.indexOf(before);
      if (index < 0) return;
      if (text.value.length - before.length + after.length > text.maxLength) {
        status.textContent = 'Shorten the text before applying this change.';
        return;
      }
      lines[index] = after;
      text.value = lines.join('\n');
      text.dispatchEvent(new Event('input'));
      status.textContent = 'Updated line ' + (index + 1) + '. Review your copy before downloading.';
    });
  }
  refresh();
})();
