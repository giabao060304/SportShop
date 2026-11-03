import { Link } from 'react-router-dom';
import { api } from '../../api';
import { Badge, Spinner, useFetch } from '../../components/ui';
import { ORDER_STATUS } from '../../utils';

export default function StaffHome() {
  const st = useFetch(() => api.get('/api/admin/reports/order-status'), []);
  const low = useFetch(() => api.get('/api/staff/inventory/low-stock', { threshold: 5, limit: 8 }), []);
  const ret = useFetch(() => api.get('/api/staff/return-requests', { status: 'PENDING', size: 1 }).catch(() => null), []);

  return (
    <>
      <h1>Tổng quan</h1>
      <div className="stats">
        {st.loading ? <Spinner /> : (st.data || []).map((s) => (
          <Link key={s.status} to={'/staff/orders?status=' + s.status} className="stat">
            <Badge map={ORDER_STATUS} value={s.status} /><b>{s.total}</b><small>đơn</small>
          </Link>
        ))}
        {ret.data && (
          <Link to="/staff/returns" className="stat"><span className="badge amber">Trả hàng chờ duyệt</span><b>{ret.data.totalElements}</b><small>yêu cầu</small></Link>
        )}
      </div>

      <div className="card">
        <div className="between"><h3>Sắp hết hàng</h3><Link to="/staff/inventory">Quản lý kho →</Link></div>
        {low.loading ? <Spinner /> : !low.data?.length ? <p className="muted">Không có sản phẩm nào sắp hết.</p> : (
          <table className="table"><thead><tr><th>SKU</th><th>Sản phẩm</th><th>Size / Màu</th><th className="r">Tồn</th></tr></thead>
            <tbody>{low.data.map((i) => (
              <tr key={i.variantId}><td>{i.sku}</td><td>{i.productName}</td><td>{i.size} / {i.color}</td><td className="r"><b className={i.stockQuantity === 0 ? 'bad' : ''}>{i.stockQuantity}</b></td></tr>
            ))}</tbody></table>
        )}
      </div>
    </>
  );
}
