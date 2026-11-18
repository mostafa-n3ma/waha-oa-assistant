'use strict';
const $=id=>document.getElementById(id);let config,token='',timer,loading=false;
function status(message,error=false){$('status').textContent=message;$('status').classList.toggle('error',error);}
const session=window.WahaAdminSession;
const request=(path,options={})=>session.request(path,options);
function rpc(name,body={}){return request('/rest/v1/rpc/'+name,{method:'POST',body:JSON.stringify(body)});}
function element(tag,text,className){const el=document.createElement(tag);el.textContent=text;if(className)el.className=className;return el;}
async function load(){if(loading||!token)return;loading=true;clearTimeout(timer);try{
 const rows=(await rpc('tracking_admin_requests')).filter(row=>row.status!=='revoked');$('requests').replaceChildren();
 for(const row of rows){const card=element('article','','request');card.append(element('h2',row.employee_name),element('div',row.reference_code,'code'),element('p','Status: '+row.status+' · Requested: '+WahaI18n.dateTime(row.created_at)));
 if(row.status==='pending')card.append(element('p','Expires: '+WahaI18n.time(row.expires_at)));
 const actions=element('div','','actions');const result=element('p','');result.setAttribute('role','status');
 const decisions=row.can_manage?(row.status==='pending'?['approve','reject']:row.status==='approved'?['revoke']:[]):[];
 for(const decision of decisions){const button=element('button',({approve:'Approve',reject:'Reject',revoke:'Revoke access'})[decision],decision==='approve'?'':'reject');button.type='button';button.setAttribute('aria-label',button.textContent+' for '+row.employee_name+', reference '+row.reference_code);
 button.addEventListener('click',async()=>{clearTimeout(timer);for(const b of actions.children)b.disabled=true;try{await rpc('tracking_decide_access',{p_request_id:row.id,p_decision:decision});await load();}catch(error){result.textContent=error.message;result.classList.add('error');for(const b of actions.children)b.disabled=false;timer=setTimeout(load,10000);}});actions.append(button);}
 card.append(actions,result);$('requests').append(card);}
 status(rows.length?'Requests updated. Verify identity on WhatsApp before approving.':'No access requests yet.');
 }catch(error){status(error.message,true);}finally{loading=false;if(token)timer=setTimeout(load,10000);}}
$('login').addEventListener('submit',async event=>{event.preventDefault();$('sign-in').disabled=true;status('Signing in…');try{
 await session.signIn($('email').value.trim(),$('password').value);token='active';$('password').value='';
 await rpc('tracking_admin_requests');$('login').hidden=true;$('directory').hidden=false;await load();
 }catch(error){token='';status(error.message,true);}finally{$('sign-in').disabled=false;}});
$('reload').addEventListener('click',load);
$('logout').addEventListener('click',async()=>{clearTimeout(timer);try{await session.signOut()}catch{}token='';$('directory').hidden=true;$('requests').replaceChildren();$('login').hidden=false;status('Signed out.');});
(async()=>{try{const response=await fetch('/api/public-config');if(!response.ok)throw new Error('Website configuration is unavailable.');const values=Object.fromEntries((await response.text()).split('\n').map(line=>{const i=line.indexOf('=');return[line.slice(0,i),line.slice(i+1)]}));config={url:values['supabase-url'],key:values['supabase-key']};if(!config.url||!config.key)throw new Error('Website configuration is incomplete.');session.configure(config);if(session.hasSession()){token='active';await rpc('tracking_admin_requests');$('login').hidden=true;$('directory').hidden=false;await load();}else status('Sign in with your approved Supabase administrator account.');}catch(error){token='';$('sign-in').disabled=!config?.url;status(error.message,true);}})();
