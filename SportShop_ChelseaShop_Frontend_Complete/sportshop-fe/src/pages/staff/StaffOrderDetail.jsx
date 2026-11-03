import { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { api } from '../../api';
import { Badge, Empty, Spinner, useFetch } from '../../components/ui';
import { useAuth, useToast } from '../../state';
import { NEXT_STATUS, ORDER_STATUS, PAYMENT_STATUS, PAY_METHOD, dateTime, money } from '../../utils';

const HINT = {
  CANCELLED: 'Hủy đơn: hoàn lại tồn kho và mã giảm giá.',
  DELIVERY_FAILED: 'Giao thất bại: hàng quay về kho, cộng lại tồn kho.',
  COMPLETED: 'Khách đã nhận hàng. Đơn COD sẽ được ghi nhận đã thu tiền → tính doanh thu.',
};

export default function StaffOrderDetail() {
  const { id } = useParams();
  const toast = useToast();
  const { isAdmin } = useAuth();
  const { data: o, loading, error, reload } = useFetch(() => api.get('/api/staff/orders/' + id), [id]);
  const [note, setNote] = useState('');
  const [busy, setBusy] = useState(false);

  if (loading) return <Spinner />;
  if (error) return <Empty>{error.message}</Empty>;

  const change = async (status) => {
    if (!window.confirm(`Chuyển đơn sang “${ORDER_STATUS[status].label}”?`)) return;
    setBusy(true);
    try { await api.put(`/api/staff/orders/${o.id}/status`, { status, note: note || null }); toast.ok('Đã cập nhật trạng thái'); setNote(''); reload(); }
    catch (e) { toast.err(e); } finally { setBusy(false); }
  };
  const refund = async () => {
    if (!window.confirm('Xác nhận đã hoàn tiền cho khách?')) return;
    try { await api.put(`/api/staff/orders/${o.id}/refunded`); toast.ok('Đã đánh dấu hoàn tiền'); reload(); } catch (e) { toast.err(e); }
  };

  const next = NEXT_STATUS[o.status] || [];
  const canRefund = o.paymentStatus === 'PAID' && ['CANCELLED', 'RETURNED', 'DELIVERY_FAILED'].includes(o.status);

  return (
    <>
      <div className="crumbs"><Link to="/staff/orders">← Danh sách đơn</Link></div>
      <div className="between"><h1>Đơn {o.orderCode}</h1>
        <div className="badges"><Badge map={ORDER_STATUS} value={o.status} /><Badge map={PAYMENT_STATUS} value={o.paymentStatus} /></div></div>
      <p className="muted">Tạo lúc {dateTime(o.createdAt)} · {PAY_METHOD[o.paymentMethod]}</p>

      <div className="cartgrid">
        <div className="card nopad">
          <table className="table"><thead><tr><th>Sản phẩm</th><th>Size/Màu</th><th className="r">Đơn giá</th><th className="r">SL</th><th className="r">Thành tiền</th></tr></thead>
            <tbody>{o.items.map((i) => (
              <tr key={i.id}>
                <td>{i.productName}
                  {i.printingType === 'PLAYER' && <div className="muted small">In áo: {i.printName} · Số {i.printNumber}</div>}
                  {i.printingType === 'CUSTOM' && <div className="muted small">Yêu cầu in: {i.printDescription}</div>}
                </td>
                <td>{i.size} / {i.color}</td><td className="r">{money(i.unitPrice)}</td><td className="r">{i.quantity}</td><td className="r">{money(i.lineTotal)}</td>
              </tr>
            ))}</tbody></table>
        </div>
        <aside className="card sum">
          <h3>Người nhận</h3>
          <b>{o.receiverName}</b> · {o.receiverPhone}
          <p className="muted">{o.shippingAddress}</p>
          {o.note && <p className="small">Ghi chú: {o.note}</p>}
          <hr />
          <div className="between"><span>Tạm tính</span><span>{money(o.subtotal)}</span></div>
          {Number(o.discountAmount) > 0 && <div className="between"><span>Giảm giá</span><span>−{money(o.discountAmount)}</span></div>}
          <div className="between"><span>Vận chuyển</span><span>{money(o.shippingFee)}</span></div>
          <div className="between total"><span>Tổng</span><b>{money(o.totalAmount)}</b></div>
        </aside>
      </div>

      <div className="card">
        <h3>Xử lý đơn hàng</h3>
        {next.length === 0 ? <p className="muted">Đơn ở trạng thái cuối, không thể đổi tiếp.</p> : (
          <>
            <input value={note} onChange={(e) => setNote(e.target.value)} placeholder="Ghi chú (không bắt buộc, tối đa 255 ký tự)" maxLength={255} />
            <div className="row wrap">
              {next.map((s) => (
                <button key={s} disabled={busy} className={'btn' + (['CANCELLED', 'DELIVERY_FAILED'].includes(s) ? ' danger' : '')} onClick={() => change(s)}>
                  → {ORDER_STATUS[s].label}
                </button>
              ))}
            </div>
            <ul className="muted small">{next.filter((s) => HINT[s]).map((s) => <li key={s}>{ORDER_STATUS[s].label}: {HINT[s]}</li>)}</ul>
          </>
        )}
        {canRefund && (isAdmin
          ? <div className="notice"><span>Đơn đã thanh toán nhưng không thành công — cần hoàn tiền.</span><button className="btn sm" onClick={refund}>Đánh dấu đã hoàn tiền</button></div>
          : <div className="notice">Đơn cần hoàn tiền — chỉ quản trị viên được xác nhận hoàn tiền.</div>)}
      </div>
    </>
  );
}
