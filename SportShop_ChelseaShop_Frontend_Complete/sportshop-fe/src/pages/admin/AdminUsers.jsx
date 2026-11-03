import { useState } from 'react';
import { api } from '../../api';
import { Empty, Pagination, Spinner, useFetch } from '../../components/ui';
import { useAuth, useToast } from '../../state';

const ROLES = { CUSTOMER: 'Khách hàng', STAFF: 'Nhân viên', ADMIN: 'Quản trị' };

export default function AdminUsers() {
  const toast = useToast();
  const { user: me } = useAuth();
  const [kw, setKw] = useState('');
  const [q, setQ] = useState('');
  const [page, setPage] = useState(0);
  const { data, loading, reload } = useFetch(() => api.get('/api/admin/users', { keyword: q, page, size: 10 }), [q, page]);

  const act = async (fn, msg) => { try { await fn(); toast.ok(msg); reload(); } catch (e) { toast.err(e); } };

  return (
    <>
      <h1>Người dùng</h1>
      <form className="toolbar" onSubmit={(e) => { e.preventDefault(); setQ(kw); setPage(0); }}>
        <input placeholder="Tìm theo tên / email…" value={kw} onChange={(e) => setKw(e.target.value)} />
        <button className="btn">Tìm</button>
      </form>
      {loading ? <Spinner /> : data.content.length === 0 ? <Empty>Không có người dùng.</Empty> : (
        <table className="table">
          <thead><tr><th>Họ tên</th><th>Email</th><th>SĐT</th><th>Vai trò</th><th>Hoạt động</th></tr></thead>
          <tbody>{data.content.map((u) => (
            <tr key={u.id}>
              <td><b>{u.fullName}</b></td><td>{u.email}</td><td>{u.phone || '—'}</td>
              <td>
                <select value={u.role} disabled={u.id === me.id}
                  onChange={(e) => act(() => api.put(`/api/admin/users/${u.id}/role`, { role: e.target.value }), 'Đã đổi vai trò')}>
                  {Object.entries(ROLES).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
                </select>
              </td>
              <td><label className="switch"><input type="checkbox" checked={u.enabled} disabled={u.id === me.id}
                onChange={() => act(() => api.put(`/api/admin/users/${u.id}/status`, { enabled: !u.enabled }), u.enabled ? 'Đã khóa tài khoản' : 'Đã mở khóa')} /><i /></label></td>
            </tr>
          ))}</tbody>
        </table>
      )}
      <Pagination page={page} totalPages={data?.totalPages} onChange={setPage} />
    </>
  );
}
