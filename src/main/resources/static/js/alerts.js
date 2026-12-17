const alertRows = document.getElementById('alerts-rows');
const alertSearch = document.getElementById('alert-search');
const alertError = document.getElementById('alerts-error');
const alertLoading = document.getElementById('alerts-loading');
let activeFilter = 'ALL';
let activeAlerts = [];

function alertLabel(type) {
  return ({ LOW_STOCK: 'Low Stock', OUT_OF_STOCK: 'Out of Stock', EXPIRING_SOON: 'Expiring Soon', EXPIRED: 'Expired' })[type] || type;
}

function filteredAlerts() {
  const query = alertSearch.value.trim().toLowerCase();
  return activeAlerts.filter(function (alert) {
    const typeMatches = activeFilter === 'ALL' || alert.alertType === activeFilter;
    const textMatches = !query || alert.medicineName.toLowerCase().includes(query)
      || (alert.batchNumber && alert.batchNumber.toLowerCase().includes(query));
    return typeMatches && textMatches;
  }).sort(function (a, b) {
    const priority = (a.priority === 'CRITICAL' ? 0 : 1) - (b.priority === 'CRITICAL' ? 0 : 1);
    if (priority !== 0) return priority;
    const rank = { OUT_OF_STOCK: 0, EXPIRED: 1, LOW_STOCK: 2, EXPIRING_SOON: 3 };
    return (rank[a.alertType] || 0) - (rank[b.alertType] || 0);
  });
}

function renderAlerts() {
  const list = filteredAlerts();
  alertRows.innerHTML = list.length ? list.map(function (alert) {
    const isRed = alert.alertType === 'OUT_OF_STOCK' || alert.alertType === 'EXPIRED';
    const badgeColor = isRed ? 'red' : 'orange';
    const destination = alert.batchId
      ? '/medicines?medicineId=' + alert.medicineId + '&batchId=' + alert.batchId
      : '/medicines?restock=' + alert.medicineId;
    const action = alert.batchId ? 'View Batch' : 'Restock';
    const priorityColor = alert.priority === 'CRITICAL' ? 'red' : 'orange';
    return '<tr><td><b>' + esc(alert.medicineName) + '</b></td><td>' + esc(alert.batchNumber || '—') + '</td>'
      + '<td class="num">' + alert.availableQuantity + '</td><td>' + (alert.expiryDate || '—') + '</td>'
      + '<td><span class="badge ' + badgeColor + '">' + esc(alertLabel(alert.alertType)) + '</span></td>'
      + '<td><span class="badge ' + priorityColor + '">' + esc(alert.priority) + '</span></td>'
      + '<td><a class="btn small ghost" href="' + destination + '">' + action + '</a></td></tr>';
  }).join('') : emptyRow(7, 'No active alerts');
}

async function refreshAlerts() {
  alertLoading.hidden = false;
  alertError.textContent = '';
  alertError.className = 'msg';
  try {
    const data = await api('/api/alerts');
    document.getElementById('low-stock-count').textContent = data.lowStockCount;
    document.getElementById('out-of-stock-count').textContent = data.outOfStockCount;
    document.getElementById('expiring-count').textContent = data.expiringSoonCount;
    document.getElementById('expired-count').textContent = data.expiredCount;
    activeAlerts = data.alerts || [];
    renderAlerts();
  } catch (error) {
    alertRows.innerHTML = emptyRow(7, 'Alerts could not be loaded.');
    alertError.textContent = error.message || 'Alerts could not be loaded. Please try again.';
    alertError.className = 'msg err';
  } finally {
    alertLoading.hidden = true;
  }
}

document.querySelectorAll('[data-filter]').forEach(function (button) {
  button.addEventListener('click', function () {
    activeFilter = button.dataset.filter;
    document.querySelectorAll('[data-filter]').forEach(function (item) {
      item.classList.toggle('active', item === button);
      item.classList.toggle('ghost', item !== button);
    });
    renderAlerts();
  });
});
alertSearch.addEventListener('input', renderAlerts);
document.getElementById('refresh-alerts').addEventListener('click', refreshAlerts);
refreshAlerts();
window.setInterval(refreshAlerts, 30000);
