function statCard(label, value, cls) {
  return '<div class="card stat ' + (cls || '') + '"><div class="label">' + label + '</div><div class="value">' + value + '</div></div>';
}
function batchTable(rows, emptyText) {
  if (!rows.length) return '<p class="muted">' + emptyText + '</p>';
  return '<table><thead><tr><th>Medicine</th><th>Batch</th><th class="num">Qty</th><th>Expiry</th><th>Status</th></tr></thead><tbody>' +
    rows.map(function (b) {
      return '<tr><td>' + esc(b.medicineName) + '</td><td>' + esc(b.batchNumber) + '</td><td class="num">' + b.quantity +
        '</td><td>' + b.expiryDate + '</td><td>' + badge(b.status) + '</td></tr>';
    }).join('') + '</tbody></table>';
}
(async function () {
  try {
    const d = await api('/api/reports/dashboard');
    const medicines = await api('/api/medicines');
    const availableUnits = medicines.reduce(function (sum, medicine) { return sum + Number(medicine.stock || 0); }, 0);
    document.getElementById('stats').innerHTML =
      statCard("Today's sales", money(d.todayRevenue), 'good') +
      statCard('Bills today', d.todayBills) +
      statCard('Medicines', d.totalMedicines) +
      statCard('Available units', availableUnits) +
      statCard('Low stock', d.lowStockCount, d.lowStockCount ? 'warn' : '') +
      statCard('Expiring in 30 days', d.expiringSoonCount, d.expiringSoonCount ? 'warn' : '') +
      statCard('Expired batches', d.expiredBatchCount, d.expiredBatchCount ? 'bad' : '') +
      statCard('Value lost to expiry', money(d.expiredStockLoss), d.expiredBatchCount ? 'bad' : '');

    if (window.Chart) {
      new Chart(document.getElementById('trend'), {
        type: 'bar',
        data: { labels: d.trend.map(function (p) { return p.date.slice(5); }),
                datasets: [{ label: 'Revenue (INR)', data: d.trend.map(function (p) { return p.revenue; }), backgroundColor: '#76A8BA', borderRadius: 7 }] },
        options: { plugins: { legend: { display: false } }, scales: { y: { beginAtZero: true } } }
      });
    } else {
      document.getElementById('trendFallback').textContent = d.trend.map(function (p) { return p.date + ': ' + money(p.revenue); }).join('  |  ');
    }

    const r = await api('/api/reports/reorder-list');
    document.getElementById('reorder').innerHTML = r.length
      ? '<table><thead><tr><th>Medicine</th><th class="num">Stock</th><th class="num">Sold (30d)</th><th class="num">Order</th></tr></thead><tbody>' +
        r.map(function (x) { return '<tr><td>' + esc(x.name) + '</td><td class="num">' + x.stock + '</td><td class="num">' + x.soldLast30Days +
          '</td><td class="num"><b>' + x.suggestedQuantity + '</b></td></tr>'; }).join('') + '</tbody></table>'
      : '<p class="muted">Nothing needs reordering.</p>';

    document.getElementById('expiring').innerHTML = batchTable(await api('/api/medicines/expiring?days=30'), 'No batches expiring soon.');
    document.getElementById('expired').innerHTML = batchTable(await api('/api/medicines/expired'), 'No expired stock.');
  } catch (e) {
    document.getElementById('stats').innerHTML = '<div class="msg err">' + esc(e.message) + '</div>';
  }
})();
