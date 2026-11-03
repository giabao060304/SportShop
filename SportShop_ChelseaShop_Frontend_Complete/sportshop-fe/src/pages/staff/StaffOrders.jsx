import { useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { api } from '../../api';
import { Badge, Empty, Pagination, Spinner, useFetch } from '../../components/ui';
import { ORDER_STATUS, PAYMENT_STATUS, PAY_METHOD, dateTime, money } from '../../utils';

export default function StaffOrders() {
  const [sp, setSp] = useSearchParams();
  const status = sp.get('status') || '';
  const [page, setPage] = useState(0);
  const { data, loading } = useFetch(() => api.get('/api/staff/orders', { status, page, size: 10 }), [status, page]);
  return (
    <>
      <h1>Đơn hàng</h1>
      <div className="tabs">
        <button className={!status ? 'on' : ''} onClick={() => { setSp({}); setPage(0); }}>Tất cả</button>
        {Object.entries(ORDER_STATUS).map(([k, v]) => (
          <button key={k} className={status === k ? 'on' : ''} onClick={() => { setSp({ status: k }); setPage(0); }}>{v.label}</button>
        ))}
      </div>
      {loading ? <Spinner /> : data.content.length === 0 ? <Empty>Không có đơn hàng.</Empty> : (
        <table className="table">
          <thead><tr><th>Mã đơn</th><th>Khách</th><th>Thời gian</th><th>Thanh toán</th><th>Trạng thái</th><th className="r">Tổng</th></tr></thead>
          <tbody>{data.content.map((o) => (
            <tr key={o.id}>
              <td><Link to={'/staff/orders/' + o.id}><b>{o.orderCode}</b></Link></td>
              <td>{o.receiverName}<div className="muted small">{o.receiverPhone}</div></td>
              <td>{dateTime(o.createdAt)}</td>
              <td>{PAY_METHOD[o.paymentMethod]?.split(' (')[0]} <Badge map={PAYMENT_STATUS} value={o.paymentStatus} /></td>
              <td><Badge map={ORDER_STATUS} value={o.status} /></td>
              <td className="r"><b>{money(o.totalAmount)}</b></td>
            </tr>
          ))}</tbody>
        </table>
      )}
      <Pagination page={page} totalPages={data?.totalPages} onChange={setPage} />
    </>
  );
}
