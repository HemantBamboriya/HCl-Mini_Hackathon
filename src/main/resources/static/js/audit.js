api('/api/audit-log').then(function (list) {
  document.getElementById('rows').innerHTML = list.length ? list.map(function (l) {
    return '<tr><td>' + esc(String(l.createdAt).replace('T', ' ').slice(0, 19)) + '</td><td><b>' + esc(l.action) + '</b></td><td>' +
      esc(l.details) + '</td><td>' + esc(l.performedBy) + '</td></tr>';
  }).join('') : emptyRow(4, 'No activity recorded yet.');
}).catch(function (e) { document.getElementById('rows').innerHTML = emptyRow(4, e.message); });
