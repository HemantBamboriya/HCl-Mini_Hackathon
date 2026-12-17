const msg = document.getElementById('msg');
const medSel = document.getElementById('medicine');
const batchSel = document.getElementById('batch');
let meds = {};
let cart = [];

async function loadMedicines() {
  const list = await api('/api/medicines');
  list.forEach(function (m) { meds[m.id] = m; });
  medSel.innerHTML = list.map(function (m) {
    return '<option value="' + m.id + '">' + esc(m.name) + ' - ' + money(m.price) + ' (stock ' + m.stock + ')</option>';
  }).join('');
  loadBatches();
}
async function loadBatches() {
  batchSel.innerHTML = '<option value="">Auto (FEFO)</option>';
  if (!medSel.value) return;
  const b = await api('/api/medicines/' + medSel.value + '/batches');
  b.forEach(function (x) {
    batchSel.add(new Option(x.batchNumber + ' (qty ' + x.quantity + ', exp ' + x.expiryDate + (x.status === 'EXPIRED' ? ' - EXPIRED' : '') + ')', x.batchNumber));
  });
}
function render() {
  let total = 0;
  document.getElementById('cart').innerHTML = cart.length ? cart.map(function (c, i) {
    const m = meds[c.medicineId]; const line = m.price * c.quantity; total += line;
    return '<tr><td>' + esc(m.name) + '</td><td>' + esc(c.batchNumber || 'Auto') + '</td><td class="num">' + c.quantity +
      '</td><td class="num">' + money(m.price) + '</td><td class="num">' + money(line) +
      '</td><td><button class="btn small ghost" onclick="removeItem(' + i + ')">Remove</button></td></tr>';
  }).join('') : emptyRow(6, 'Bill is empty.');
  document.getElementById('grand').textContent = money(total);
}
function removeItem(i) { cart.splice(i, 1); render(); }

document.getElementById('addItem').addEventListener('click', function () {
  const qty = parseInt(document.getElementById('qty').value, 10);
  if (!medSel.value || !(qty > 0)) { showMsg(msg, 'Choose a medicine and a quantity', false); return; }
  cart.push({ medicineId: Number(medSel.value), quantity: qty, batchNumber: batchSel.value || null });
  msg.className = 'msg'; render();
});
medSel.addEventListener('change', loadBatches);

document.getElementById('checkout').addEventListener('click', async function () {
  if (!cart.length) { showMsg(msg, 'Add at least one item', false); return; }
  const button = document.getElementById('checkout');
  button.disabled = true;
  button.textContent = 'Completing sale…';
  try {
    const sale = await api('/api/sales', { method: 'POST', body: JSON.stringify({
      customerName: document.getElementById('customer').value, items: cart }) });
    msg.className = 'msg ok';
    msg.innerHTML = 'Sale complete. Bill <b>' + esc(sale.billNumber) + '</b> total ' + money(sale.totalAmount) +
      ' &nbsp; <a href="/invoice/' + sale.id + '">Open invoice</a>';
    cart = []; render(); loadMedicines();
  } catch (e) { showMsg(msg, e.message, false); }
  finally { button.disabled = false; button.textContent = 'Complete sale'; }
});
loadMedicines().then(render).catch(function (e) { showMsg(msg, e.message, false); });
