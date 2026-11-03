import { useState } from 'react';
import { api } from '../api';
import { Field } from './ui';
import { useToast } from '../state';

const EMPTY = { receiverName: '', phone: '', province: '', district: '', ward: '', street: '', defaultAddress: false };

export default function AddressForm({ initial, onSaved, onCancel }) {
  const [f, setF] = useState({ ...EMPTY, ...(initial || {}) });
  const [errs, setErrs] = useState({});
  const [busy, setBusy] = useState(false);
  const toast = useToast();
  const set = (k) => (e) => setF((x) => ({ ...x, [k]: e.target.type === 'checkbox' ? e.target.checked : e.target.value }));

  const submit = async (e) => {
    e.preventDefault();
    setBusy(true); setErrs({});
    try {
      const body = { ...f };
      delete body.id;
      const res = initial?.id
        ? await api.put('/api/users/me/addresses/' + initial.id, body)
        : await api.post('/api/users/me/addresses', body);
      toast.ok('Đã lưu địa chỉ');
      onSaved(res);
    } catch (e2) { setErrs(e2.errors || {}); toast.err(e2); } finally { setBusy(false); }
  };

  return (
    <form onSubmit={submit} className="form">
      <div className="two">
        <Field label="Người nhận" error={errs.receiverName}><input value={f.receiverName} onChange={set('receiverName')} required /></Field>
        <Field label="Số điện thoại" error={errs.phone}><input value={f.phone} onChange={set('phone')} placeholder="0901234567" required /></Field>
      </div>
      <div className="two">
        <Field label="Tỉnh / Thành phố" error={errs.province}><input value={f.province} onChange={set('province')} required /></Field>
        <Field label="Quận / Huyện" error={errs.district}><input value={f.district} onChange={set('district')} required /></Field>
      </div>
      <div className="two">
        <Field label="Phường / Xã" error={errs.ward}><input value={f.ward} onChange={set('ward')} required /></Field>
        <Field label="Địa chỉ cụ thể" error={errs.street}><input value={f.street} onChange={set('street')} placeholder="Số nhà, tên đường" required /></Field>
      </div>
      <label className="check"><input type="checkbox" checked={f.defaultAddress} onChange={set('defaultAddress')} /> Đặt làm địa chỉ mặc định</label>
      <div className="row">
        <button className="btn" disabled={busy}>Lưu địa chỉ</button>
        {onCancel && <button type="button" className="btn ghost" onClick={onCancel}>Hủy</button>}
      </div>
    </form>
  );
}

export const addrLine = (a) => [a.street, a.ward, a.district, a.province].filter(Boolean).join(', ');
