import { useState } from 'react';
import { api } from '../../api';
import { Empty, Field, Modal, Pagination, Spinner, useFetch } from '../../components/ui';
import { useToast } from '../../state';
import { dateTime, money } from '../../utils';

const BLANK = {
  code: '', discountType: 'PERCENT', discountValue: '', maxDiscount: '', minOrderAmount: 0,
  usageLimit: '', perUserLimit: 1, startDate: '', endDate: '', active: true,
};
const toLocal = (s) => (s ? s.slice(0, 16) : '');
const withSec = (s) => (s && s.length === 16 ? s + ':00' : s);

export default function AdminCoupons() {
  const toast = useToast();
  const [page, setPage] = useState(0);
  const { data, loading, reload } = useFetch(() => api.get('/api/admin/coupons', { page, size: 10 }), [page]);
  const [edit, setEdit] = useState(null);

  const toggle = async (c) => {
    try { await api.put(`/api/admin/coupons/${c.id}/active`, { active: !c.active }); reload(); } catch (e) { toast.err(e); }
  };

  return (
    <>
      <div className="between"><h1>Mã giảm giá</h1><button className="btn" onClick={() => setEdit(BLANK)}>+ Tạo mã</button></div>
      {loading ? <Spinner /> : data.content.length === 0 ? <Empty>Chưa có mã giảm giá.</Empty> : (
        <table className="table">
          <thead><tr><th>Mã</th><th>Giảm</th><th className="r">Đơn tối thiểu</th><th>Đã dùng</th><th>Hiệu lực</th><th>Bật</th><th /></tr></thead>
          <tbody>{data.content.map((c) => (
            <tr key={c.id}>
              <td><b>{c.code}</b></td>
              <td>{c.discountType === 'PERCENT' ? c.discountValue + '%' : money(c.discountValue)}{c.maxDiscount != null && c.discountType === 'PERCENT' && <div className="muted small">tối đa {money(c.maxDiscount)}</div>}</td>
              <td className="r">{money(c.minOrderAmount)}</td>
              <td>{c.usedCount}{c.usageLimit ? ' / ' + c.usageLimit : ''}<div className="muted small">{c.perUserLimit}/khách</div></td>
              <td className="small">{dateTime(c.startDate)}<br />→ {dateTime(c.endDate)}</td>
              <td><label className="switch"><input type="checkbox" checked={c.active} onChange={() => toggle(c)} /><i /></label></td>
              <td><button className="link" onClick={() => setEdit({ ...c, maxDiscount: c.maxDiscount ?? '', usageLimit: c.usageLimit ?? '', startDate: toLocal(c.startDate), endDate: toLocal(c.endDate) })}>Sửa</button></td>
            </tr>
          ))}</tbody>
        </table>
      )}
      <Pagination page={page} totalPages={data?.totalPages} onChange={setPage} />
      {edit && <CouponForm item={edit} onClose={() => setEdit(null)} onSaved={() => { setEdit(null); reload(); }} />}
    </>
  );
}

function CouponForm({ item, onClose, onSaved }) {
  const toast = useToast();
  const [f, setF] = useState(item);
  const [errs, setErrs] = useState({});
  const set = (k) => (e) => setF({ ...f, [k]: e.target.type === 'checkbox' ? e.target.checked : e.target.value });
  const submit = async (e) => {
    e.preventDefault(); setErrs({});
    const body = {
      code: f.code, discountType: f.discountType, discountValue: Number(f.discountValue),
      maxDiscount: f.maxDiscount === '' ? null : Number(f.maxDiscount),
      minOrderAmount: Number(f.minOrderAmount || 0),
      usageLimit: f.usageLimit === '' ? null : Number(f.usageLimit),
      perUserLimit: Number(f.perUserLimit || 1),
      startDate: withSec(f.startDate), endDate: withSec(f.endDate), active: f.active,
    };
    try {
      f.id ? await api.put('/api/admin/coupons/' + f.id, body) : await api.post('/api/admin/coupons', body);
      toast.ok('Đã lưu mã giảm giá'); onSaved();
    } catch (er) { setErrs(er.errors || {}); toast.err(er); }
  };
  return (
    <Modal title={f.id ? 'Sửa mã giảm giá' : 'Tạo mã giảm giá'} onClose={onClose} wide>
      <form className="form" onSubmit={submit}>
        <div className="three">
          <Field label="Mã" error={errs.code}><input value={f.code} onChange={set('code')} required /></Field>
          <Field label="Loại giảm">
            <select value={f.discountType} onChange={set('discountType')}><option value="PERCENT">Phần trăm (%)</option><option value="FIXED">Số tiền cố định</option></select>
          </Field>
          <Field label={f.discountType === 'PERCENT' ? 'Giá trị (%)' : 'Giá trị (₫)'} error={errs.discountValue}><input type="number" min="0" value={f.discountValue} onChange={set('discountValue')} required /></Field>
        </div>
        <div className="three">
          <Field label="Giảm tối đa (₫)" error={errs.maxDiscount}><input type="number" min="0" value={f.maxDiscount} onChange={set('maxDiscount')} /></Field>
          <Field label="Đơn tối thiểu (₫)" error={errs.minOrderAmount}><input type="number" min="0" value={f.minOrderAmount} onChange={set('minOrderAmount')} /></Field>
          <Field label="Tổng lượt dùng" hint="Trống = không giới hạn" error={errs.usageLimit}><input type="number" min="1" value={f.usageLimit} onChange={set('usageLimit')} /></Field>
        </div>
        <div className="three">
          <Field label="Lượt / khách" error={errs.perUserLimit}><input type="number" min="1" value={f.perUserLimit} onChange={set('perUserLimit')} required /></Field>
          <Field label="Bắt đầu" error={errs.startDate}><input type="datetime-local" value={f.startDate} onChange={set('startDate')} required /></Field>
          <Field label="Kết thúc" error={errs.endDate}><input type="datetime-local" value={f.endDate} onChange={set('endDate')} required /></Field>
        </div>
        <label className="check"><input type="checkbox" checked={f.active} onChange={set('active')} /> Đang hoạt động</label>
        <button className="btn">Lưu</button>
      </form>
    </Modal>
  );
}
