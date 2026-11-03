import { useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api';
import { Badge, Empty, Pagination, Spinner, useFetch } from '../components/ui';
import { ORDER_STATUS, PAYMENT_STATUS, PAY_METHOD, dateTime, money } from '../utils';

export default function Orders() {
  const [status, setStatus] = useState('');
  const [page, setPage] = useState(0);
  const { data, loading } = useFetch(() => api.get('/api/orders', { status, page, size: 10 }), [status, page]);
  return (
    <>
      <h1>Đơn hàng của tôi</h1>
      <div className="tabs">
        <button className={!status ? 'on' : ''} onClick={() => { setStatus(''); setPage(0); }}>Tất cả</button>
        {Object.entries(ORDER_STATUS).map(([k, v]) => (
          <button key={k} className={status === k ? 'on' : ''} onClick={() => { setStatus(k); setPage(0); }}>{v.label}</button>
        ))}
      </div>
      {loading ? <Spinner /> : data.content.length === 0 ? <Empty>Không có đơn hàng nào.</Empty> : (
        <div className="card nopad">
          {data.content.map((o) => (
            <Link to={'/orders/' + o.id} className="orow" key={o.id}>
              <div><b>{o.orderCode}</b><div className="muted small">{dateTime(o.createdAt)} · {PAY_METHOD[o.paymentMethod]?.split(' (')[0]}</div></div>
              <div className="badges"><Badge map={ORDER_STATUS} value={o.status} /><Badge map={PAYMENT_STATUS} value={o.paymentStatus} /></div>
              <b>{money(o.totalAmount)}</b>
            </Link>
          ))}
        </div>
      )}
      <Pagination page={page} totalPages={data?.totalPages} onChange={setPage} />
    </>
  );
}
