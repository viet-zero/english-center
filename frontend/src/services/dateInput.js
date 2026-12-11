export function parseDateTime(raw,time=false) {
  const match=/^(\d{1,2})\/(\d{1,2})\/(\d{4})(?:\s+(\d{1,2}):(\d{2}))?$/.exec(raw.trim());
  if(!match || (time && !match[4]) || (!time && match[4]))return '';
  const [,d,m,y,h='00',n='00']=match;
  if(Number(y)<1000)return '';
  const date=new Date(Number(y),Number(m)-1,Number(d),Number(h),Number(n));
  if(date.getFullYear()!==Number(y)||date.getMonth()+1!==Number(m)||date.getDate()!==Number(d)||date.getHours()!==Number(h)||date.getMinutes()!==Number(n))return '';
  return y+'-'+m.padStart(2,'0')+'-'+d.padStart(2,'0')+(time?'T'+h.padStart(2,'0')+':'+n:'');
}
export function dateError(draft,time,min,max,minMessage) {
  if(!draft.trim())return 'Vui lòng nhập '+(time?'ngày và giờ.':'ngày.');
  const iso=parseDateTime(draft,time);
  if(!iso)return time?'Nhập ngày giờ hợp lệ theo dd/MM/yyyy HH:mm.':'Nhập ngày hợp lệ theo dd/MM/yyyy.';
  if(min && iso<min)return minMessage || 'Ngày phải từ '+min.slice(0,10).split('-').reverse().join('/')+' trở đi.';
  if(max && iso>max)return 'Ngày không được sau '+max.slice(0,10).split('-').reverse().join('/')+'.';
  return '';
}
