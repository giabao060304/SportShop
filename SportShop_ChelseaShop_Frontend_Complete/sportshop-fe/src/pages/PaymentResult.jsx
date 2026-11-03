import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { api } from '../api';
import { Spinner } from '../components/ui';
import { useCart } from '../state';

/** VNPay chuyển trình duyệt về đây (cấu hình app.vnpay.return-url). Trang gửi nguyên các tham số cho backend xác thực. */
export default function PaymentResult() {
  const [sp] = useSearchParams();
  const [res, setRes] = useState(null);
  const [err, setErr] = useState(null);
  const { refresh } = useCart();

  useEffect(() => {
    const params = Object.fromEntries(sp.entries());
    api.get('/api/payments/vnpay-return', params).then((r) => { setRes(r); refresh(); }).catch(setErr);
    // eslint-disable-next-line
  }, []);

  if (!res && !err) return <Spinner />;
  const ok = res?.success;
  return (
    <div className="resultbox">
      <div className={'bigicon ' + (ok ? 'ok' : 'bad')}>{ok ? '✓' : '!'}</div>
      <h1>{ok ? 'Thanh toán thành công' : 'Thanh toán chưa hoàn tất'}</h1>
      <p>{err ? err.message : res.message}</p>
      <div className="row center">
        {res?.orderId && <Link className="btn" to={'/orders/' + res.orderId}>Xem đơn hàng</Link>}
        <Link className="btn ghost" to="/products">Tiếp tục mua sắm</Link>
      </div>
    </div>
  );
}
