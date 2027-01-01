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
