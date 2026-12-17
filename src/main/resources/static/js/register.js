(() => {
    const form=document.getElementById('register-form');
    const message=document.getElementById('register-message');
    form.addEventListener('submit',async event=>{
        event.preventDefault();
        const csrf=document.querySelector('meta[name="_csrf"]');
        const csrfHeader=document.querySelector('meta[name="_csrf_header"]');
        const headers={'Content-Type':'application/json',Accept:'application/json'};
        if(csrf&&csrfHeader)headers[csrfHeader.content]=csrf.content;
        const response=await fetch('/api/auth/register',{method:'POST',headers,credentials:'same-origin',body:JSON.stringify(Object.fromEntries(new FormData(form)))});
        const result=await response.json().catch(()=>({}));
        if(!response.ok){message.className='msg err';message.textContent=result.message||'Could not register this store.';message.hidden=false;return;}
        window.location.href='/login?registered';
    });
})();
