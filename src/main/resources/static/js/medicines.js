const msg = document.getElementById('msg');
const rows = document.getElementById('rows');
let categories = new Set();

async function load() {
  const q = document.getElementById('search').value;
  const c = document.getElementById('category').value;
  const list = await api('/api/medicines?search=' + encodeURIComponent(q) + '&category=' + encodeURIComponent(c));
  list.forEach(function (m) { if (m.category) categories.add(m.category); });
  const sel = document.getElementById('category');
  if (sel.options.length === 1) {
    Array.from(categories).sort().forEach(function (x) { sel.add(new Option(x, x)); });
  }
  const bm = document.getElementById('batchMedicine');
  if (bm && !bm.options.length) list.forEach(function (m) { bm.add(new Option(m.name, m.id)); });

  rows.innerHTML = list.length ? list.map(function (m) {
    return '<tr><td><b>' + esc(m.name) + '</b><br><span class="muted">' + esc(m.composition || '') + '</span></td>' +
      '<td>' + esc(m.category || '') + '</td><td class="num">' + money(m.price) + '</td>' +
      '<td class="num">' + m.stock + (m.lowStock ? ' <span class="badge orange">LOW</span>' : '') +
      (m.expiredQuantity ? '<br><span class="muted">' + m.expiredQuantity + ' expired</span>' : '') + '</td>' +
      '<td class="num">' + m.reorderLevel + '</td><td>' + (m.nextExpiry || '-') + '</td><td>' + badge(m.expiryStatus) + '</td>' +
      '<td><button class="btn small ghost" onclick="showBatches(' + m.id + ')">Batches</button> ' +
      '<button class="btn small ghost" onclick="showSubs(' + m.id + ')">Substitutes</button></td></tr>';
  }).join('') : emptyRow(8, 'No medicines found.');
}

async function showBatches(id) {
  const d = document.getElementById('detail');
  const b = await api('/api/medicines/' + id + '/batches');
  d.style.display = 'block';
  d.innerHTML = '<h2>Batches of ' + esc(b.length ? b[0].medicineName : '') + '</h2><table><thead><tr><th>Batch</th><th class="num">Qty</th><th>Expiry</th><th class="num">Days left</th><th>Status</th></tr></thead><tbody>' +
      b.map(function (x) { return '<tr id="batch-row-' + x.id + '"><td>' + esc(x.batchNumber) + '</td><td class="num">' + x.quantity + '</td><td>' + x.expiryDate +
      '</td><td class="num">' + x.daysToExpiry + '</td><td>' + badge(x.status) + '</td></tr>'; }).join('') + '</tbody></table>';
  d.scrollIntoView({ behavior: 'smooth' });
}

async function showSubs(id) {
  const d = document.getElementById('detail');
  const s = await api('/api/medicines/' + id + '/substitutes');
  d.style.display = 'block';
  d.innerHTML = '<h2>Substitutes (same composition, in stock)</h2>' + (s.length
    ? '<table><thead><tr><th>Medicine</th><th>Manufacturer</th><th class="num">Price</th><th class="num">Stock</th></tr></thead><tbody>' +
      s.map(function (x) { return '<tr><td>' + esc(x.name) + '</td><td>' + esc(x.manufacturer || '') + '</td><td class="num">' + money(x.price) +
        '</td><td class="num">' + x.stock + '</td></tr>'; }).join('') + '</tbody></table>'
    : '<p class="muted">No substitute with the same composition is currently in stock.</p>');
  d.scrollIntoView({ behavior: 'smooth' });
}

function formJson(form) {
  const o = {};
  new FormData(form).forEach(function (v, k) {
    if (v === '') return;
    o[k] = ['price', 'reorderLevel', 'quantity', 'medicineId'].indexOf(k) >= 0 ? Number(v) : v;
  });
  return o;
}

const addForm = document.getElementById('addForm');
if (addForm) addForm.addEventListener('submit', async function (e) {
  e.preventDefault();
  try {
    const m = await api('/api/medicines', { method: 'POST', body: JSON.stringify(formJson(addForm)) });
    showMsg(msg, 'Saved ' + m.name, true); addForm.reset(); document.getElementById('batchMedicine').innerHTML = ''; load();
  } catch (err) { showMsg(msg, err.message, false); }
});

const batchForm = document.getElementById('batchForm');
if (batchForm) batchForm.addEventListener('submit', async function (e) {
  e.preventDefault();
  const o = formJson(batchForm); const id = o.medicineId; delete o.medicineId;
  try {
    await api('/api/medicines/' + id + '/batches', { method: 'POST', body: JSON.stringify(o) });
    showMsg(msg, 'Batch added', true); batchForm.reset(); load();
  } catch (err) { showMsg(msg, err.message, false); }
});

document.getElementById('search').addEventListener('input', load);
document.getElementById('category').addEventListener('change', load);
document.getElementById('clear').addEventListener('click', function () {
  document.getElementById('search').value = ''; document.getElementById('category').value = ''; load();
});
load().then(async function () {
  const params = new URLSearchParams(window.location.search);
  const restockId = params.get('restock');
  if (restockId) {
    const details = document.getElementById('batch-management');
    const select = document.getElementById('batchMedicine');
    if (details && select) {
      details.open = true;
      select.value = restockId;
      details.scrollIntoView({ behavior: 'smooth' });
      select.focus();
    }
    return;
  }
  const medicineId = params.get('medicineId');
  if (medicineId) {
    await showBatches(medicineId);
    const batchId = params.get('batchId');
    if (batchId) {
      const row = document.getElementById('batch-row-' + batchId);
      if (row) {
        row.classList.add('alert-highlight');
        row.scrollIntoView({ behavior: 'smooth', block: 'center' });
      }
    }
  }
}).catch(function (e) { showMsg(msg, e.message, false); });
