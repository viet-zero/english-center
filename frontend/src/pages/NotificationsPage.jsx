import React,{useCallback,useEffect,useState} from 'react';
import {api} from '../services/api.js';

const kinds={ACTIVITY:'Hoạt động',CLASS:'Lớp học',ENROLLMENT:'Đăng ký',PLACEMENT:'Xếp lớp',PAYMENT:'Thanh toán',REQUEST:'Yêu cầu',EXAM:'Lịch thi',SYSTEM:'Hệ thống'};
const formatTime=value=>value?new Intl.DateTimeFormat('vi-VN',{dateStyle:'medium',timeStyle:'short'}).format(new Date(value)):'—';

export default function NotificationsPage({onNavigate}) {
  const [page,setPage]=useState(1),[inbox,setInbox]=useState(null),[busy,setBusy]=useState(false),[error,setError]=useState('');
  const refresh=useCallback(async()=>{setBusy(true);try{setInbox(await api.notifications(page,20));setError('');}catch{setError('Không tải được danh sách thông báo.');}finally{setBusy(false);}},[page]);
  useEffect(()=>{refresh();},[refresh]);
  function notifyInboxChanged(){window.dispatchEvent(new Event('red-english:notifications-updated'));}
  async function read(id){setBusy(true);try{await api.markNotificationRead(id);notifyInboxChanged();await refresh();}catch{setError('Không đánh dấu được thông báo.');}finally{setBusy(false);}}
  async function readAll(){setBusy(true);try{await api.markAllNotificationsRead();notifyInboxChanged();await refresh();}catch{setError('Không đánh dấu được thông báo.');}finally{setBusy(false);}}
  async function open(item){if(!item.isRead)await read(item.id);if(item.href)onNavigate(item.href);}
  const pages=Math.max(1,Math.ceil((inbox?.total??0)/20));
  return <section className="panel notifications-page">
    <div className="results-bar"><h1>Thông báo</h1>{Boolean(inbox?.unread)&&<button type="button" className="outline" disabled={busy} onClick={readAll}>Đánh dấu tất cả đã đọc</button>}</div>
    {error&&<p role="alert" className="notice">{error}<button type="button" disabled={busy} onClick={refresh}>Thử lại</button></p>}
    {busy&&!inbox&&<p role="status">Đang tải thông báo…</p>}
    {inbox&&inbox.items.length===0&&<p>Chưa có thông báo.</p>}
    <div className="notification-page-list">{inbox?.items.map(item=><article className={item.isRead?'notification-item':'notification-item unread'} key={item.id}>
      <div className="notification-item-meta"><span>{kinds[item.type]??item.type}</span><span>{item.isRead?'Đã đọc':'Chưa đọc'}</span></div>
      {item.href?<button type="button" className="notification-open" onClick={()=>open(item)}>{item.message}</button>:<p>{item.message}</p>}
      <time dateTime={item.createdAt}>{formatTime(item.createdAt)}</time>
      {!item.isRead&&<button type="button" className="outline notification-read-one" disabled={busy} onClick={()=>read(item.id)}>Đánh dấu đã đọc</button>}
    </article>)}</div>
    {inbox?.total>20&&<div className="action-row pager"><button type="button" className="secondary" disabled={page===1||busy} onClick={()=>setPage(value=>value-1)}>Trang trước</button><span>Trang {page}/{pages}</span><button type="button" className="secondary" disabled={page>=pages||busy} onClick={()=>setPage(value=>value+1)}>Trang sau</button></div>}
  </section>;
}
