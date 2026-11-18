'use strict';
window.WahaI18n=(()=>{
 const translations={
 'Waha Tracking Board':'لوحة متابعة الواحة',
 'Waha Tracking Board · Access requests':'لوحة متابعة الواحة · طلبات الدخول',
 'Waha Tracking Board · Employee directory':'لوحة متابعة الواحة · دليل الموظفين',
 'Access requests · Waha Tracking Board':'طلبات الدخول · لوحة متابعة الواحة',
 'Employee phones · Waha Tracking Board':'أرقام الموظفين · لوحة متابعة الواحة',
 'EMPLOYEE PORTAL':'بوابة الموظفين','Track your applications':'تابع طلباتك',
 'Select your name, then ask for approval through WhatsApp.':'اختر اسمك، ثم اطلب الموافقة عبر واتساب.',
 'Your name':'اسمك','Choose your name':'اختر اسمك','Request access':'طلب الدخول',
 'Your approval reference:':'رقم طلب الموافقة:',
 'Send your name and this reference to the administrator on WhatsApp. Keep this page open while waiting.':'أرسل اسمك ورقم الطلب إلى المسؤول عبر واتساب. أبقِ هذه الصفحة مفتوحة أثناء الانتظار.',
 'Request approval on WhatsApp':'طلب الموافقة عبر واتساب','Refresh applications':'تحديث الطلبات',
 'Bookmark this page to open your board again on this browser.':'احفظ هذه الصفحة في المفضلة لفتح لوحتك مجدداً من هذا المتصفح.',
 'Connecting…':'جارٍ الاتصال…','Request access again':'طلب الدخول مجدداً','Sign out':'تسجيل الخروج','Cancel request':'إلغاء الطلب','Waha OA Assistance':'مساعد الواحة',
 'Employee access requests':'طلبات دخول الموظفين',
 'Approve only after the person contacting you on WhatsApp matches the requested employee and four-digit reference. Approval shares only applications synced under your Supabase account.':'وافق فقط بعد التأكد من أن الشخص الذي يتواصل معك عبر واتساب هو الموظف المسجل في الطلب وأن رقم الطلب مطابق. الموافقة تتيح له فقط الطلبات المزامنة من حسابك في Supabase.',
 'Manage employee phone numbers':'إدارة أرقام هواتف الموظفين','Access approval dashboard':'لوحة الموافقة على الدخول',
 'Administrator sign-in':'تسجيل دخول المسؤول','Use your Supabase administrator account.':'استخدم حساب المسؤول في Supabase.',
 'Email':'البريد الإلكتروني','Password':'كلمة المرور','Sign in':'تسجيل الدخول','Refresh requests':'تحديث طلبات الدخول',
 'Employee phone numbers':'أرقام هواتف الموظفين',
 'Add each employee’s registered phone number, including the country code. Save each item separately. Leave the field empty for employees without a registered number.':'أضف رقم هاتف كل موظف مع رمز الدولة واحفظه بشكل منفصل. اترك الحقل فارغاً إذا لم يكن للموظف رقم مسجل.',
 'Search name or employee code':'ابحث بالاسم أو رقم الموظف','Search employees':'البحث عن الموظفين','Phone number':'رقم الهاتف','Save':'حفظ','Saving…':'جارٍ الحفظ…','Saved':'تم الحفظ',
 'Enter the country code and number, for example +9647XXXXXXXXX.':'أدخل رمز الدولة ورقم الهاتف، مثل ‎+9647XXXXXXXXX.',
 'No employee was updated. Check administrator access.':'لم يتم تحديث الموظف. تحقق من صلاحيات المسؤول.',
 'Employee directory loaded.':'تم تحميل دليل الموظفين.',
 'No employees found. Run the employee-directory migration first.':'لا يوجد موظفون. شغّل ترحيل دليل الموظفين أولاً.',
 'Sign in to manage employee phone numbers.':'سجّل الدخول لإدارة أرقام الموظفين.',
 'This account is not authorized to edit employee phones. Add its user UUID to oa_tracking_admins in the SQL Editor.':'هذا الحساب غير مخوّل لتعديل أرقام الموظفين. أضف معرّف الحساب إلى جدول oa_tracking_admins في محرر SQL.',
 'No applications have been synced for you yet.':'لم تتم مزامنة أي طلبات لك بعد.',
 'No applications for the current period.':'لا توجد طلبات للفترة الحالية.',
 'Leave balance: Not synced yet':'رصيد الإجازات: لم تتم المزامنة بعد','Overtime balance: Not synced yet':'رصيد العمل الإضافي: لم تتم المزامنة بعد','Balance display needs the latest Supabase migration.':'عرض الرصيد يحتاج إلى أحدث ترحيل في Supabase.','Saved balances could not be loaded.':'تعذر تحميل الأرصدة المحفوظة.',
 'Annual leave':'الإجازات السنوية','Check leave balance':'فحص رصيد الإجازات','Check overtime balance':'فحص رصيد العمل الإضافي','Annual leave balance':'رصيد الإجازات السنوية','Overtime balance':'رصيد العمل الإضافي','Close':'إغلاق','Checking balance…':'جارٍ فحص الرصيد…','Balance checking needs the latest Supabase migration.':'فحص الرصيد يحتاج إلى أحدث ترحيل في Supabase.','OA session is unavailable. Ask the administrator to sign in to OA and sync the session.':'جلسة OA غير متاحة. اطلب من المسؤول تسجيل الدخول إلى OA ومزامنة الجلسة.','Could not check OA balance. Ask the administrator to sign in to OA again, then retry.':'تعذر فحص رصيد OA. اطلب من المسؤول إعادة تسجيل الدخول إلى OA ثم حاول مجدداً.',
 'Leave':'إجازة','Overtime':'عمل إضافي','Urgent work':'عمل عاجل','Workday and rest day swap':'تبديل أيام العمل والراحة','Application':'طلب',
 'To do':'بانتظار الإرسال','In progress':'قيد الإجراء','Completed':'مكتمل',
 'Waiting for administrator approval…':'بانتظار موافقة المسؤول…','Access approved.':'تمت الموافقة على الدخول.',
 'Your request was rejected. Contact the administrator.':'تم رفض طلبك. تواصل مع المسؤول.',
 'Your access request or session expired.':'انتهت صلاحية طلب الدخول أو الجلسة.',
 'Your access was revoked.':'تم إلغاء صلاحية دخولك.','This browser has no active request.':'لا يوجد طلب دخول نشط لهذا المتصفح.',
 'Access is unavailable.':'الدخول غير متاح.','Select your name to request access.':'اختر اسمك لطلب الدخول.',
 'Choose your name to get started.':'اختر اسمك للبدء.','Signed out.':'تم تسجيل الخروج.',
 'Unable to connect. Try again.':'تعذّر الاتصال. حاول مجدداً.',
 'Website configuration is unavailable.':'إعدادات الموقع غير متاحة.','Website configuration is incomplete.':'إعدادات الموقع غير مكتملة.',
 'Set SUPABASE_URL and SUPABASE_PUBLISHABLE_KEY on the website server.':'اضبط عنوان Supabase ومفتاحه العام في إعدادات الموقع.',
 'Requests updated. Verify identity on WhatsApp before approving.':'تم تحديث الطلبات. تحقق من الهوية عبر واتساب قبل الموافقة.',
 'No access requests yet.':'لا توجد طلبات دخول بعد.','Approve':'موافقة','Reject':'رفض','Revoke access':'إلغاء صلاحية الدخول',
 'Signing in…':'جارٍ تسجيل الدخول…','Sign in with your approved Supabase administrator account.':'سجّل الدخول بحساب المسؤول المعتمد في Supabase.',
 'This phone number is already assigned to another employee.':'رقم الهاتف مسجل لموظف آخر.',
 'Invalid sign-in session.':'جلسة تسجيل الدخول غير صالحة.','Please sign in.':'يرجى تسجيل الدخول.',
 'Administrator access required':'يلزم حساب مسؤول معتمد','Invalid login credentials':'البريد الإلكتروني أو كلمة المرور غير صحيحة',
 'Access denied':'الدخول مرفوض','Employee not found':'الموظف غير موجود','Request is no longer pending':'لم يعد الطلب بانتظار الموافقة',
 'Too many pending requests. Please try later.':'هناك طلبات كثيرة بانتظار الموافقة. حاول لاحقاً.',
 'Request not found':'الطلب غير موجود','You can only revoke your own approved sessions':'يمكنك إلغاء الجلسات التي وافقت عليها فقط',
 'Failed to fetch':'تعذّر الاتصال بالخادم'
 };
 const prefixes={'Leave balance: ':'رصيد الإجازات: ','Leave updated: ':'آخر تحديث للإجازات: ','Overtime balance (90 days): ':'رصيد العمل الإضافي (90 يوماً): ','Overtime balance (year): ':'رصيد العمل الإضافي (السنة): ','Overtime updated: ':'آخر تحديث للعمل الإضافي: ','Remaining days: ':'الأيام المتبقية: ','Used this year: ':'الأيام المستخدمة هذه السنة: ','Used this month: ':'الساعات المستخدمة هذا الشهر: ','Used in last 90 days: ':'الساعات المستخدمة خلال 90 يوماً: ','Remaining in last 90 days: ':'الساعات المتبقية خلال 90 يوماً: ','Used this year (hours): ':'الساعات المستخدمة هذه السنة: ','Remaining this year (hours): ':'الساعات المتبقية هذه السنة: ','Checked at: ':'وقت الفحص: ','Current period: ':'الفترة الحالية: ','Requested board: ':'اللوحة المطلوبة: ','Request expires at ':'تنتهي صلاحية الطلب عند ','ID: ':'رقم الطلب: ','Current step: ':'الخطوة الحالية: ','Currently handled by: ':'المسؤول الحالي: ','Application date: ':'تاريخ الطلب: ','Dates: ':'التواريخ: ','Work: ':'العمل: ','Rest: ':'الراحة: ','Last synced: ':'آخر مزامنة: ','Expires: ':'تنتهي الصلاحية: ','Save phone for ':'حفظ رقم الهاتف للموظف '};
 let language=localStorage.getItem('waha-language')||(navigator.language?.startsWith('ar')?'ar':'en');if(!['ar','en'].includes(language))language='en';
 const originals=new WeakMap();const attributes=new WeakMap();const originalTitle=document.title;
 function translate(text){if(language==='en')return text;if(translations[text])return translations[text];const balance=text.match(/^(Leave balance|Overtime balance \(90 days\)|Overtime balance \(year\)): (.+) (days|hours)$/);if(balance)return (prefixes[balance[1]+': ']||balance[1]+': ')+balance[2]+' '+(balance[3]==='days'?'يوم':'ساعة');for(const [prefix,arabic] of Object.entries(prefixes))if(text.startsWith(prefix))return arabic+text.slice(prefix.length);
  if(text.endsWith('’s applications'))return 'طلبات '+text.slice(0,-15);
  const statuses={pending:'بانتظار الموافقة',approved:'تمت الموافقة',rejected:'مرفوض',expired:'منتهي الصلاحية',revoked:'تم إلغاء الدخول'};
  const match=text.match(/^Status: (\w+) · Requested: (.*)$/);if(match)return 'الحالة: '+(statuses[match[1]]||match[1])+' · وقت الطلب: '+match[2];
  const action=text.match(/^(Approve|Reject|Revoke access) for (.*), reference (\d+)$/);if(action)return translations[action[1]]+' للموظف '+action[2]+'، رقم الطلب '+action[3];
  return text;
 }
 function apply(){
  document.documentElement.lang=language;document.documentElement.dir=language==='ar'?'rtl':'ltr';
  document.title=translate(originalTitle);
  const nodes=document.createTreeWalker(document.body,NodeFilter.SHOW_TEXT);let node;
  while((node=nodes.nextNode())){if(['SCRIPT','STYLE'].includes(node.parentElement?.tagName)||node.parentElement?.closest('[data-language-control]'))continue;
   const old=originals.get(node);const source=old&&node.textContent===old.last?old.source:node.textContent;const leading=source.match(/^\s*/)[0],trailing=source.match(/\s*$/)[0];const result=leading+translate(source.trim())+trailing;originals.set(node,{source,last:result});if(node.textContent!==result)node.textContent=result;
  }
  for(const el of document.querySelectorAll('[placeholder],[aria-label]'))for(const attr of ['placeholder','aria-label']){if(!el.hasAttribute(attr))continue;const cache=attributes.get(el)||{};const old=cache[attr];const current=el.getAttribute(attr);const source=old&&current===old.last?old.source:current;const result=translate(source);cache[attr]={source,last:result};attributes.set(el,cache);if(current!==result)el.setAttribute(attr,result);}
 }
 const time=value=>new Intl.DateTimeFormat('en-US',{hour:'numeric',minute:'2-digit',hour12:true}).format(new Date(value));
 const dateTime=value=>new Intl.DateTimeFormat(language==='ar'?'ar-IQ':'en-GB',{year:'numeric',month:'short',day:'numeric'}).format(new Date(value))+' · '+time(value);
 document.addEventListener('DOMContentLoaded',()=>{
  const selector=document.createElement('select');selector.setAttribute('data-language-control','');selector.setAttribute('aria-label','Language / اللغة');selector.className='language-switch';selector.innerHTML='<option value="en">English</option><option value="ar">العربية</option>';selector.value=language;
  selector.addEventListener('change',()=>{language=selector.value;localStorage.setItem('waha-language',language);apply();});document.querySelector('header').append(selector);
  const style=document.createElement('style');style.textContent='header{display:flex;align-items:center;gap:12px;flex-wrap:wrap}.language-switch{margin-inline-start:auto;width:auto;padding:8px 12px;border:1px solid #465449;border-radius:10px;background:#171c18;color:#fff;font:inherit}.reference,.code,input[type=email],input[type=tel]{direction:ltr;unicode-bidi:isolate}[dir=rtl] .reference,[dir=rtl] .code{letter-spacing:6px}';document.head.append(style);
  const observer=new MutationObserver(apply);
  const observe=()=>observer.observe(document.body,{childList:true,subtree:true,characterData:true,attributes:true,attributeFilter:['placeholder','aria-label']});
  apply();observe();window.addEventListener('pagehide',()=>observer.disconnect());window.addEventListener('pageshow',()=>{apply();observe();});
 });
 return {translate,time,dateTime};
})();
