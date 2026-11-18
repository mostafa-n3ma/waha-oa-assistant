'use strict';
const $ = id => document.getElementById(id);
const storageKey='waha-tracking-browser-secret-v1';
let config,secret='',timer,checking=false;
function message(text,error=false){$('status').textContent=text;$('status').classList.toggle('error',error);}
async function rpc(name,body={}){
 const response=await fetch(config.url+'/rest/v1/rpc/'+name,{method:'POST',headers:{apikey:config.key,'Content-Type':'application/json'},body:JSON.stringify(body)});
 const value=await response.json();if(!response.ok)throw new Error(value.message||'Unable to connect. Try again.');return value;
}
function stop(){clearTimeout(timer);timer=null;}
function token(){return Array.from(crypto.getRandomValues(new Uint8Array(32)),x=>x.toString(16).padStart(2,'0')).join('');}
function clearIdentity(){stop();$('balance-tags').hidden=true;$('balance-tags').replaceChildren();localStorage.removeItem(storageKey);secret='';$('waiting').hidden=true;$('board').hidden=true;$('balance-tags').hidden=true;$('signout').hidden=true;}
async function choices(){const employees=await rpc('tracking_employee_choices');$('employee').replaceChildren(new Option('Choose your name',''));for(const e of employees)$('employee').add(new Option(e.employee_name,e.employee_id));$('choose').hidden=false;}
async function applications(){
 const period=WahaPeriod.current();$('current-period').textContent='Current period: '+period.start+' – '+period.end;
 const rows=(await rpc('tracking_my_applications',{p_browser_secret:secret})).filter(row=>WahaPeriod.matches(row,period));$('applications').replaceChildren();
 const types={LEAVE:'Annual leave',OVERTIME:'Overtime',URGENT_WORK:'Urgent work',SWAP:'Workday and rest day swap',OTHER:'Application'};
 const buckets={TODO:'To do',TRACKING:'In progress',HAVE_DONE:'Completed'};
 const groups={};$('applications').className='application-groups';
 for(const type of ['LEAVE','OVERTIME','SWAP','URGENT_WORK']){
  const group=document.createElement('section');group.className='group';const heading=document.createElement('h2');heading.textContent=types[type];group.append(heading);
  const list=document.createElement('div');group.append(list);groups[type]=list;$('applications').append(group);
  if(!rows.some(row=>row.application_type===type)){const empty=document.createElement('p');empty.textContent='No applications for the current period.';list.append(empty);}
 }
 for(const row of rows){const card=document.createElement('article');card.className='application';const title=document.createElement('h3');title.textContent=types[row.application_type]||'Application';card.append(title);
  const lines=['ID: '+row.run_id,buckets[row.bucket]||row.bucket];
  if(row.bucket==='TRACKING'){if(row.current_step)lines.push('Current step: '+row.current_step);if(row.current_user)lines.push('Currently handled by: '+row.current_user);}
  if(row.application_date)lines.push('Application date: '+row.application_date);
  for(const period of row.activity_periods||[])lines.push('Dates: '+period.start+' – '+period.end);
  if(row.swap){lines.push('Work: '+(row.swap.work_start||'—')+' – '+(row.swap.work_end||'—'),'Rest: '+(row.swap.rest_start||'—')+' – '+(row.swap.rest_end||'—'));}
  lines.push('Last synced: '+WahaI18n.dateTime(row.synced_at));for(const line of lines){const p=document.createElement('p');p.textContent=line;card.append(p);}(groups[row.application_type]||$('applications')).append(card);
 }
}
async function savedBalances(){
 const tags=$('balance-tags');tags.hidden=false;tags.replaceChildren();
 function tag(text){const item=document.createElement('span');item.className='balance-tag';item.textContent=text;tags.append(item);}
 try {
  const balances=await rpc('tracking_my_balances',{p_browser_secret:secret});
  const leave=balances.leave, overtime=balances.overtime;
  tag(leave?'Leave balance: '+leave.remaining_days+' days':'Leave balance: Not synced yet');
  if(leave)tag('Leave updated: '+WahaI18n.dateTime(leave.checked_at));
  tag(overtime?'Overtime balance (90 days): '+overtime.remaining_90_days_hours+' hours':'Overtime balance: Not synced yet');
  if(overtime){tag('Overtime balance (year): '+overtime.remaining_year_hours+' hours');tag('Overtime updated: '+WahaI18n.dateTime(overtime.checked_at));}
 }catch(error){tag(error.message.includes('tracking_my_balances')?'Balance display needs the latest Supabase migration.':'Saved balances could not be loaded.');}
}
async function check(){
 if(checking||!secret)return;checking=true;stop();
 try{const state=await rpc('tracking_check_access',{p_browser_secret:secret});$('choose').hidden=true;$('restart').hidden=true;
  if(state.status==='pending'){
   $('signout').hidden=false;$('signout').textContent='Cancel request';
   $('waiting').hidden=false;$('board').hidden=true;$('balance-tags').hidden=true;$('selected-name').textContent='Requested board: '+state.employee_name;$('reference').textContent=state.reference;
   $('expiry').textContent='Request expires at '+WahaI18n.time(state.expires_at);
   $('whatsapp').href='https://wa.me/9647825313141?text='+encodeURIComponent(document.documentElement.lang==='ar'?'مرحباً، أنا '+state.employee_name+'. يرجى الموافقة على دخولي إلى لوحة متابعة الواحة. رقم الطلب: '+state.reference+'.':'Hello, I am '+state.employee_name+'. Please approve my Waha Tracking Board access. Reference: '+state.reference+'.');
   message('Waiting for administrator approval…');timer=setTimeout(check,5000);
  }else if(state.status==='approved'){
   $('signout').textContent='Sign out';
   $('waiting').hidden=true;$('board').hidden=false;$('signout').hidden=false;$('welcome').textContent=state.employee_name+"’s applications";await Promise.all([applications(),savedBalances()]);message('Access approved.');timer=setTimeout(check,30000);
  }else{
   $('waiting').hidden=true;$('board').hidden=true;$('balance-tags').hidden=true;$('signout').hidden=true;$('restart').hidden=false;
   message({rejected:'Your request was rejected. Contact the administrator.',expired:'Your access request or session expired.',revoked:'Your access was revoked.',unknown:'This browser has no active request.'}[state.status]||'Access is unavailable.',true);
  }
 }catch(error){$('board').hidden=true;$('balance-tags').hidden=true;message(error.message,true);timer=setTimeout(check,10000);}finally{checking=false;}
}
$('choose').addEventListener('submit',async event=>{event.preventDefault();$('request').disabled=true;try{
 secret=token();localStorage.setItem(storageKey,secret);
 await rpc('tracking_request_access',{p_employee_id:$('employee').value,p_browser_secret:secret});await check();
 }catch(error){message(error.message,true);$('restart').hidden=false;}finally{$('request').disabled=false;}});
$('restart').addEventListener('click',async()=>{try{clearIdentity();$('restart').hidden=true;await choices();message('Select your name to request access.');}catch(error){message(error.message,true);}});
$('refresh').addEventListener('click',check);
$('signout').addEventListener('click',async()=>{try{await rpc('tracking_end_access',{p_browser_secret:secret});clearIdentity();await choices();message('Signed out.');}catch(error){message(error.message,true);}});
(async()=>{try{
 const response=await fetch('/api/public-config');if(!response.ok)throw new Error('Website configuration is unavailable.');
 const values=Object.fromEntries((await response.text()).split('\n').map(line=>{const i=line.indexOf('=');return [line.slice(0,i),line.slice(i+1)]}));config={url:values['supabase-url'],key:values['supabase-key']};
 if(!config.url||!config.key)throw new Error('Website configuration is incomplete.');
 secret=localStorage.getItem(storageKey)||'';if(secret)await check();else{await choices();message('Choose your name to get started.');}
 }catch(error){message(error.message,true);}})();
