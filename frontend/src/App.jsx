import React, { useCallback, useEffect, useRef, useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import StudentDashboard, { StudentNotifications, StudentProfile } from './pages/StudentDashboard.jsx';
import ActionDialog from './components/ActionDialog.jsx';
import HeaderIdentity from './components/HeaderIdentity.jsx';
import NotificationBell from './components/NotificationBell.jsx';
import GlobalSearch from './components/GlobalSearch.jsx';
import AcademicsPage from './pages/AcademicsPage.jsx';
import AccountsPage from './pages/AccountsPage.jsx';
import AccountingInvoicesPage from './pages/AccountingInvoicesPage.jsx';
import StudentRequestsPage from './pages/StudentRequestsPage.jsx';
import CompletionPage from './pages/CompletionPage.jsx';
import CollectionsPage from './pages/CollectionsPage.jsx';
const RevenuePage = React.lazy(() => import('./pages/RevenuePage.jsx'));
import PasswordRecoveryPage from './pages/PasswordRecoveryPage.jsx';
import CouponsPage from './pages/CouponsPage.jsx';
import PasswordPage from './pages/PasswordPage.jsx';
import AdminPage from './pages/AdminPage.jsx';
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

const menus = {
  STUDENT: ['Học viên', [['overview', 'Tổng quan'], ['orders', 'Khóa học của tôi'], ['courses', 'Đăng ký khóa học'], ['week', 'Lịch học & Lớp của tôi'],
    
    ['history', 'Lịch sử thanh toán'], ['paid', 'Đã thanh toán'],
    ['notifications', 'Thông báo'], ['tuition', 'Học phí'], ['requests', 'Hủy / Bảo lưu'], ['study', 'Lớp của tôi'], ['results', 'Kết quả và chứng chỉ']]],
  TEACHER: ['Giảng viên', [['week', 'Thời khóa biểu'], ['teach', 'Lớp giảng dạy'], ['results', 'Điểm tổng kết']]],
  TRAINING_STAFF: ['Đào tạo', [['my-work', 'Lịch làm việc của tôi'], ['week', 'Lịch giảng dạy'], ['catalog', 'Danh mục đào tạo'], ['rooms', 'Xếp phòng'], ['exams', 'Lịch thi'], ['registrations', 'Đăng ký khóa học'], ['placement', 'Xếp lớp theo ca'], ['requests', 'Duyệt yêu cầu học viên'], ['results', 'Chốt kết quả cuối khóa'], ['create-student', 'Tạo tài khoản học viên']]],
  ACCOUNTANT: ['Kế toán', [['payment', 'Ghi nhận học phí'], ['requests', 'Hoàn tiền yêu cầu hủy'], ['revenue', 'Báo cáo doanh thu và tài chính'], ['invoice-lookup', 'Tra cứu hóa đơn'], ['online', 'Giao dịch và đối soát online'], ['profile', 'Hồ sơ']]],
  ADMIN: ['Quản trị viên', [['accounts', 'Quản lý tài khoản'], ['admin', 'Tạo tài khoản'], ['work', 'Lịch làm việc nhân viên'], ['admin-catalog', 'Tra cứu khóa học và lớp'], ['revenue', 'Báo cáo tài chính'], ['coupons', 'Mã giảm giá']]],
};
const scopes = { STUDENT: 'student', TEACHER: 'teacher', TRAINING_STAFF: 'training' };
const groups = {
  STUDENT: [['', ['overview', 'orders', 'courses', 'week', 'results', 'history']]],
  TRAINING_STAFF: [['Lịch và lớp', ['my-work', 'week', 'catalog', 'rooms', 'exams']], ['Học viên', ['registrations', 'placement', 'requests', 'results', 'create-student']]],
  ACCOUNTANT: [['Thu và hoàn tiền', ['payment', 'requests']], ['Quản lý quỹ và báo cáo', ['revenue']], ['Tra cứu và chứng từ', ['invoice-lookup', 'online']]],
};
const ClassPlacementPage = React.lazy(() => import('./pages/ClassPlacementPage.jsx'));
const routePrefixes = { STUDENT: 'tai-khoan', TEACHER: 'giang-vien', TRAINING_STAFF: 'dao-tao',
  ACCOUNTANT: 'ke-toan', ADMIN: 'quan-tri' };
const studentPaths = { overview: 'tong-quan', orders: 'khoa-hoc', courses: 'dang-ky-khoa-hoc',
  week: 'lich-hoc', study: 'lop-hoc', chat: 'chat', mock: 'thi-thu-offline', practice: 'ket-qua-luyen-tap',
  international: 'bang-diem-quoc-te', rewards: 'doi-qua', results: 'ket-qua-va-chung-chi',
  history: 'lich-su-thanh-toan', paid: 'lich-su-thanh-toan/da-thanh-toan',
  notifications: 'thong-bao', tuition: 'hoc-phi', requests: 'yeu-cau', password: 'doi-mat-khau' };
const studentIcons = { overview: '⌂', orders: '▤', courses: '+', week: '▦', study: '▣', chat: '◌',
  mock: '✎', practice: '✓', international: '◎', results: '◆', rewards: '☆',
  history: '◷', notifications: '♧', tuition: '₫', requests: '↻', password: '⚿' };
const orderPages = ['orders', 'history', 'paid'];
const plannedPages = ['chat', 'mock', 'practice', 'international', 'rewards'];
const slug = (role, key) => role === 'STUDENT' ? studentPaths[key] : key;
const routeFor = (role, key) => '/' + routePrefixes[role] + '/' + slug(role, key);

export default function App() {
  const content = useRef(null);
  const location = useLocation();
  const go = useNavigate();
  const menuButton = useRef(null);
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
  const [loading, setLoading] = useState(true);
  const [loggingOut, setLoggingOut] = useState(false);
  const [invoiceId, setInvoiceId] = useState('');
  const [error, setError] = useState('');
  const [selectedOrder, setSelectedOrder] = useState(null);
  const context = location.state?.context;
  const backToOrder = location.state?.backToOrder;
  const [dark, setDark] = useState(() => localStorage.getItem('ec-theme') === 'dark');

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
    let active = true;
    api.me().then(session => { if (active) setUser(session); })
      .catch(failure => { if (active && failure.status !== 401) onError(failure); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [onError]);

  async function logout() {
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

  const roles = user?.roles.filter(role => menus[role]) ?? [];
  const [, prefix, ...segments] = location.pathname.split('/');
  const role = roles.find(value => routePrefixes[value] === prefix) ?? roles[0];
  const links = role ? [...menus[role][1], ['password', role === 'STUDENT' ? 'Hồ sơ & Đổi mật khẩu' : 'Đổi mật khẩu']] : [];
  const path = segments.filter(Boolean).join('/');
  const currentPath = role === 'STUDENT' && path === 'lich-su-thanh-toan/cho-thanh-toan' ? studentPaths.history : path;
  const page = role && currentPath === 'search' ? 'search' : links.find(([key]) => slug(role, key) === currentPath)?.[0] ?? links[0]?.[0];
  const sections = groups[role] ?? [['Chức năng', links.map(([key]) => key).filter(key => key !== 'password')]];
  const orderPage = orderPages.includes(page);

  function navigate(key, id, keepOrder = false) {
    if (!links.some(([value]) => value === key)) return;
    if (mobileMenu) closeMobileMenu();
    content.current?.scrollTo(0, 0);
    setError('');
    if (key === 'tuition') setInvoiceId(id ?? '');
    if (!keepOrder) setSelectedOrder(null);
    const target = role === 'STUDENT' && key === 'tuition' ? 'history' : role === 'STUDENT' && key === 'study' ? 'week' : key;
    go(routeFor(role, target), { state: { context: id == null ? null : { key, id }, backToOrder: keepOrder } });
  }

  function showSearchResults(query) {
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
      <div className="session">
        {role && <GlobalSearch key={user.username + role} role={role} user={user}
          onNavigate={navigate} onOrder={openSearchOrder} onSearch={showSearchResults} />}
        <button type="button" className="header-theme" onClick={() => setDark(!dark)}
          title={dark ? 'Chế độ sáng' : 'Chế độ tối'} aria-label={dark ? 'Chế độ sáng' : 'Chế độ tối'}>
          <span className="header-action-icon" aria-hidden="true">{dark ? '☀' : '☾'}</span>
          <span className="header-action-label">{dark ? 'Chế độ sáng' : 'Chế độ tối'}</span>
        </button>
        {user && <>
          {role === 'STUDENT' && <NotificationBell key={user.username} onViewAll={() => navigate("notifications")} />}
          <HeaderIdentity key={user.username + role} user={user} label={menus[role]?.[0]} />
          <button type="button" className="header-logout" onClick={logout} disabled={loggingOut}
            title="Đăng xuất" aria-label="Đăng xuất">
            <svg className="header-action-icon" width="18" height="18" viewBox="0 0 24 24"
              fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round"
              strokeLinejoin="round" aria-hidden="true">
              <path d="M10 17l5-5-5-5m5 5H3m12-9h4a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2h-4" />
            </svg>
            <span className="header-action-label">Đăng xuất</span>
          </button>
        </>}
      </div>
    </div></header>
    <div className={user ? (menuOpen ? 'portal' : 'portal sidebar-collapsed') : ''}>
      {user && mobile && mobileMenu && <div className="sidebar-backdrop" aria-hidden="true" onClick={closeMobileMenu} />}
      {user && <aside id="portal-sidebar" className="sidebar" hidden={!menuOpen}>
        {role === 'STUDENT' && <StudentProfile user={user} compact />}
        {roles.length > 1 ? <label>Vai trò<select value={role} onChange={event => {
          const nextRole = event.target.value;
          if (mobileMenu) closeMobileMenu();
          setSelectedOrder(null);
          go(routeFor(nextRole, menus[nextRole][1][0][0]));
          setError('');
        }}>
          {roles.map(value => <option key={value} value={value}>{menus[value][0]}</option>)}
        </select></label> : role !== 'STUDENT' && <strong>{menus[role]?.[0]}</strong>}
        <nav aria-label="Chức năng">{[...sections, ['Tài khoản', role === 'ACCOUNTANT' ? ['profile', 'password'] : ['password']]].map(([heading, keys]) =>
          <div className="nav-group" key={heading}>{heading && <span>{heading}</span>}{keys.map(key =>
            key === 'history' && role === 'STUDENT'
            ? <details className="payment-nav" key={key} open={['history', 'paid'].includes(page)}>
                <summary><span className="student-nav-icon" aria-hidden="true">◷</span>Lịch sử thanh toán</summary>
                {[['history', 'Tất cả giao dịch'], ['paid', 'Đã thanh toán']].map(([sub, label]) =>
                  <button type="button" key={sub} aria-current={page === sub ? 'page' : undefined} onClick={() => navigate(sub)}>{label}</button>)}
              </details>
            : <button key={key} aria-current={page === key ? 'page' : undefined} onClick={() => navigate(key)}>
              {role === 'STUDENT' && <span className="student-nav-icon" aria-hidden="true">{studentIcons[key]}</span>}
              {links.find(([id]) => id === key)?.[1]}
            </button>)}</div>)}</nav>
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
        {page === 'notifications' && <StudentNotifications />}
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
          onInvoice={id => navigate('tuition', id, backToOrder)} onError={onError} />}
        {page === 'history' && context?.key === 'tuition' && <ActionDialog title="Hóa đơn học phí"
          onClose={() => navigate('history')}>
          <TuitionPage invoiceId={context.id} onInvoice={setInvoiceId} onError={onError} />
        </ActionDialog>}
        {page === 'tuition' && <TuitionPage invoiceId={invoiceId || (context?.key === 'tuition' ? context.id : '')} onInvoice={setInvoiceId} onError={onError} />}
        {page === 'study' && <AcademicsPage key="student" openedClass={context?.key === 'study' ? context.id : null} onRegister={() => navigate('courses')} onError={onError} />}
        {page === 'teach' && <AcademicsPage key="teacher" openedClass={context?.key === 'teach' ? context.id : null} teacher onError={onError} />}
        {page === 'payment' && <CollectionsPage key={context?.id?.courseId ?? 'collections'} course={context?.key === 'payment' ? context.id : null} onError={onError} />}
        {page === 'online' && <OnlineReconciliationPage onError={onError} />}
        {page === 'invoice-lookup' && <AccountingInvoicesPage key={context?.id ?? "invoice"} initialCode={context?.key === "invoice-lookup" ? context.id : null} onError={onError} />}
        {page === 'profile' && <section className="panel"><h1>Hồ sơ kế toán</h1>
          <dl><dt>Họ và tên</dt><dd>{user.fullName ?? '—'}</dd><dt>Tài khoản</dt><dd>{user.username}</dd></dl>
          <button className="secondary" onClick={() => navigate('password')}>Đổi mật khẩu</button>
        </section>}
        {page === 'admin-catalog' && <ManagementCatalogPage key={context?.id ?? 'catalog'} initialCourse={context?.key === 'admin-catalog' ? context.id : null} onError={onError} />}
        {page === 'coupons' && <CouponsPage onError={onError} />}
        {page === 'revenue' && <React.Suspense fallback={<p role="status">Đang tải báo cáo…</p>}><RevenuePage onError={onError} /></React.Suspense>}
        {page === 'results' && <CompletionPage key={role} scope={role === 'STUDENT' ? 'student' : role === 'TEACHER' ? 'teacher' : 'training'} onError={onError} />}
        {page === 'placement' && <React.Suspense fallback={<p role="status">Đang tải trang xếp lớp…</p>}>
          <ClassPlacementPage onError={onError} />
        </React.Suspense>}
        {page === 'registrations' && <TrainingRegistrationsPage key={context?.id?.id ?? context?.id?.courseId ?? 'all'} initialCourse={context?.key === 'registrations' ? context.id?.courseId : null}
          student={context?.key === 'registrations' && context.id?.id ? context.id : null}
          onPlacementPage={() => navigate('placement')} onError={onError} />}
        {page === 'requests' && <StudentRequestsPage key={role + (context?.id?.id ?? '')}
          scope={role === 'STUDENT' ? 'student' : role === 'ACCOUNTANT' ? 'accountant' : 'training'} onError={onError}
          student={role === 'ACCOUNTANT' && context?.key === 'requests' ? context.id : null}
          onClearStudent={() => navigate('requests')} />}
        {page === 'accounts' && <AccountsPage key={context?.id ?? 'accounts'} initialId={context?.key === 'accounts' ? context.id : null} onError={onError} />}
        {page === 'password' && role === 'STUDENT' && <section className="panel">
          <StudentProfile user={user} />
          <button className="secondary" onClick={() => navigate('requests')}>Yêu cầu hủy / bảo lưu</button>
        </section>}
        {page === 'password' && <PasswordPage onError={onError} onChanged={() => {
          setUser(null); setInvoiceId('');
          setError('Đã đổi mật khẩu. Vui lòng đăng nhập lại.');
        }} />}
        {page === 'admin' && <AdminPage key="employee" employee onError={onError} />}
        {page === 'create-student' && <AdminPage key="student" onError={onError} />}
        {page === 'exams' && <ExamManagementPage onError={onError} />}
        {page === 'rooms' && <RoomSchedulingPage onError={onError} />}
        {page === 'catalog' && <TrainingPage key={context?.key === 'catalog' ? context.id : 'catalog'} training
          initialCourse={context?.key === 'catalog' ? context.id : null} onError={onError} />}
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
