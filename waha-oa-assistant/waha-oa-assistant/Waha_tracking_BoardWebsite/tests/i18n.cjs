const {JSDOM}=require('jsdom');const assert=require('node:assert/strict');const fs=require('node:fs');const path=require('node:path');
const source=fs.readFileSync(path.join(__dirname,'../src/main/resources/web/i18n.js'),'utf8');
const tick=()=>new Promise(resolve=>setImmediate(resolve));
(async()=>{
 const dom=new JSDOM('<html><head><title>Waha Tracking Board</title></head><body><header>Waha Tracking Board</header><p id="status">Waiting for administrator approval…</p><input placeholder="Search name or employee code"><p id="name">Mostafa’s applications</p></body></html>',{url:'https://example.test',runScripts:'outside-only'});
 const w=dom.window;w.localStorage.setItem('waha-language','en');w.eval(source);await tick();
 assert.match(w.WahaI18n.time('2026-10-10T00:05:00'),/^12:05 AM$/);assert.match(w.WahaI18n.time('2026-10-10T13:09:00'),/^1:09 PM$/);
 const selector=w.document.querySelector('.language-switch');selector.value='ar';selector.dispatchEvent(new w.Event('change'));await tick();
 assert.equal(w.document.documentElement.dir,'rtl');assert.equal(w.document.documentElement.lang,'ar');assert.equal(w.document.title,'لوحة متابعة الواحة');assert.equal(w.document.querySelector('#name').textContent,'طلبات Mostafa');
 assert.equal(w.document.querySelector('#status').textContent,'بانتظار موافقة المسؤول…');assert.equal(w.document.querySelector('input').placeholder,'ابحث بالاسم أو رقم الموظف');assert.equal(w.localStorage.getItem('waha-language'),'ar');
 w.document.querySelector('#status').textContent='Request expires at 1:09 PM';await tick();assert.equal(w.document.querySelector('#status').textContent,'تنتهي صلاحية الطلب عند 1:09 PM');
 selector.value='en';selector.dispatchEvent(new w.Event('change'));await tick();assert.equal(w.document.documentElement.dir,'ltr');assert.equal(w.document.querySelector('#status').textContent,'Request expires at 1:09 PM');assert.equal(w.document.querySelector('input').placeholder,'Search name or employee code');
 w.dispatchEvent(new w.Event('pagehide'));dom.window.close();console.log('PASS: midnight/noon AM-PM, Arabic RTL, dynamic messages, placeholders, saved preference and English round-trip.');
})().catch(error=>{console.error(error);process.exitCode=1});
