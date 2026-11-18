const assert=require('node:assert/strict');const vm=require('node:vm');const fs=require('node:fs');const path=require('node:path');
const source=fs.readFileSync(path.join(__dirname,'../src/main/resources/web/admin-session.js'),'utf8');
const values=new Map();const calls=[];let refreshFails=false;
const storage={getItem:key=>values.get(key)||null,setItem:(key,value)=>values.set(key,value),removeItem:key=>values.delete(key)};
function page(){const context={window:{},navigator:{},localStorage:storage,Date,JSON,Error,fetch:async(url,options)=>{
 calls.push(url);if(url.includes('grant_type=password'))return response({access_token:'first',refresh_token:'refresh',expires_in:3600});
 if(url.includes('grant_type=refresh_token'))return refreshFails?response({message:'Refresh revoked'},400):response({access_token:'renewed',refresh_token:'rotated',expires_in:3600});
 return response({ok:true});}};vm.runInNewContext(source,context);const session=context.window.WahaAdminSession;session.configure({url:'https://project.test',key:'public'});return session;}
function response(data,status=200){return {ok:status<400,status,text:async()=>JSON.stringify(data)}}
(async()=>{let first=page();await first.signIn('admin@example.test','password');assert(first.hasSession());assert(![...values.values()].join('').includes('password'));
 let second=page();await second.request('/rest/v1/rpc/tracking_admin_requests');assert.equal(calls.filter(c=>c.includes('grant_type=password')).length,1);
 const key=[...values.keys()][0];const expired=JSON.parse(values.get(key));expired.expires_at=1;values.set(key,JSON.stringify(expired));
 await Promise.all([second.request('/data'),second.request('/data')]);assert.equal(calls.filter(c=>c.includes('refresh_token')).length,1);assert.equal(JSON.parse(values.get(key)).refresh_token,'rotated');
 await second.signOut();assert(!first.hasSession());await assert.rejects(()=>first.request('/data'));
 await first.signIn('admin@example.test','password');const current=JSON.parse(values.get(key));current.expires_at=1;values.set(key,JSON.stringify(current));refreshFails=true;await assert.rejects(()=>first.request('/data'));assert(!first.hasSession());
 console.log('PASS: cross-page persistence, no password storage, expiry refresh, single refresh for concurrent reads, sign-out, revoked refresh.');
})().catch(error=>{console.error(error);process.exitCode=1});
