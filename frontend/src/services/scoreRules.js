export function scoreRule(model='GENERAL_10') {
  return model==='TOEIC_LR'?{min:5,max:495,step:5}:model==='IELTS'?{min:0,max:9,step:0.5}:{min:0,max:10,step:0.01};
}
export function validScore(value,model='GENERAL_10') {
  if(value==null || String(value).trim()==='' || /[eE+\-]/.test(String(value)))return false;
  const n=Number(value),r=scoreRule(model),steps=n/r.step;
  return Number.isFinite(n) && n>=r.min && n<=r.max && Math.abs(steps-Math.round(steps))<1e-7;
}

export function entranceRule(model='GENERAL_10') {
  return model==='TOEIC_LR'?{min:10,max:990,step:5}:scoreRule(model);
}
export function validEntranceScore(value,model='GENERAL_10') {
  if(value==null || String(value).trim()==='' || /[eE+\-]/.test(String(value)))return false;
  const n=Number(value),r=entranceRule(model),steps=n/r.step;
  return Number.isFinite(n) && n>=r.min && n<=r.max && Math.abs(steps-Math.round(steps))<1e-7;
}
