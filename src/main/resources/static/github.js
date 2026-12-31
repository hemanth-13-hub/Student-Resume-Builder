(() => {
  const byId = id => document.getElementById(id);
  const panel = byId('github-panel');
  const section = panel.closest('details');
  const group = section.querySelector('.entries');
  const connect = byId('github-connect');
  const message = byId('github-message');
  const start = byId('github-start');
  const disconnect = byId('github-disconnect');
  const useProfile = byId('github-use');
  const retry = byId('github-retry');
  const choices = byId('github-choices');
  const select = byId('github-repo');
  const more = byId('github-more');
  const review = byId('project-review');
  let projects = [];
  let page = 0;
  let connecting = false;
  let busy = false;

  async function load(next = 1) {
    if (busy) return;
    busy = true;
    panel.hidden = false;
    message.textContent = 'Checking GitHub…';
    useProfile.hidden = true;
    choices.hidden = start.hidden = retry.hidden = disconnect.hidden = true;
    try {
      const response = await fetch('/github/projects?page=' + next, {redirect: 'error'});
      if (!response.ok) {
        disconnect.hidden = response.status !== 502;
        throw new Error();
      }
      const data = await response.json();
      if (!data.login) {
        start.hidden = !data.configured;
        message.textContent = data.configured
          ? 'Connect in a new tab to choose your public repositories. No private repositories or write access.'
          : 'GitHub connection is not configured. You can still paste a repository link below.';
        return;
      }
      connecting = false;
      disconnect.hidden = false;
      useProfile.hidden = false;
      useProfile.textContent = 'Use connected profile';
      useProfile.onclick = () => {
        const input = byId('github');
        const url = 'https://github.com/' + data.login;
        if (input.value && input.value !== url && !window.confirm('Replace the GitHub profile on this résumé?')) return;
        input.value = url;
        input.dispatchEvent(new Event('input', {bubbles: true}));
        useProfile.textContent = 'Profile added';
      };
      page = next;
      if (page === 1) {
        projects = [];
        select.replaceChildren();
      }
      for (const project of data.projects) {
        if (projects.some(item => item.link === project.link)) continue;
        select.add(new Option(project.name, String(projects.length)));
        projects.push(project);
      }
      choices.hidden = !projects.length && !data.more;
      byId('github-review').disabled = !projects.length;
      more.hidden = !data.more;
      message.textContent = 'Connected as @' + data.login + (projects.length
        ? '. Choose a repository to review.' : '. No public repositories found.');
    } catch {
      message.textContent = 'Could not load repositories. Try again later or enter your project manually.';
      retry.hidden = false;
    } finally {
      busy = false;
    }
  }

  section.addEventListener('toggle', () => {
    if (section.open && panel.hidden) load();
  });
  if (section.open) load();
  retry.onclick = () => load();
  more.onclick = () => load(page + 1);
  connect.addEventListener('submit', () => {
    connecting = true;
    retry.hidden = false;
    message.textContent = 'Finish connecting in the GitHub tab, then return here and refresh.';
  });
  window.addEventListener('focus', () => {
    if (connecting) load();
  });

  disconnect.onclick = async () => {
    if (!window.confirm('Disconnect GitHub? Projects already added to résumés will stay there.')) return;
    disconnect.disabled = true;
    try {
      const response = await fetch('/github/disconnect', {
        method: 'POST', body: new URLSearchParams(new FormData(connect)), redirect: 'error'
      });
      if (!response.ok) throw new Error();
      projects = [];
      select.replaceChildren();
      connecting = false;
      await load();
    } catch {
      message.textContent = 'Could not disconnect. Please try again.';
    } finally {
      disconnect.disabled = false;
    }
  };

  byId('github-review').onclick = () => {
    const project = projects[select.selectedIndex];
    byId('review-name').value = project.name;
    byId('review-language').value = project.language ?? '';
    byId('review-description').value = project.description ?? '';
    byId('review-link').href = project.link;
    byId('review-link').textContent = project.link;
    byId('review-error').textContent = '';
    review.showModal();
  };
  byId('review-cancel').onclick = () => review.close();
  byId('review-add').onclick = () => {
    const title = byId('review-name').value.trim();
    const link = byId('review-link').href;
    if (!title) {
      byId('review-error').textContent = 'Enter a project name.';
      return;
    }
    const existing = [...group.querySelectorAll('input[type="url"]')];
    if (existing.some(input => input.value.trim().replace(/\/$/, '').toLowerCase() === link.toLowerCase())) {
      byId('review-error').textContent = 'This project is already in your résumé.';
      return;
    }
    // Reuse only a completely empty row. Never replace a student's manual work.
    const empty = [...group.querySelectorAll('fieldset')].find(row =>
      [...row.querySelectorAll('[name]')].every(field => !field.value.trim()));
    const row = empty ?? appendEntry(group);
    const name = row.querySelector('[name$=".title"]');
    name.value = title;
    row.querySelector('[name$=".subtitle"]').value = byId('review-language').value;
    row.querySelector('[name$=".description"]').value = byId('review-description').value;
    row.querySelector('[name$=".link"]').value = link;
    review.close();
    name.focus();
    schedulePreview();
  };
})();
