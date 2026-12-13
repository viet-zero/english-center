import MockSessions from './pages/MockSessions.jsx';
import React, { useCallback, useEffect, useRef, useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import StudentDashboard, { StudentProfile } from './pages/StudentDashboard.jsx';
import ActionDialog from './components/ActionDialog.jsx';
import HeaderIdentity from './components/HeaderIdentity.jsx';
import NotificationBell from './components/NotificationBell.jsx';
import NotificationsPage from './pages/NotificationsPage.jsx';
import GlobalSearch from './components/GlobalSearch.jsx';
import AcademicsPage from './pages/AcademicsPage.jsx';
import TeacherClassPage from './pages/TeacherClassPage.jsx';
import AccountsPage from './pages/AccountsPage.jsx';
import AccountingInvoicesPage from './pages/AccountingInvoicesPage.jsx';
import StudentRequestsPage from './pages/StudentRequestsPage.jsx';
import StudentRequestsWorkspace from './pages/StudentRequestsWorkspace.jsx';
import AccountantRefundsPage from './pages/AccountantRefundsPage.jsx';
import CompletionPage from './pages/CompletionPage.jsx';
import CollectionsPage from './pages/CollectionsPage.jsx';
const RevenuePage = React.lazy(() => import('./pages/RevenuePage.jsx'));
import PasswordRecoveryPage from './pages/PasswordRecoveryPage.jsx';
import CouponsPage from './pages/CouponsPage.jsx';
import PasswordPage from './pages/PasswordPage.jsx';
import AdminPage from './pages/AdminPage.jsx';
import DemonstrationPage from './pages/DemonstrationPage.jsx';
import ManagementCatalogPage from './pages/ManagementCatalogPage.jsx';
import CoursesPage from './pages/CoursesPage.jsx';
import StudentOrdersPage from './pages/StudentOrdersPage.jsx';
import LoginPage from './pages/LoginPage.jsx';
import ExamManagementPage from './pages/ExamManagementPage.jsx';
import RoomSchedulingPage from './pages/RoomSchedulingPage.jsx';
import TrainingPage from './pages/TrainingPage.jsx';
import TrainingRegistrationsPage from './pages/TrainingRegistrationsPage.jsx';
import TuitionPage from './pages/TuitionPage.jsx';
import OnlineReconciliationPage from './pages/OnlineReconciliationPage.jsx';
import WeekPage from './pages/WeekPage.jsx';
import WorkSchedulePage from './pages/WorkSchedulePage.jsx';
import { api } from './services/api.js';
import { parseTeacherClassRoute, teacherClassHref } from './services/teacherClassRoutes.js';

const menus = {
  STUDENT: ['Học viên', [['overview', 'Tổng quan'], ['orders', 'Khóa học của tôi'], ['courses', 'Đăng ký khóa học'], ['week', 'Lịch học & Lớp của tôi'],
    
    ['history', 'Lịch sử thanh toán'],
    ['notifications', 'Thông báo'], ['tuition', 'Học phí'], ['requests', 'Yêu cầu học vụ'], ['results', 'Kết quả và chứng chỉ'], ['mock-sessions', 'Thi thử theo khóa']]],
  TEACHER: ['Giảng viên', [['week', 'Thời khóa biểu'], ['teach', 'Lớp giảng dạy'], ['results', 'Kết quả'], ['mock-sessions', 'Thi thử theo khóa'], ['notifications', 'Thông báo']]],
  TRAINING_STAFF: ['Đào tạo', [['my-work', 'Lịch làm việc của tôi'], ['week', 'Lịch giảng dạy'], ['catalog', 'Danh mục đào tạo'], ['rooms', 'Xếp phòng'], ['exams', 'Lịch thi'], ['registrations', 'Đăng ký khóa học'], ['placement', 'Xếp lớp theo ca'], ['requests', 'Duyệt yêu cầu học viên'], ['results', 'Chốt kết quả cuối khóa'], ['create-student', 'Tạo tài khoản học viên'], ['mock-sessions', 'Thi thử theo khóa'], ['notifications', 'Thông báo']]],
  ACCOUNTANT: ['Kế toán', [['payment', 'Ghi nhận học phí'], ['requests', 'Hoàn tiền & bảo lưu'], ['revenue', 'Báo cáo doanh thu và tài chính'], ['invoice-lookup', 'Tra cứu hóa đơn'], ['online', 'Giao dịch và đối soát online'], ['notifications', 'Thông báo'], ['profile', 'Hồ sơ']]],
  ADMIN: ['Quản trị viên', [['demonstration','Trình diễn đồ án'], ['accounts', 'Quản lý tài khoản'], ['admin', 'Tạo tài khoản'], ['work', 'Lịch làm việc nhân viên'], ['admin-catalog', 'Tra cứu khóa học và lớp'], ['revenue', 'Báo cáo tài chính'], ['coupons', 'Mã giảm giá'], ['notifications', 'Thông báo']]],
};
const scopes = { STUDENT: 'student', TEACHER: 'teacher', TRAINING_STAFF: 'training' };
const ClassPlacementPage = React.lazy(() => import('./pages/ClassPlacementPage.jsx'));
const routePrefixes = { STUDENT: 'tai-khoan', TEACHER: 'giang-vien', TRAINING_STAFF: 'dao-tao',
  ACCOUNTANT: 'ke-toan', ADMIN: 'quan-tri' };
const studentPaths = { 'mock-sessions':'thi-thu', overview: 'tong-quan', orders: 'khoa-hoc', courses: 'dang-ky-khoa-hoc',
  week: 'lich-hoc', study: 'lop-hoc', chat: 'chat', mock: 'thi-thu-offline', practice: 'ket-qua-luyen-tap',
  international: 'bang-diem-quoc-te', rewards: 'doi-qua', results: 'ket-qua-va-chung-chi',
  history: 'lich-su-thanh-toan', paid: 'lich-su-thanh-toan/da-thanh-toan',
  notifications: 'thong-bao', tuition: 'hoc-phi', requests: 'yeu-cau', password: 'doi-mat-khau' };
const studentIcons = { overview: '⌂', orders: '▤', courses: '+', week: '▦', study: '▣', chat: '◌',
  mock: '✎', practice: '✓', international: '◎', results: '◆', rewards: '☆',
  history: '◷', notifications: '♧', tuition: '₫', requests: '↻', password: '⚿' };
const menuIcons = { overview:'⌂',orders:'▤',courses:'+',week:'▦',study:'▣',notifications:'♧',tuition:'₫',history:'◷',paid:'✓',requests:'↻',results:'◆',
  'mock-sessions':'✎',teach:'▣','my-work':'◷',catalog:'▤',rooms:'▦',exams:'◇',registrations:'＋',placement:'⇢','create-student':'＋',payment:'₫',revenue:'▥',
  'invoice-lookup':'⌕',online:'⇄',profile:'◉',accounts:'♙',admin:'＋',work:'◷','admin-catalog':'▤',coupons:'％',password:'⚿'};
const orderPages = ['orders', 'history', 'paid'];
const plannedPages = ['chat', 'mock', 'practice', 'international', 'rewards'];
const slug = (role, key) => role === 'STUDENT' ? studentPaths[key] : key;
const routeFor = (role, key) => '/' + routePrefixes[role] + '/' + slug(role, key);


export default function App() {
  const content = useRef(null);
  const location = useLocation();
  const go = useNavigate();
  const menuButton = useRef(null);
  const accountMenu = useRef(null);
  const [mobile, setMobile] = useState(() => matchMedia('(width < 768px)').matches);
  const [mobileMenu, setMobileMenu] = useState(false);
  const [desktopMenu, setDesktopMenu] = useState(true);
  const menuOpen = mobile ? mobileMenu : desktopMenu;

  function closeMobileMenu() {
    setMobileMenu(false);
    menuButton.current?.focus();
  }

  useEffect(() => {
    const media = matchMedia('(width < 768px)');
    function resize() {
      setMobile(media.matches);
      setMobileMenu(false);
    }
    media.addEventListener('change', resize);
    resize();
    return () => media.removeEventListener('change', resize);
  }, []);

  useEffect(() => {
    if (!mobileMenu) return;
    function onKeyDown(event) {
      if (event.key === 'Escape' && !event.defaultPrevented) closeMobileMenu();
    }
    document.addEventListener('keydown', onKeyDown);
    return () => document.removeEventListener('keydown', onKeyDown);
  }, [mobileMenu]);
  const [resetToken, setResetToken] = useState(() => {
    const url = new URL(window.location.href);
    const token = url.searchParams.get('reset_token') ?? '';
    if (token) {
      url.searchParams.delete('reset_token');
      window.history.replaceState(null, '', url.pathname + url.search + url.hash);
    }
    return token;
  });
  const [user, setUser] = useState(null);
  useEffect(() => {
    setMobileMenu(false);
  }, [location.key, user?.username]);
  useEffect(() => {
    function closeOutside(event) {
      if (accountMenu.current && !accountMenu.current.contains(event.target)) accountMenu.current.open = false;
    }
    function closeOnEscape(event) {
      if (event.key === 'Escape' && accountMenu.current?.open) {
        accountMenu.current.open = false;
        accountMenu.current.querySelector('summary')?.focus();
      }
    }
    document.addEventListener('pointerdown', closeOutside);
    document.addEventListener('keydown', closeOnEscape);
    return () => {
      document.removeEventListener('pointerdown', closeOutside);
      document.removeEventListener('keydown', closeOnEscape);
    };
  }, []);
  const [loading, setLoading] = useState(true);
  const [loggingOut, setLoggingOut] = useState(false);
  const [invoiceId, setInvoiceId] = useState('');
  const [error, setError] = useState('');
  const [workCounts,setWorkCounts]=useState({});
  const [teacherClassDirty, setTeacherClassDirty] = useState(false);
  const classHistoryRef = useRef({ href: window.location.pathname + window.location.search + window.location.hash, state: window.history.state, idx: window.history.state?.idx });
  const skipClassHistoryPop = useRef(false);
  useEffect(() => {
    classHistoryRef.current = { href: window.location.pathname + window.location.search + window.location.hash,
      state: window.history.state, idx: window.history.state?.idx };
  }, [location.key, location.pathname, location.search, location.hash]);
  useEffect(() => {
    if (!teacherClassDirty || !location.pathname.startsWith('/giang-vien/lop-hoc/')) return;
    const guardClassHistory = event => {
      if (skipClassHistoryPop.current) { skipClassHistoryPop.current = false; return; }
      if (window.confirm('Bạn có thay đổi chưa lưu. Rời trang sẽ bỏ các thay đổi này. Tiếp tục?')) {
        setTeacherClassDirty(false);
        return;
      }
      event.stopImmediatePropagation();
      const from = classHistoryRef.current.idx;
      const to = event.state?.idx;
      if (Number.isInteger(from) && Number.isInteger(to) && from !== to) {
        skipClassHistoryPop.current = true;
        window.history.go(from - to);
      } else {
        window.history.pushState(classHistoryRef.current.state, '', classHistoryRef.current.href);
      }
    };
    window.addEventListener('popstate', guardClassHistory, true);
    return () => window.removeEventListener('popstate', guardClassHistory, true);
  }, [teacherClassDirty, location.pathname]);
  const [selectedOrder, setSelectedOrder] = useState(null);
  const context = location.state?.context;
  const backToOrder = location.state?.backToOrder;
  const [dark, setDark] = useState(() => localStorage.getItem('ec-theme') === 'dark');
  const roles = user?.roles.filter(role => menus[role]) ?? [];
  const [, prefix, ...segments] = location.pathname.split('/');
  const role = roles.find(value => routePrefixes[value] === prefix) ?? roles[0];
  const [completionTestMode, setCompletionTestMode] = useState(null);
  const [completionTestAvailable, setCompletionTestAvailable] = useState(null);
  const [savingCompletionTestMode, setSavingCompletionTestMode] = useState(false);

  useEffect(()=>{
    if(!user||!role){setWorkCounts({});return;}
    const controller=new AbortController();
    const refresh=()=>api.workQueueCounts(role,controller.signal).then(counts=>{if(!controller.signal.aborted)setWorkCounts(counts);}).catch(()=>{});
    refresh();
    const timer=setInterval(refresh,15000);
    window.addEventListener('work-queue-refresh',refresh);
    return()=>{controller.abort();clearInterval(timer);window.removeEventListener('work-queue-refresh',refresh);};
  },[user?.username,role,location.pathname]);
  const [completionTestModeError, setCompletionTestModeError] = useState('');

  useEffect(() => {
    document.documentElement.dataset.theme = dark ? 'dark' : 'light';
    localStorage.setItem('ec-theme', dark ? 'dark' : 'light');
  }, [dark]);

  useEffect(() => {
    setSelectedOrder(null);
  }, [user?.username]);

  const onError = useCallback(failure => {
    if (failure?.status === 401) {
      setUser(null);
      setInvoiceId('');
    }
    setError(failure?.message ?? '');
  }, []);

  useEffect(() => {
    if (role !== 'ADMIN') { setCompletionTestMode(null); setCompletionTestAvailable(null); setCompletionTestModeError(''); return; }
    let active = true;
    setCompletionTestMode(null);
    setCompletionTestAvailable(null);
    setCompletionTestModeError('');
    api.completionTestMode().then(data => { if (active) { setCompletionTestAvailable(Boolean(data.available)); setCompletionTestMode(Boolean(data.enabled)); } })
      .catch(failure => {
        if (!active) return;
        setCompletionTestModeError(failure?.message ?? 'Không tải được trạng thái Test.');
        onError(failure);
      });
    return () => { active = false; };
  }, [role, user?.username, onError]);

  useEffect(() => {
    let active = true;
    api.me().then(session => { if (active) setUser(session); })
      .catch(failure => { if (active && failure.status !== 401) onError(failure); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [onError]);

  async function logout() {
    if (teacherClassDirty && !window.confirm('Bạn có thay đổi chưa lưu. Đăng xuất sẽ bỏ các thay đổi này. Tiếp tục?')) return;
    setTeacherClassDirty(false);
    setLoggingOut(true);
    try {
      await api.logout();
      setUser(null);
      setInvoiceId('');
      setSelectedOrder(null);
      setError('');
    } catch (failure) {
      onError(failure);
    } finally {
      setLoggingOut(false);
    }
  }

  useEffect(() => {
    if (role !== 'ADMIN') return;
    const sync = event => {
      setCompletionTestAvailable(Boolean(event.detail.available));
      setCompletionTestMode(Boolean(event.detail.enabled));
      setCompletionTestModeError('');
    };
    window.addEventListener('completion-test-mode-changed', sync);
    return () => window.removeEventListener('completion-test-mode-changed', sync);
  }, [role]);
  if (resetToken) return <>
    <header><div className="header-inner"><div className="brand"><img className="brand-logo" src="/red-english-logo.png?v=2" alt="Red English" width="1254" height="1254" /></div></div></header>
    <main><PasswordRecoveryPage token={resetToken} onBack={() => {
      setResetToken('');
      setLoading(true);
      setInvoiceId('');
      setSelectedOrder(null);
      api.me().then(setUser).catch(() => setUser(null)).finally(() => setLoading(false));
    }} /></main>
  </>;

  if (user?.mustChangePassword) return <ActionDialog title="Đổi mật khẩu lần đầu" onClose={logout} busy={loggingOut}>
    <p>Tài khoản mới cần đổi mật khẩu trước khi sử dụng các chức năng.</p>
    {error && <p role="alert" className="notice">{error}</p>}
    <PasswordPage embedded onError={onError} onChanged={() => {
      setUser(null); setInvoiceId(''); setSelectedOrder(null);
      setError('Đã đổi mật khẩu. Vui lòng đăng nhập lại.');
    }} />
    <button type="button" className="outline" onClick={logout} disabled={loggingOut}>Đăng xuất</button>
  </ActionDialog>;

  async function toggleCompletionTestMode() {
    if (savingCompletionTestMode) return;
    if (completionTestMode === null) {
      setSavingCompletionTestMode(true);
      setCompletionTestModeError('');
      try {
        const result = await api.completionTestMode();
        setCompletionTestAvailable(Boolean(result.available));
        setCompletionTestMode(Boolean(result.enabled));
        setError('');
      } catch (failure) {
        setCompletionTestModeError(failure?.message ?? 'Không tải được trạng thái Test.');
        onError(failure);
      } finally { setSavingCompletionTestMode(false); }
      return;
    }
    const enabled = !completionTestMode;
    const prompt = enabled
      ? 'Bật điều khiển trình diễn cho dữ liệu DEMO? Điểm, học phí và điều kiện cấp chứng nhận vẫn được kiểm tra.'
      : 'Tắt Test? Kết quả và chứng chỉ đã tạo sẽ không bị xóa.';
    if (!window.confirm(prompt)) return;
    setSavingCompletionTestMode(true);
    setError('');
    try {
      const result = await api.setCompletionTestMode(enabled);
      setCompletionTestAvailable(Boolean(result.available));
      setCompletionTestMode(Boolean(result.enabled));
      setCompletionTestModeError('');
    } catch (failure) { setCompletionTestModeError(failure?.message ?? 'Không đổi được chế độ Test.'); onError(failure); }
    finally { setSavingCompletionTestMode(false); }
  }
  const links = role ? [...menus[role][1], ['password', role === 'STUDENT' ? 'Hồ sơ & Đổi mật khẩu' : 'Đổi mật khẩu']] : [];
  const path = segments.filter(Boolean).join('/');
  const currentPath = role === 'STUDENT' && ['lich-su-thanh-toan/cho-thanh-toan', studentPaths.paid].includes(path) ? studentPaths.history : role === 'STUDENT' && path === studentPaths.study ? studentPaths.week : path;
  const teacherClassRoute = role === 'TEACHER' ? parseTeacherClassRoute(location.pathname) : null;
  const teacherClassId = teacherClassRoute?.classId ?? null;
  const teacherClassTab = teacherClassRoute?.tab ?? null;
  const page = teacherClassId ? 'teach-detail' : role && currentPath === 'search' ? 'search' : links.find(([key]) => slug(role, key) === currentPath)?.[0] ?? links[0]?.[0];
  const functionLinks=links.filter(([key])=>!['password','profile'].includes(key));
  const accountLinks=role==='ACCOUNTANT'?['profile','password']:['password'];
  const orderPage = orderPages.includes(page);

  function canLeaveTeacherClass() {
    return !(role === 'TEACHER' && teacherClassId && teacherClassDirty)
      || window.confirm('Bạn có thay đổi chưa lưu. Rời trang sẽ bỏ các thay đổi này. Tiếp tục?');
  }

  function navigate(key, id, keepOrder = false) {
    const target = role === 'STUDENT' && key === 'tuition' ? 'history' : role === 'STUDENT' && key === 'study' ? 'week' : key;
    if (!links.some(([value]) => value === target)) return;
    if (!canLeaveTeacherClass()) return;
    setTeacherClassDirty(false);
    if (mobileMenu) closeMobileMenu();
    content.current?.scrollTo(0, 0);
    setError('');
    if (key === 'tuition') setInvoiceId(id ?? '');
    if (!keepOrder) setSelectedOrder(null);

    go(routeFor(role, target), { state: { context: id == null ? null : { key, id }, backToOrder: keepOrder } });
  }

  function showSearchResults(query) {
    if (!canLeaveTeacherClass()) return;
    setTeacherClassDirty(false);
    content.current?.scrollTo(0, 0);
    go('/' + routePrefixes[role] + '/search?' + new URLSearchParams({ q: query }));
  }

  function openSearchOrder(item) {
    navigate('orders');
    setSelectedOrder(item);
  }

  return <div className={user ? 'portal-shell' : undefined}>
    <header><div className="header-inner">
      <div className="portal-brand">
        {user && <button ref={menuButton} type="button" className="sidebar-toggle"
          aria-controls="portal-sidebar" aria-expanded={menuOpen}
          aria-label={menuOpen ? 'Ẩn thanh bên' : 'Mở thanh bên'} onClick={() => {
            if (mobile) setMobileMenu(!mobileMenu);
            else setDesktopMenu(!desktopMenu);
          }}>
          <span aria-hidden="true">{mobile && menuOpen ? '×' : '☰'}</span>
        </button>}
        <div className="brand"><img className="brand-logo" src="/red-english-logo.png?v=2" alt="Red English" width="1254" height="1254" /></div>
      </div>
      <div className="session">{user?.demoDatasetId && <span className="status-badge status-warning">DEMO</span>}
        {role && <GlobalSearch key={user.username + role} role={role} user={user}
          onNavigate={navigate} onOrder={openSearchOrder} onSearch={showSearchResults} />}
        {user && <>
          <NotificationBell key={user.username+role} onViewAll={() => navigate('notifications')}
            onNavigate={key=>{if(links.some(([value])=>value===key))navigate(key);}} />
          <details ref={accountMenu} className="account-menu">
            <summary aria-label="Mở menu tài khoản"><HeaderIdentity key={user.username + role} user={user} label={menus[role]?.[0]} /><span aria-hidden="true">⌄</span></summary>
            <div className="account-menu-panel">
              <button type="button" className="secondary" onClick={() => navigate('password')}>Hồ sơ & đổi mật khẩu</button>
              <button type="button" className="secondary" onClick={() => setDark(!dark)}>{dark ? 'Chuyển sang chế độ sáng' : 'Chuyển sang chế độ tối'}</button>
              <button type="button" className="danger" onClick={logout} disabled={loggingOut}>Đăng xuất</button>
            </div>
          </details>
        </>}
      </div>
    </div></header>
    <div className={user ? (menuOpen ? 'portal' : 'portal sidebar-collapsed') : ''}>
      {user && mobile && mobileMenu && <div className="sidebar-backdrop" aria-hidden="true" onClick={closeMobileMenu} />}
      {user && <aside id="portal-sidebar" className="sidebar" hidden={!menuOpen}>
        {role && <label className="sidebar-role-picker"><span>Vai trò</span><select aria-label="Vai trò" value={role} disabled={roles.length<2} onChange={event => {
          const nextRole = event.target.value;
          if (!canLeaveTeacherClass()) { event.target.value = role; return; }
          setTeacherClassDirty(false);
          if (mobileMenu) closeMobileMenu();
          setSelectedOrder(null);
          go(routeFor(nextRole, menus[nextRole][1][0][0]));
          setError('');
        }}>
          {roles.map(value => <option key={value} value={value}>{menus[value][0]}</option>)}
        </select></label>}
        {role === 'ADMIN' && <button type="button" className="sidebar-test-toggle" aria-pressed={Boolean(completionTestMode)}
          disabled={savingCompletionTestMode || completionTestAvailable === false || (completionTestMode === null && !completionTestModeError)}
          onClick={toggleCompletionTestMode}
          title={completionTestModeError || (completionTestAvailable === false
            ? 'Chế độ Test chỉ khả dụng khi kết nối cơ sở dữ liệu QA cục bộ.'
            : completionTestMode === null ? 'Đang kiểm tra trạng thái Test' : 'Bật hoặc tắt chế độ Test')}>
          {savingCompletionTestMode ? 'Test · Đang xử lý…' : completionTestAvailable === false
            ? 'Test · Chỉ dùng trên QA cục bộ'
            : completionTestMode === null
              ? completionTestModeError ? 'Test · Lỗi tải · Thử lại' : 'Test · Đang kiểm tra…'
              : completionTestMode ? '✓ Test · Đang bật' : '○ Test · Đang tắt'}
        </button>}
        {role === 'STUDENT' && <StudentProfile user={user} compact />}
        <nav aria-label="Chức năng" className="sidebar-navigation"><div className="nav-group">
          {functionLinks.map(([key,label])=>{
            const count=Number(workCounts[key]??0);
            return <button className="sidebar-nav-item" key={key}
              aria-current={(page===key||key==='history'&&page==='paid'||page==='teach-detail'&&key==='teach')?'page':undefined}
              aria-label={count>0?`${label}, ${count} việc cần xử lý`:label} onClick={()=>navigate(key)}>
              <span className="sidebar-nav-icon" aria-hidden="true">{menuIcons[key]??'•'}</span>
              <span className="sidebar-nav-label">{label}</span>
              {count>0&&<span className="work-alert" title={`${count} việc cần xử lý`}><span aria-hidden="true">!</span><span>{count>99?'99+':count}</span></span>}
            </button>;
          })}
          <div className="sidebar-account-title">Tài khoản</div>
          {accountLinks.map(key=>{
            const label=links.find(([id])=>id===key)?.[1]??key;
            return <button className="sidebar-nav-item" key={key} aria-current={page===key?'page':undefined} onClick={()=>navigate(key)}>
              <span className="sidebar-nav-icon" aria-hidden="true">{menuIcons[key]??'•'}</span><span className="sidebar-nav-label">{label}</span>
            </button>;
          })}
        </div></nav>
      </aside>}
      <main ref={content} inert={Boolean(user && mobile && mobileMenu)}>
        {error && <p className="notice" role="alert">{error}</p>}
        {loading && <p role="status">Đang kiểm tra phiên đăng nhập…</p>}
        {!loading && !user && <LoginPage onLogin={session => { setError(''); setUser(session); }} />}
        {page === 'week' && (role === 'STUDENT'
          ? <StudentSchedule key={context?.key === 'study' ? context.id : 'week'} openedClass={context?.key === 'study' ? context.id : null} onRegister={() => navigate('courses')} onError={onError} />
          : <WeekPage key={role} scope={scopes[role]} onError={onError} />)}
        {page === 'search' && <GlobalSearch role={role} user={user}
          query={new URLSearchParams(location.search).get('q') ?? ''}
          onNavigate={navigate} onOrder={openSearchOrder} />}
        {page === 'work' && <WorkSchedulePage admin onError={onError} />}
        {page === 'my-work' && <WorkSchedulePage onError={onError} />}
        {page === 'overview' && <StudentDashboard key={user.username} user={user} onNavigate={navigate} />}
        {page === 'notifications' && <NotificationsPage onNavigate={key=>{if(links.some(([value])=>value===key))navigate(key);}} />}
        {plannedPages.includes(page) && <section className="panel">
          <h1>{links.find(([key]) => key === page)?.[1]}</h1><p>Chức năng này chưa được tích hợp.</p>
        </section>}
        {backToOrder && !orderPage && !(role === 'STUDENT' && page === 'week') && <nav className="breadcrumbs" aria-label="Đường dẫn">
          <button className="secondary" onClick={() => navigate('orders', null, true)}>Quay lại chi tiết đăng ký</button>
          <span aria-current="page">{links.find(([key]) => key === page)?.[1]}</span>
        </nav>}
        {role === 'STUDENT' && orderPage && <div>
          <StudentOrdersPage key={user.username + page} active mode={page} selected={context?.key === 'tuition' ? null : selectedOrder} onSelect={setSelectedOrder}
            onNavigate={(key, id) => navigate(key, id, true)} onError={onError} />
        </div>}
        {page === 'courses' && <CoursesPage key={context?.id?.courseId ?? 'catalog'} initialCourse={context?.id?.courseId} openedOrder={context?.key === 'courses' && typeof context.id === 'string' ? context.id : null}
          onInvoice={id => navigate('tuition', id, backToOrder)} onViewPayments={() => navigate('history')} onError={onError} />}
        {page === 'history' && context?.key === 'tuition' && <ActionDialog title="Hóa đơn học phí"
          onClose={() => navigate('history')}>
          <TuitionPage invoiceId={context.id} onInvoice={setInvoiceId} onError={onError} />
        </ActionDialog>}
        {page === 'tuition' && <TuitionPage invoiceId={invoiceId || (context?.key === 'tuition' ? context.id : '')} onInvoice={setInvoiceId} onError={onError} />}
        {page === 'study' && <AcademicsPage key="student" openedClass={context?.key === 'study' ? context.id : null} onRegister={() => navigate('courses')} onError={onError} />}
        {page === 'teach' && <AcademicsPage key="teacher" openedClass={context?.key === 'teach' ? context.id : null} teacher onOpenClass={(id, tab) => go(teacherClassHref(id, tab))} onError={onError} />}
        {page === 'teach-detail' && teacherClassTab === 'results' && <CompletionPage key={'teacher-results-'+teacherClassId} initialClass={teacherClassId} scope="teacher"
          onBackToClass={()=>go(teacherClassHref(teacherClassId))} onError={onError} />}
        {page === 'teach-detail' && teacherClassTab !== 'results' && <TeacherClassPage classId={teacherClassId} activeTab={teacherClassTab} onTabChange={tab => go(teacherClassHref(teacherClassId, tab))}
          onOpenResults={id=>{if(!canLeaveTeacherClass())return;setTeacherClassDirty(false);setError('');go(routeFor('TEACHER','results'),{state:{context:{key:'results',id,returnTo:teacherClassHref(id)}}});}}
          onDirtyChange={setTeacherClassDirty} onBack={() => { setTeacherClassDirty(false); go(routeFor('TEACHER', 'teach')); }} onError={onError} />}
        {page === 'payment' && <CollectionsPage key="collections" onError={onError} />}
        {page === 'online' && <OnlineReconciliationPage onError={onError} />}
        {page === 'invoice-lookup' && <AccountingInvoicesPage key={context?.id ?? "invoice"} initialCode={context?.key === "invoice-lookup" ? context.id : null} onError={onError} />}
        {page === 'profile' && <section className="panel"><h1>Hồ sơ kế toán</h1>
          <dl><dt>Họ và tên</dt><dd>{user.fullName ?? '—'}</dd><dt>Tài khoản</dt><dd>{user.username}</dd></dl>
          <button className="secondary" onClick={() => navigate('password')}>Đổi mật khẩu</button>
        </section>}
        {page === 'admin-catalog' && <ManagementCatalogPage key={context?.id ?? 'catalog'} initialCourse={context?.key === 'admin-catalog' ? context.id : null} onError={onError} />}
        {page === 'coupons' && <CouponsPage onError={onError} />}
        {page === 'revenue' && <React.Suspense fallback={<p role="status">Đang tải báo cáo…</p>}><RevenuePage onError={onError} /></React.Suspense>}
        {page === 'results' && <CompletionPage key={role} initialClass={context?.key === 'results' ? context.id : null} scope={role === 'STUDENT' ? 'student' : role === 'TEACHER' ? 'teacher' : 'training'}
          onBackToClass={context?.returnTo?()=>go(context.returnTo):undefined} onNavigate={(key,id) => navigate(key,id)} onError={onError} />}
        {page === 'placement' && <React.Suspense fallback={<p role="status">Đang tải trang xếp lớp…</p>}>
          <ClassPlacementPage onError={onError} />
        </React.Suspense>}
        {page === 'registrations' && <TrainingRegistrationsPage key={context?.id?.id ?? context?.id?.courseId ?? 'all'} initialCourse={context?.key === 'registrations' ? context.id?.courseId : null}
          student={context?.key === 'registrations' && context.id?.id ? context.id : null}
          onError={onError} />}
        {page === 'requests' && (role === 'ACCOUNTANT'
          ? <AccountantRefundsPage key={user.username} onError={onError} />
          : role === 'STUDENT'
            ? <StudentRequestsWorkspace key={user.username} onError={onError} />
            : <StudentRequestsPage key={role + (context?.id?.id ?? '')}
            scope={role === 'ACCOUNTANT' ? 'accountant' : 'training'} onError={onError}
            student={role === 'ACCOUNTANT' && context?.key === 'requests' ? context.id : null}
            onClearStudent={() => navigate('requests')} />)}
        {page === 'demonstration' && role === 'ADMIN' && <DemonstrationPage />}
        {page === 'accounts' && <AccountsPage key={context?.id ?? 'accounts'} initialId={context?.key === 'accounts' ? context.id : null} onError={onError} />}
        {page === 'password' && role === 'STUDENT' && <section className="panel">
          <StudentProfile user={user} />
          <button className="secondary" onClick={() => navigate('requests')}>Yêu cầu học vụ</button>
        </section>}
        {page === 'password' && <PasswordPage onError={onError} onChanged={() => {
          setUser(null); setInvoiceId('');
          setError('Đã đổi mật khẩu. Vui lòng đăng nhập lại.');
        }} />}
        {page === 'admin' && <AdminPage key="employee" employee onError={onError} />}
        {page === 'create-student' && <AdminPage key="student" onError={onError} />}
        {page === 'mock-sessions' && <MockSessions scope={scopes[role]} onError={onError} />}
        {page === 'exams' && <ExamManagementPage onError={onError} />}
        {page === 'rooms' && <RoomSchedulingPage onError={onError} />}
        {page === 'catalog' && <TrainingPage key={context?.key === 'catalog' ? context.id : 'catalog'} training
          onCompletion={id => navigate('results', id)} initialCourse={context?.key === 'catalog' ? context.id : null} onError={onError} />}
        {user && !role && <p>Tài khoản chưa được cấp vai trò.</p>}
      </main>
    </div>
  </div>;
}


function StudentSchedule({ openedClass, onRegister, onError }) {
  const [mode, setMode] = useState(openedClass ? 'classes' : 'week');
  return <section className="student-schedule">
    <div className="action-row" aria-label="Lịch học và lớp của tôi">
      <button className="secondary" aria-pressed={mode === 'week'} onClick={() => setMode('week')}>Thời khóa biểu</button>
      <button className="secondary" aria-pressed={mode === 'classes'} onClick={() => setMode('classes')}>Lớp của tôi</button>
    </div>
    {mode === 'week' ? <WeekPage scope="student" onError={onError} /> :
      <AcademicsPage onRegister={onRegister} onError={onError} />}
  </section>;
}
