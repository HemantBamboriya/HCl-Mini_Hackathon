const dateEl = document.getElementById('date');
dateEl.value = today();

async function load() {
  const d = await api('/api/reports/daily-sales?date=' + dateEl.value);
  document.getElementById('summary').innerHTML =
    '<div class="card stat good"><div class="label">Revenue</div><div class="value">' + money(d.totalRevenue) + '</div></div>' +
    '<div class="card stat"><div class="label">Bills</div><div class="value">' + d.totalBills + '</div></div>' +
    '<div class="card stat"><div class="label">Items sold</div><div class="value">' + d.totalItemsSold + '</div></div>';
  document.getElementById('bills').innerHTML = d.sales.length ? d.sales.map(function (s) {
    return '<tr><td>' + esc(s.billNumber) + '</td><td>' + s.saleTime.slice(11, 16) + '</td><td>' + esc(s.customerName) +
      '</td><td>' + esc(s.soldBy) + '</td><td class="num">' + money(s.totalAmount) + '</td><td><a href="/invoice/' + s.id + '">Invoice</a></td></tr>';
  }).join('') : emptyRow(6, 'No sales on this date.');
  document.getElementById('topDay').innerHTML = topTable(d.topMedicines);
  document.getElementById('csv').onclick = function (e) {
    e.preventDefault();
    let csv = 'Bill,Time,Customer,Sold by,Amount\n' + d.sales.map(function (s) {
      return [s.billNumber, s.saleTime, '"' + (s.customerName || '').replace(/"/g, '""') + '"', s.soldBy, s.totalAmount].join(',');
    }).join('\n');
    const a = document.createElement('a');
    a.href = URL.createObjectURL(new Blob([csv], { type: 'text/csv' }));
    a.download = 'sales-' + d.date + '.csv'; a.click();
  };
}
function topTable(list) {
  if (!list.length) return '<p class="muted">No data.</p>';
  return '<table><thead><tr><th>Medicine</th><th class="num">Qty</th><th class="num">Revenue</th></tr></thead><tbody>' +
    list.map(function (t) { return '<tr><td>' + esc(t.name) + '</td><td class="num">' + t.quantity + '</td><td class="num">' + money(t.revenue) + '</td></tr>'; }).join('') + '</tbody></table>';
}
document.getElementById('load').addEventListener('click', load);
load().then(function () { return api('/api/reports/top-selling?days=30'); })
  .then(function (t) { document.getElementById('top30').innerHTML = topTable(t); })
  .catch(function (e) { document.getElementById('summary').innerHTML = '<div class="msg err">' + esc(e.message) + '</div>'; });
