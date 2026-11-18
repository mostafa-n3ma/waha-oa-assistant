// Run with: NODE_PATH=/path/to/pglite/node_modules node tests/approval-access.cjs
const {PGlite}=require('@electric-sql/pglite');
const {readFileSync}=require('node:fs');
const {resolve}=require('node:path');
const assert=require('node:assert/strict');
(async()=>{
 const db=new PGlite();
 const migration=name=>readFileSync(resolve(__dirname,'../../waha_duties_planner/supabase/migrations/'+name),'utf8');
 await db.exec(`create role anon; create role authenticated; create schema auth;
 create table auth.users(id uuid primary key);
 create function auth.uid() returns uuid language sql as $$ select nullif(current_setting('request.jwt.claim.sub',true),'')::uuid $$;
 grant usage on schema public,auth to anon,authenticated;
 insert into auth.users values ('00000000-0000-0000-0000-000000000001'),('00000000-0000-0000-0000-000000000002');`);
 for(const file of ['202610100001_oa_application_cache.sql','202610100002_oa_tracking_employees.sql','202610100003_tracking_access_approval.sql','202610120001_tracking_current_period.sql'])await db.exec(migration(file));
 await db.exec(`insert into public.oa_tracking_admins values('00000000-0000-0000-0000-000000000001'),('00000000-0000-0000-0000-000000000002');
 insert into public.oa_application_cache(owner_id,oa_username,run_id,flow_id,employee_id,application_type,bucket,payload) values
 ('00000000-0000-0000-0000-000000000001','oa','ours','127','544','OVERTIME','TRACKING',jsonb_build_object('current_step','Step3','current_user','HR','application_date',(now() at time zone 'Asia/Baghdad')::date::text)),
 ('00000000-0000-0000-0000-000000000001','oa','wrong-employee','127','551','OVERTIME','TODO',jsonb_build_object('application_date',(now() at time zone 'Asia/Baghdad')::date::text)),
 ('00000000-0000-0000-0000-000000000002','oa','wrong-owner','127','544','OVERTIME','TODO',jsonb_build_object('application_date',(now() at time zone 'Asia/Baghdad')::date::text));`);
 async function role(name,id=''){await db.exec('reset role');await db.query("select set_config('request.jwt.claim.sub',$1,false)",[id]);await db.exec('set role '+name);}
 async function rpc(name,args){return (await db.query(`select public.${name}(${args.map((_,i)=>'$'+(i+1)).join(',')}) as result`,args)).rows[0].result;}
 const first='a'.repeat(64),second='b'.repeat(64),third='c'.repeat(64),fourth='d'.repeat(64);
 await role('anon');
 assert.equal((await db.query('select * from public.tracking_employee_choices()')).rows.length,42);
 await assert.rejects(()=>db.query('select * from public.oa_tracking_employees'));
 await assert.rejects(()=>db.query('select * from public.oa_tracking_access_requests'));
 const request=await rpc('tracking_request_access',['544',first]);assert.match(request.reference,/^\d{4}$/);
 assert.equal((await rpc('tracking_request_access',['544',first])).reference,request.reference);
 await assert.rejects(()=>rpc('tracking_request_access',['551',first]));
 const request2=await rpc('tracking_request_access',['551',second]);assert.notEqual(request.reference,request2.reference);
 await assert.rejects(()=>rpc('tracking_my_applications',[first]));
 assert.equal((await rpc('tracking_check_access',[request.reference])).status,'unknown');
 await assert.rejects(()=>rpc('tracking_admin_requests',[]));
 await role('authenticated','00000000-0000-0000-0000-000000000001');
 const rows=await rpc('tracking_admin_requests',[]);assert.equal(rows.length,2);assert.ok(!('browser_secret_hash' in rows[0]));
 const id=rows.find(r=>r.employee_id==='544').id;const id2=rows.find(r=>r.employee_id==='551').id;
 await rpc('tracking_decide_access',[id,'approve']);await rpc('tracking_decide_access',[id2,'reject']);
 await assert.rejects(()=>rpc('tracking_decide_access',[id,'approve']));
 await role('anon');assert.equal((await rpc('tracking_check_access',[first])).status,'approved');
 const applications=await rpc('tracking_my_applications',[first]);assert.deepEqual(applications.map(a=>a.run_id),['ours']);assert.equal(applications[0].current_step,'Step3');
 await assert.rejects(()=>rpc('tracking_my_applications',[second]));
 assert.equal((await rpc('tracking_check_access',[second])).status,'rejected');
 await role('authenticated','00000000-0000-0000-0000-000000000002');await assert.rejects(()=>rpc('tracking_decide_access',[id,'revoke']));
 await role('authenticated','00000000-0000-0000-0000-000000000001');await rpc('tracking_decide_access',[id,'revoke']);
 await role('anon');await assert.rejects(()=>rpc('tracking_my_applications',[first]));assert.equal((await rpc('tracking_check_access',[first])).status,'revoked');
 await rpc('tracking_request_access',['544',third]);
 await role('postgres');await db.query("update public.oa_tracking_access_requests set expires_at=now()-interval '1 minute' where browser_secret_hash=encode(sha256(convert_to($1,'UTF8')),'hex')",[third]);
 await role('anon');assert.equal((await rpc('tracking_check_access',[third])).status,'expired');await assert.rejects(()=>rpc('tracking_my_applications',[third]));
 await rpc('tracking_request_access',['544',fourth]);await rpc('tracking_end_access',[fourth]);assert.equal((await rpc('tracking_check_access',[fourth])).status,'revoked');
 await db.close();console.log('PASS: approval, rejection, expiry, revocation, browser binding, RLS, employee/owner isolation and current workflow fields.');
})().catch(error=>{console.error(error);process.exitCode=1});
