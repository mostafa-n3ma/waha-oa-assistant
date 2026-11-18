'use strict';
window.WahaPeriod={
 current(now=new Date()){
  const parts=Object.fromEntries(new Intl.DateTimeFormat('en-US',{timeZone:'Asia/Baghdad',year:'numeric',month:'numeric',day:'numeric'}).formatToParts(now).map(p=>[p.type,p.value]));
  const month=Number(parts.month)-1-(Number(parts.day)<26?1:0),year=Number(parts.year);
  const iso=date=>date.toISOString().slice(0,10);
  return {start:iso(new Date(Date.UTC(year,month,26))),end:iso(new Date(Date.UTC(year,month+1,25)))};
 },
 matches(row,period){
  const valid=date=>typeof date==='string'&&/^\d{4}-\d{2}-\d{2}$/.test(date);
  const ranges=Array.isArray(row.activity_periods)?[...row.activity_periods]:[];
  if(row.swap)for(const field of ['work','rest'])ranges.push({start:row.swap[field+'_start'],end:row.swap[field+'_end']});
  const dated=ranges.filter(r=>r&&valid(r.start)&&valid(r.end||r.start));
  if(dated.length)return dated.some(r=>r.start<=period.end&&(r.end||r.start)>=period.start);
  return valid(row.application_date)&&row.application_date>=period.start&&row.application_date<=period.end;
 }
};
