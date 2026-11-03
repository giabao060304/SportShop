import { useState } from 'react';
import { api } from '../../api';
import { Empty, Spinner, useFetch } from '../../components/ui';
import { money } from '../../utils';

const iso = (d) => d.toISOString().slice(0, 10);
const today = new Date();
const first = new Date(today.getFullYear(), today.getMonth(), 1);

export default function AdminReports() {
  const [f, setF] = useState({ from: iso(first), to: iso(today), groupBy: 'day' });
  const [q, setQ] = useState(f);
  const rev = useFetch(() => api.get('/api/admin/reports/revenue', q), [q]);
  const prods = useFetch(() => api.get('/api/admin/reports/top-products', { from: q.from, to: q.to, limit: 10 }), [q]);
  const custs = useFetch(() => api.get('/api/admin/reports/top-customers', { from: q.from, to: q.to, limit: 10 }), [q]);
  const max = Math.max(1, ...(rev.data?.points || []).map((p) => Number(p.revenue)));

  return (
    <>
      <h1>Báo cáo doanh thu</h1>
      <p className="muted small">Doanh thu chỉ tính các đơn khách đã nhận hàng và đã thanh toán. Đơn giao thất bại hoặc trả hàng không tính.</p>
      <form className="toolbar" onSubmit={(e) => { e.preventDefault(); setQ(f); }}>
        <label className="small">Từ <input type="date" value={f.from} onChange={(e) => setF({ ...f, from: e.target.value })} /></label>
        <label className="small">Đến <input type="date" value={f.to} onChange={(e) => setF({ ...f, to: e.target.value })} /></label>
        <select value={f.groupBy} onChange={(e) => setF({ ...f, groupBy: e.target.value })}>
          <option value="day">Theo ngày</option><option value="month">Theo tháng</option>
        </select>
        <button className="btn">Xem</button>
      </form>

      {rev.loading ? <Spinner /> : rev.error ? <Empty>{rev.error.message}</Empty> : (
        <>
          <div className="stats">
            <div className="stat"><small>Tổng doanh thu</small><b>{money(rev.data.totalRevenue)}</b></div>
            <div className="stat"><small>Số đơn</small><b>{rev.data.totalOrders}</b></div>
            <div className="stat"><small>Giá trị TB / đơn</small><b>{money(rev.data.totalOrders ? Number(rev.data.totalRevenue) / rev.data.totalOrders : 0)}</b></div>
          </div>
          <div className="card">
            <h3>Doanh thu theo {f.groupBy === 'month' ? 'tháng' : 'ngày'}</h3>
            {rev.data.points.length === 0 ? <p className="muted">Không có dữ liệu trong khoảng này.</p> : (
              <div className="bars">
                {rev.data.points.map((p) => (
                  <div className="bar" key={p.period} title={`${p.period}: ${money(p.revenue)} (${p.orderCount} đơn)`}>
                    <i style={{ height: Math.max(2, (Number(p.revenue) / max) * 100) + '%' }} />
                    <span>{p.period.slice(-5)}</span>
                  </div>
                ))}
              </div>
            )}
          </div>
        </>
      )}

      <div className="two top">
        <div className="card">
          <h3>Sản phẩm bán chạy</h3>
          {prods.loading ? <Spinner /> : !prods.data?.length ? <p className="muted">Chưa có dữ liệu.</p> : (
            <table className="table"><thead><tr><th>Sản phẩm</th><th className="r">SL</th><th className="r">Doanh thu</th></tr></thead>
              <tbody>{prods.data.map((p) => <tr key={p.productId}><td>{p.productName}</td><td className="r">{p.quantity}</td><td className="r">{money(p.revenue)}</td></tr>)}</tbody></table>
          )}
        </div>
        <div className="card">
          <h3>Khách hàng mua nhiều</h3>
          {custs.loading ? <Spinner /> : !custs.data?.length ? <p className="muted">Chưa có dữ liệu.</p> : (
            <table className="table"><thead><tr><th>Khách</th><th className="r">Đơn</th><th className="r">Chi tiêu</th></tr></thead>
              <tbody>{custs.data.map((c) => <tr key={c.userId}><td>{c.fullName}<div className="muted small">{c.email}</div></td><td className="r">{c.orderCount}</td><td className="r">{money(c.spent)}</td></tr>)}</tbody></table>
          )}
        </div>
      </div>
    </>
  );
}
