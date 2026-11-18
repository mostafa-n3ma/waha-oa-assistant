'use strict';
window.WahaAdminSession=(()=>{
 let config,pendingRefresh;
 const key=()=> 'waha-admin-session-v1:'+config.url;
 const read=()=>{try{return JSON.parse(localStorage.getItem(key())||'null')}catch{return null}};
 const clear=()=>localStorage.removeItem(key());
 function save(value){const session={access_token:value.access_token,refresh_token:value.refresh_token,expires_at:value.expires_at||Math.floor(Date.now()/1000)+value.expires_in};if(!session.access_token||!session.refresh_token)throw new Error('Invalid sign-in session.');localStorage.setItem(key(),JSON.stringify(session));return session;}
 async function raw(path,options={},accessToken=''){
  const response=await fetch(config.url+path,{...options,headers:{apikey:config.key,'Content-Type':'application/json',...(accessToken?{Authorization:'Bearer '+accessToken}:{}),...options.headers}});
  const text=await response.text();let data;try{data=JSON.parse(text)}catch{data=null}
  if(!response.ok){const error=new Error(data?.code==='23505'?'This phone number is already assigned to another employee.':data?.message||data?.msg||'Request failed ('+response.status+').');error.status=response.status;throw error;}return data;
 }
 async function accessToken(force=false){
  let session=read();if(!session)return '';
  if(!force&&session.expires_at>Date.now()/1000+60)return session.access_token;
  if(!pendingRefresh){
   const refresh=async()=>{session=read();if(!session)return '';if(!force&&session.expires_at>Date.now()/1000+60)return session.access_token;
    try{return save(await raw('/auth/v1/token?grant_type=refresh_token',{method:'POST',body:JSON.stringify({refresh_token:session.refresh_token})})).access_token;}
    catch(error){if(error.status===400||error.status===401)clear();throw error;}
   };
   pendingRefresh=(navigator.locks?navigator.locks.request(key()+':refresh',refresh):refresh()).finally(()=>{pendingRefresh=null;});
  }return pendingRefresh;
 }
 return {
  configure(value){config=value;},
  hasSession(){return !!read();},
  async signIn(email,password){save(await raw('/auth/v1/token?grant_type=password',{method:'POST',body:JSON.stringify({email,password})}));},
  async request(path,options={}){
   const token=await accessToken();if(!token)throw new Error('Please sign in.');
   try{return await raw(path,options,token);}catch(error){if(error.status!==401)throw error;const replacement=await accessToken(true);return raw(path,options,replacement);}
  },
  async signOut(){try{const token=await accessToken();if(token)await raw('/auth/v1/logout?scope=local',{method:'POST'},token);}finally{clear();}},
  clear
 };
})();
