import { useState } from 'react';
import { api } from '../api';
import AddressForm, { addrLine } from '../components/AddressForm';
import { Field, Modal, Spinner, useFetch } from '../components/ui';
import { useAuth, useToast } from '../state';

export default function Profile() {
  return (
    <>
      <h1>Tài khoản của tôi</h1>
      <div className="two top">
        <InfoCard />
        <PasswordCard />
      </div>
      <AddressCard />
    </>
  );
}

function InfoCard() {
  const { user, setUser } = useAuth();
  const toast = useToast();
  const [f, setF] = useState({ fullName: user.fullName, phone: user.phone || '' });
  const [errs, setErrs] = useState({});
  const submit = async (e) => {
    e.preventDefault(); setErrs({});
    try { setUser(await api.put('/api/users/me', { fullName: f.fullName, phone: f.phone || null })); toast.ok('Đã cập nhật thông tin'); }
    catch (er) { setErrs(er.errors || {}); toast.err(er); }
  };
  return (
    <form className="card form" onSubmit={submit}>
      <h3>Thông tin cá nhân</h3>
      <Field label="Email"><input value={user.email} disabled /></Field>
      <Field label="Họ tên" error={errs.fullName}><input value={f.fullName} onChange={(e) => setF({ ...f, fullName: e.target.value })} required /></Field>
      <Field label="Số điện thoại" error={errs.phone}><input value={f.phone} onChange={(e) => setF({ ...f, phone: e.target.value })} /></Field>
      <button className="btn">Lưu thay đổi</button>
    </form>
  );
}

function PasswordCard() {
  const toast = useToast();
  const [f, setF] = useState({ oldPassword: '', newPassword: '' });
  const [errs, setErrs] = useState({});
  const submit = async (e) => {
    e.preventDefault(); setErrs({});
    try { await api.put('/api/users/me/password', f); toast.ok('Đã đổi mật khẩu'); setF({ oldPassword: '', newPassword: '' }); }
    catch (er) { setErrs(er.errors || {}); toast.err(er); }
  };
  return (
    <form className="card form" onSubmit={submit}>
      <h3>Đổi mật khẩu</h3>
      <Field label="Mật khẩu hiện tại" error={errs.oldPassword}><input type="password" value={f.oldPassword} onChange={(e) => setF({ ...f, oldPassword: e.target.value })} required /></Field>
      <Field label="Mật khẩu mới (8–72 ký tự)" error={errs.newPassword}><input type="password" value={f.newPassword} onChange={(e) => setF({ ...f, newPassword: e.target.value })} required /></Field>
      <button className="btn">Đổi mật khẩu</button>
    </form>
  );
}

function AddressCard() {
  const toast = useToast();
  const { data, loading, reload } = useFetch(() => api.get('/api/users/me/addresses'), []);
  const [edit, setEdit] = useState(null); // null | {} (new) | address

  const act = async (fn, msg) => { try { await fn(); toast.ok(msg); reload(); } catch (e) { toast.err(e); } };

  return (
    <div className="card">
      <div className="between"><h3>Sổ địa chỉ</h3><button className="btn sm" onClick={() => setEdit({})}>+ Thêm địa chỉ</button></div>
      {loading ? <Spinner /> : data.length === 0 ? <p className="muted">Chưa có địa chỉ nào.</p> : data.map((a) => (
        <div className="addr" key={a.id}>
          <div><b>{a.receiverName}</b> · {a.phone} {a.defaultAddress && <em className="tag">Mặc định</em>}
            <div className="muted">{addrLine(a)}</div></div>
          <div className="row">
            {!a.defaultAddress && <button className="link" onClick={() => act(() => api.put(`/api/users/me/addresses/${a.id}/default`), 'Đã đặt mặc định')}>Đặt mặc định</button>}
            <button className="link" onClick={() => setEdit(a)}>Sửa</button>
            <button className="link danger" onClick={() => window.confirm('Xóa địa chỉ này?') && act(() => api.del('/api/users/me/addresses/' + a.id), 'Đã xóa')}>Xóa</button>
          </div>
        </div>
      ))}
      {edit && (
        <Modal title={edit.id ? 'Sửa địa chỉ' : 'Thêm địa chỉ'} onClose={() => setEdit(null)}>
          <AddressForm initial={edit.id ? edit : null} onCancel={() => setEdit(null)} onSaved={() => { setEdit(null); reload(); }} />
        </Modal>
      )}
    </div>
  );
}
