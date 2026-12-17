(() => {
  const form = document.getElementById('register-form');
  const message = document.getElementById('register-message');
  form.addEventListener('submit', async event => {
    event.preventDefault();
    const values = new FormData(form);
    if (values.get('password') !== values.get('confirmPassword')) {
      message.className = 'msg err';
      message.textContent = 'The passwords do not match.';
      message.hidden = false;
      return;
    }
    const csrf = document.querySelector('meta[name="_csrf"]');
    const csrfHeader = document.querySelector('meta[name="_csrf_header"]');
    const headers = {'Content-Type': 'application/json', Accept: 'application/json'};
    if (csrf && csrfHeader) headers[csrfHeader.content] = csrf.content;
    const submit = form.querySelector('[type="submit"]');
    submit.disabled = true;
    submit.textContent = 'Creating your store…';
    try {
      const response = await fetch('/api/auth/register', {
        method: 'POST', headers, credentials: 'same-origin',
        body: JSON.stringify({shopName: values.get('shopName'), email: values.get('email'), password: values.get('password')})
      });
      const result = await response.json().catch(() => ({}));
      if (!response.ok) {
        message.className = 'msg err';
        message.textContent = result.message || 'Could not register this store.';
        message.hidden = false;
        return;
      }
      window.location.href = '/login?registered';
    } catch (error) {
      message.className = 'msg err';
      message.textContent = 'Could not connect. Please try again.';
      message.hidden = false;
    } finally {
      submit.disabled = false;
      submit.textContent = 'Create store account';
    }
  });
})();
