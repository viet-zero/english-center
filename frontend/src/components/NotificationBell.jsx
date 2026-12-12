import React,{useCallback,useEffect,useRef,useState} from 'react';
import {api} from '../services/api.js';

const kinds={ACTIVITY:'Hoạt động',CLASS:'Lớp học',ENROLLMENT:'Đăng ký',PLACEMENT:'Xếp lớp',PAYMENT:'Thanh toán',REQUEST:'Yêu cầu',EXAM:'Lịch thi',SYSTEM:'Hệ thống'};
const formatTime=value=>value?new Intl.DateTimeFormat('vi-VN',{dateStyle:'short',timeStyle:'short'}).format(new Date(value)):'—';

export default function NotificationBell({onViewAll,onNavigate}) {
  const bellRef=useRef(null);
  const [inbox,setInbox]=useState(null);
  const [error,setError]=useState('');
  const [busy,setBusy]=useState(false);
  const refresh=useCallback(async signal=>{
    try{const next=await api.notifications(1,8,signal);if(!signal?.aborted){setInbox(next);setError('');}}
    catch{if(!signal?.aborted)setError('Không tải được thông báo.');}
  },[]);
  useEffect(()=>{
    const controller=new AbortController();
    refresh(controller.signal);
    const timer=setInterval(()=>refresh(controller.signal),15000);
    const update=()=>refresh(controller.signal);
    window.addEventListener('red-english:notifications-updated',update);
    return()=>{controller.abort();clearInterval(timer);window.removeEventListener('red-english:notifications-updated',update);};
  },[refresh]);
  useEffect(()=>{
    function close(event){if(bellRef.current?.open&&!bellRef.current.contains(event.target))bellRef.current.open=false;}
    function escape(event){if(event.key==='Escape'&&bellRef.current?.open){bellRef.current.open=false;bellRef.current.querySelector('summary')?.focus();}}
    document.addEventListener('pointerdown',close);document.addEventListener('focusin',close);document.addEventListener('keydown',escape);
    return()=>{document.removeEventListener('pointerdown',close);document.removeEventListener('focusin',close);document.removeEventListener('keydown',escape);};
  },[]);
  async function markRead(id){setBusy(true);try{await api.markNotificationRead(id);await refresh();return true;}catch{setError('Không đánh dấu được thông báo.');return false;}finally{setBusy(false);}}
  async function markAllRead(){setBusy(true);try{await api.markAllNotificationsRead();await refresh();}catch{setError('Không đánh dấu được thông báo.');}finally{setBusy(false);}}
  async function openItem(item){if(!item.isRead)await markRead(item.id);if(item.href)onNavigate(item.href);bellRef.current&&(bellRef.current.open=false);}
  return <details ref={bellRef} className="notifications" onToggle={event=>{if(event.currentTarget.open)refresh();}}>
    <summary aria-label={`Thông báo, ${inbox?.unread??0} chưa đọc`} title="Thông báo">
      <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" aria-hidden="true"><path d="M18 8a6 6 0 0 0-12 0c0 7-3 7-3 9h18c0-2-3-2-3-9M10 21h4"/></svg>
      {inbox?.unread>0&&<strong className="bell-count">{inbox.unread>99?'99+':inbox.unread}</strong>}
    </summary>
    <div className="notification-list" aria-label="Thông báo gần đây">
      <div className="notification-list-heading"><strong>Thông báo</strong><button type="button" className="outline" onClick={()=>{bellRef.current&&(bellRef.current.open=false);onViewAll();}}>Xem tất cả</button></div>
      {inbox?.unread>0&&<button type="button" className="outline notification-mark-all" disabled={busy} onClick={markAllRead}>Đánh dấu tất cả đã đọc</button>}
      {error&&<p role="alert">{error}</p>}
      {!inbox&&!error&&<p role="status">Đang tải…</p>}
      {inbox?.items.length===0&&<p>Chưa có thông báo.</p>}
      {inbox?.items.map(item=><article className={item.isRead?'notification-item':'notification-item unread'} key={item.id}>
        <div className="notification-item-meta"><span>{kinds[item.type]??item.type}</span><span>{item.isRead?'Đã đọc':'Chưa đọc'}</span></div>
        {item.href?<button type="button" className="notification-open" onClick={()=>openItem(item)}>{item.message}</button>:<p>{item.message}</p>}
        <time dateTime={item.createdAt}>{formatTime(item.createdAt)}</time>
        {!item.isRead&&<button type="button" className="outline notification-read-one" disabled={busy} onClick={()=>markRead(item.id)}>Đánh dấu đã đọc</button>}
      </article>)}
    </div>
  </details>;
}
