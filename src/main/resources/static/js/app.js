async function api(url, options) {
  options = options || {};
  const res = await fetch(url, Object.assign({ headers: { 'Content-Type': 'application/json' }, credentials: 'same-origin' }, options));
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
