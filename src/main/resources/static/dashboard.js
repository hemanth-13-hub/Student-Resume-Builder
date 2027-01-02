for (const time of document.querySelectorAll('time')) {
  time.textContent = new Date(time.dateTime).toLocaleString(undefined, {dateStyle:'medium', timeStyle:'short'});
}
const search = document.getElementById('draft-search');
if (search) {
  const rows = [...document.querySelectorAll('#saved .draft-list li')];
  search.hidden = false;
  search.addEventListener('input', () => {
    const term = search.value.trim().toLowerCase();
    for (const row of rows) {
      row.hidden = !row.querySelector('.draft-meta').textContent.toLowerCase().includes(term);
    }
    document.getElementById('no-match').hidden = rows.some(row => !row.hidden);
  });
}
