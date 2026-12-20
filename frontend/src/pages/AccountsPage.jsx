import PhoneField, { validPhone, phoneMessage } from '../components/PhoneField.jsx';
import React, { useEffect, useState } from 'react';
import ActionDialog from '../components/ActionDialog.jsx';
import { api } from '../services/api.js';

const roleNames = { STUDENT: 'Học viên', TEACHER: 'Giảng viên', TRAINING_STAFF: 'Đào tạo', ACCOUNTANT: 'Kế toán', ADMIN: 'Quản trị viên' };
const pageSize = 20;
const normalize = value => String(value ?? '').toLowerCase().normalize('NFD')
  .replace(/\p{Diacritic}/gu, '').replaceAll('đ', 'd');
const rolesOf = account => account.roles?.split(',').filter(Boolean) ?? [];

export default function AccountsPage({ initialId, onError }) {
  const [accounts, setAccounts] = useState([]);
  const [query, setQuery] = useState('');
  const [role, setRole] = useState('all');
  const [page, setPage] = useState(1);
  const [selected, setSelected] = useState(null);
  const [busy, setBusy] = useState(true);
  const [loadFailed, setLoadFailed] = useState(false);
  const [saved, setSaved] = useState(false);
  const [formError, setFormError] = useState('');

  useEffect(() => {
    let active = true;
    api.accounts().then(items => {
      if (active) {
        setAccounts(items);
        if (initialId) setSelected(items.find(item => item.id === initialId) ?? null);
      }
    }).catch(error => {
      if (active) {
        setLoadFailed(true);
        onError(error);
      }
    }).finally(() => {
      if (active) setBusy(false);
    });
    return () => { active = false; };
  }, [initialId, onError]);

  const roleGroups = Object.entries(roleNames);
  if (accounts.some(account => !rolesOf(account).length)) roleGroups.push(['unassigned', 'Chưa cấp vai trò']);
  const keyword = normalize(query.trim());
  const filtered = accounts.filter(item => {
    const roles = rolesOf(item);
    const matchesRole = role === 'all' || (role === 'unassigned' ? !roles.length : roles.includes(role));
    return matchesRole && normalize([item.username, item.fullName, item.phone, item.email].join(' ')).includes(keyword);
  });
  const totalPages = Math.max(1, Math.ceil(filtered.length / pageSize));
  const currentPage = Math.min(page, totalPages);
  const visible = filtered.slice((currentPage - 1) * pageSize, currentPage * pageSize);

  async function refresh() {
    setBusy(true);
    onError(null);
    try {
      setAccounts(await api.accounts());
      setLoadFailed(false);
      setSelected(null);
      setFormError('');
    } catch (error) {
      setLoadFailed(true);
      onError(error);
    } finally {
      setBusy(false);
    }
  }

  function edit(item) {
    setSelected({ ...item });
    setSaved(false);
    setFormError('');
    onError(null);
  }

  async function save(event) {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    const roles = data.getAll('roles');
    onError(null);
    setSaved(false);
    setFormError('');
    if (!roles.length) {
      setFormError('Chọn ít nhất một vai trò cho tài khoản.');
      return;
    }
    const phone = data.get('phone').trim();
    if (!validPhone(phone)) { setFormError(phoneMessage); return; }
    const fullName = data.get('fullName').trim();
    if (!fullName) {
      setFormError('Nhập họ và tên.');
      return;
    }
    setBusy(true);
    try {
      await api.updateAccount(selected.id, {
        fullName, username: data.get('username').trim(), phone, email: data.get('email'),
        identityNumber: data.get('identityNumber'), status: data.get('status'),
        roles, version: selected.version,
      });
      setSelected(null);
      setSaved(true);
      const items = await api.accounts().catch(error => {
        setLoadFailed(true);
        onError(error);
        return null;
      });
      if (!items) return;
      setAccounts(items);
      setLoadFailed(false);
    } catch (error) {
      if (error.status === 409) {
        setFormError(error.message === 'Duplicate data or invalid reference'
          ? 'Tên đăng nhập hoặc thông tin hồ sơ bị trùng. Số điện thoại và email có thể dùng chung.'
          : error.message);
      } else {
        onError(error);
      }
    } finally {
      setBusy(false);
    }
  }

  return <section className="panel">
    <h1>Quản lý tài khoản</h1>
    {selected && <ActionDialog title={'Sửa tài khoản ' + selected.username} busy={busy} onClose={() => setSelected(null)}>
<form key={selected.id + '-' + selected.version} className="detail-section" onSubmit={save}>
      {formError && <p className="notice" role="alert">{formError}</p>}
      <fieldset disabled={busy}>
        <div className="fields">
          <label>Tên đăng nhập<input name="username" required maxLength={100} defaultValue={selected.username}
            autoComplete="off" autoCapitalize="none" spellCheck={false} /></label>
          <label>Họ và tên<input name="fullName" required maxLength={150} defaultValue={selected.fullName} /></label>
          <label>Số điện thoại<PhoneField name="phone" defaultValue={selected.phone ?? ''} autoComplete="tel" /></label>
          <label>Email liên hệ (có thể dùng chung)<input name="email" type="email" maxLength={254} defaultValue={selected.email ?? ''} /></label>
          <label>CCCD<input name="identityNumber" maxLength={20} defaultValue={selected.identityNumber ?? ''} /></label>
          <label>Trạng thái tài khoản<select name="status" defaultValue={selected.status}>
            <option value="ACTIVE">Đang hoạt động</option><option value="LOCKED">Đã khóa</option>
          </select></label>
        </div>
        <fieldset><legend>Vai trò tài khoản</legend>
          <div className="action-row">
            {Object.entries(roleNames).filter(([id]) => id === 'STUDENT' ? selected.student : selected.employee)
              .map(([id, name]) => <label className="check" key={id}>
                <input name="roles" type="checkbox" value={id} defaultChecked={rolesOf(selected).includes(id)} />{name}
              </label>)}
          </div>
        </fieldset>
        <div className="action-row">
          <button>Lưu tài khoản</button>
          <button type="button" className="outline" onClick={() => setSelected(null)}>Đóng chỉnh sửa</button>
        </div>
      </fieldset>
    </form>
    </ActionDialog>}
    {saved && <p role="status">Đã lưu tài khoản. Các phiên đăng nhập cũ đã hết hiệu lực.</p>}
    <div className="action-row filter-chips" role="group" aria-label="Loại tài khoản">
      {[['all', 'Tất cả'], ...roleGroups].map(([id, name]) =>
        <button key={id} className="secondary" aria-pressed={role === id}
          onClick={() => { setRole(id); setPage(1); }}>{name}</button>)}
    </div>
    <div className="fields">
      <label>Tìm tài khoản<input type="search" placeholder="Tên, số điện thoại, email hoặc tài khoản"
        value={query} onChange={event => { setQuery(event.target.value); setPage(1); }} /></label>
    </div>
    <div className="results-bar detail-section">
      <span role="status">{busy ? 'Đang xử lý…' : loadFailed ? 'Chưa tải được danh sách.' : filtered.length + ' tài khoản'}</span>
      <button className="outline" onClick={refresh} disabled={busy}>Tải lại danh sách</button>
    </div>
    {visible.length > 0 && <div className="table-scroll">
      <table className="orders-table" aria-label="Danh sách tài khoản">
        <thead><tr>
          <th scope="col">Tài khoản</th><th scope="col">Họ và tên</th><th scope="col">Số điện thoại</th>
          <th scope="col">Vai trò</th><th scope="col">Trạng thái</th><th scope="col">Sai mật khẩu</th><th scope="col">Thao tác</th>
        </tr></thead>
        <tbody>{visible.map(item => <React.Fragment key={item.id}><tr>
          <td><code>{item.username}</code></td><td>{item.fullName}</td><td>{item.phone || '—'}</td>
          <td>{rolesOf(item).map(id => roleNames[id] ?? id).join(', ') || 'Chưa cấp vai trò'}</td>
          <td>{item.status === 'ACTIVE' ? 'Đang hoạt động' : 'Đã khóa'}
            {item.lockReason && <small>{item.lockReason === 'FAILED_ATTEMPTS' ? 'Do nhập sai mật khẩu' : 'Do quản trị viên'}</small>}
          </td>
          <td>{item.failedLoginCount ?? 0}/5</td>
          <td><button className="outline" disabled={busy} aria-label={'Sửa tài khoản ' + item.username}
            onClick={() => edit(item)}>Sửa</button></td>
        </tr></React.Fragment>)}</tbody>
      </table>
    </div>}
    {!busy && !loadFailed && !visible.length && <p>Không tìm thấy tài khoản phù hợp.</p>}
    {totalPages > 1 && <div className="action-row pager" aria-label="Phân trang tài khoản">
      <button className="secondary" disabled={currentPage <= 1} onClick={() => setPage(currentPage - 1)}>Trang trước</button>
      <span>Trang {currentPage} / {totalPages}</span>
      <button className="secondary" disabled={currentPage >= totalPages} onClick={() => setPage(currentPage + 1)}>Trang sau</button>
    </div>}
  </section>;
}
