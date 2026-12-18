/* TaskFlow app.js */
function toggleSidebar() {
  const sb = document.getElementById('sidebar');
  if (sb) sb.classList.toggle('open');
}
function toggleTheme() {
  document.body.classList.toggle('dark');
  const dark = document.body.classList.contains('dark');
  localStorage.setItem('tf-theme', dark ? 'dark' : 'light');
  const icon = document.getElementById('themeIcon');
  if (icon) icon.className = dark ? 'fa-solid fa-sun' : 'fa-solid fa-moon';
}
(function initTheme(){
  if (localStorage.getItem('tf-theme') === 'dark') {
    document.body.classList.add('dark');
    const icon = document.getElementById('themeIcon');
    if (icon) icon.className = 'fa-solid fa-sun';
  }
})();
function updateClock() {
  const el = document.getElementById('topbarClock');
  if (!el) return;
  const now = new Date();
  el.textContent = now.toLocaleString(undefined, {weekday:'short', month:'short', day:'numeric', year:'numeric', hour:'2-digit', minute:'2-digit'});
}
setInterval(updateClock, 1000);
document.addEventListener('DOMContentLoaded', updateClock);

function confirmAction(formId, message) {
  if (confirm(message || 'Are you sure?')) {
    const f = document.getElementById(formId);
    if (f) f.submit();
  }
  return false;
}

async function refreshRunningBadges() {
  try {
    const res = await fetch('/executions/api/running', {headers: {'Accept':'application/json'}});
    if (!res.ok) return;
    const data = await res.json();
    const badge = document.getElementById('liveRunningCount');
    if (badge) badge.textContent = data.length;
  } catch (e) { /* ignore */ }
}
document.addEventListener('DOMContentLoaded', () => {
  refreshRunningBadges();
  setInterval(refreshRunningBadges, 10000);
});

function describeCronInput(inputId, targetId) {
  const input = document.getElementById(inputId);
  const target = document.getElementById(targetId);
  if (!input || !target) return;
  const run = async () => {
    const expr = input.value.trim();
    if (!expr) { target.innerHTML = '<span class="text-muted">Enter a cron expression to see a human-readable description.</span>'; return; }
    try {
      const res = await fetch('/jobs/api/cron/describe?expr=' + encodeURIComponent(expr));
      const data = await res.json();
      if (data.valid) {
        target.innerHTML = '<span style="color:#059669;font-weight:600;"><i class="fa-solid fa-circle-check me-1"></i>' + data.description + '</span>' +
          (data.next ? '<span class="text-muted ms-2">Next: ' + data.next.replace('T',' ') + '</span>' : '');
      } else {
        target.innerHTML = '<span style="color:#DC2626;font-weight:600;"><i class="fa-solid fa-circle-xmark me-1"></i>Invalid cron expression</span>';
      }
    } catch (e) { target.innerHTML = ''; }
  };
  input.addEventListener('input', run);
  run();
}
