const fs=require('fs'),path=require('path'),assert=require('node:assert/strict');
const {JSDOM}=require('jsdom');
const web=path.resolve(__dirname,'../src/main/resources/web');
(async()=>{
 const dom=new JSDOM(fs.readFileSync(path.join(web,'index.html'),'utf8'),{url:'https://waha.test',runScripts:'outside-only'});
 const w=dom.window;w.localStorage.setItem('waha-tracking-browser-secret-v1','a'.repeat(64));w.localStorage.setItem('waha-language','en');
 const calls=[];
 w.fetch=async url=>{
  const name=url.split('/').pop();calls.push(name);
  if(name==='public-config')return {ok:true,text:async()=> 'supabase-url=https://db.test\nsupabase-key=public'};
  const data=name==='tracking_check_access'?{status:'approved',employee_name:'Employee'}:
   name==='tracking_my_applications'?[]:
   name==='tracking_my_balances'?{leave:{remaining_days:28,checked_at:'2026-10-12T10:00:00Z'},overtime:{remaining_90_days_hours:30,remaining_year_hours:90,checked_at:'2026-10-12T10:00:00Z'}}:null;
  return {ok:true,json:async()=>data};
 };
 for(const script of ['i18n.js','period.js','portal.js'])w.eval(fs.readFileSync(path.join(web,script),'utf8'));
 await new Promise(r=>setTimeout(r,50));
 assert.equal(w.document.querySelectorAll('.application-groups .group').length,4);
 const tags=w.document.getElementById('balance-tags');
 assert.match(tags.textContent,/Leave balance: 28 days/);assert.match(tags.textContent,/Overtime balance \(90 days\): 30 hours/);
 assert.equal(tags.querySelectorAll('.balance-tag').length,5);
 assert(!w.document.getElementById('balance-dialog'));assert(!w.document.querySelector('.group button'));
 assert(!calls.includes('tracking_my_balance'));
 w.localStorage.setItem('waha-language','ar'); // Switch through the actual language UI.
 const select=w.document.querySelector('select[data-language-control]');
 assert(select);if(select){select.value='ar';select.dispatchEvent(new w.Event('change'));await new Promise(r=>setTimeout(r,20));assert.equal(w.document.documentElement.dir,'rtl');assert.match(tags.textContent,/رصيد الإجازات: 28 يوم/);}
 w.dispatchEvent(new w.Event('pagehide'));await new Promise(r=>setTimeout(r,0));dom.window.close();console.log('PASS: four cards, saved balance tags with dates, no check buttons or live-balance RPC.');
})().catch(e=>{console.error(e);process.exitCode=1});
