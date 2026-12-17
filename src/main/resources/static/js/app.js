async function api(url, options) {
  options = options || {};
  const headers = Object.assign({ 'Content-Type': 'application/json' }, options.headers || {});
  const method = String(options.method || 'GET').toUpperCase();
  if (['POST', 'PUT', 'PATCH', 'DELETE'].includes(method)) {
    const token = document.querySelector('meta[name="_csrf"]');
    const header = document.querySelector('meta[name="_csrf_header"]');
    if (token && header) headers[header.content] = token.content;
  }
  const res = await fetch(url, Object.assign({}, options, { headers, credentials: 'same-origin' }));
  if (res.redirected && res.url.indexOf('/login') >= 0) { location.href = '/login'; throw new Error('Session expired'); }
  const text = await res.text();
  let data = null;
  if (text) { try { data = JSON.parse(text); } catch (e) { data = text; } }
  if (!res.ok) {
    const m = (data && data.message) || (res.status === 403 ? 'You do not have permission for this action' : 'Request failed (' + res.status + ')');
    throw new Error(m);
  }
  return data;
}
function money(n) { return '₹' + Number(n || 0).toFixed(2); }
function esc(s) {
  return String(s == null ? '' : s).replace(/[&<>"']/g, function (c) {
    return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c];
  });
}
function badge(status) {
  const colors = { EXPIRED: 'red', CRITICAL: 'orange', WARNING: 'yellow', SAFE: 'green', NO_STOCK: 'grey' };
  return '<span class="badge ' + (colors[status] || 'grey') + '">' + esc(String(status).replace('_', ' ')) + '</span>';
}
function showMsg(el, text, ok) { el.className = 'msg ' + (ok ? 'ok' : 'err'); el.textContent = text; }
function today() { return new Date().toISOString().slice(0, 10); }
function emptyRow(cols, text) { return '<tr><td colspan="' + cols + '" class="muted">' + esc(text) + '</td></tr>'; }

document.addEventListener('DOMContentLoaded', function () {
  fetch('/api/store/current', { credentials: 'same-origin' }).then(function (r) {
    if (!r.ok) return null;
    return r.json();
  }).then(function (store) {
    var label = document.getElementById('store-name');
    if (label && store) label.textContent = store.shopName;
  }).catch(function () {});

  var alertBadge = document.getElementById('alerts-nav-count');
  if (alertBadge) {
    function refreshAlertCount() {
      fetch('/api/alerts', { credentials: 'same-origin' }).then(function (r) {
        return r.ok ? r.json() : null;
      }).then(function (data) {
        if (!data) return;
        var count = data.alerts ? data.alerts.length : 0;
        alertBadge.textContent = count;
        alertBadge.hidden = count === 0;
      }).catch(function () {});
    }
    refreshAlertCount();
    window.setInterval(refreshAlertCount, 30000);
  }
});
