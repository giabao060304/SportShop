import { useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../../api';
import { Badge, Empty, Modal, Pagination, Spinner, useFetch } from '../../components/ui';
import { TX_STATUS, dateTime, money } from '../../utils';

export default function StaffPayments() {
  const [f, setF] = useState({ orderId: '', status: '' });
  const [q, setQ] = useState(f);
  const [page, setPage] = useState(0);
  const [sel, setSel] = useState(null);
  const { data, loading, error } = useFetch(() => api.get('/api/staff/payments', { ...q, page, size: 10 }), [q, page]);
  const detail = useFetch(() => (sel ? api.get('/api/staff/payments/' + sel) : Promise.resolve(null)), [sel]);

  return (
    <>
      <h1>Giao dịch thanh toán</h1>
      <p className="muted small">Hiển thị các giao dịch qua cổng VNPay. Đơn COD theo dõi bằng trạng thái thanh toán của đơn hàng.</p>
      <form className="toolbar" onSubmit={(e) => { e.preventDefault(); setQ(f); setPage(0); }}>
        <input type="number" placeholder="Mã đơn (id)" value={f.orderId} onChange={(e) => setF({ ...f, orderId: e.target.value })} />
        <select value={f.status} onChange={(e) => setF({ ...f, status: e.target.value })}>
          <option value="">Mọi trạng thái</option>
          {Object.entries(TX_STATUS).map(([k, v]) => <option key={k} value={k}>{v.label}</option>)}
        </select>
        <button className="btn">Lọc</button>
      </form>
      {loading ? <Spinner /> : error ? <Empty>{error.message}</Empty> : data.content.length === 0 ? <Empty>Không có giao dịch.</Empty> : (
        <table className="table">
          <thead><tr><th>#</th><th>Đơn</th><th>Phương thức</th><th>Mã giao dịch</th><th>Trạng thái</th><th>Thanh toán lúc</th><th className="r">Số tiền</th></tr></thead>
          <tbody>{data.content.map((p) => (
            <tr key={p.id} className="click" onClick={() => setSel(p.id)}>
              <td>{p.id}</td><td><Link to={'/staff/orders/' + p.orderId} onClick={(e) => e.stopPropagation()}>#{p.orderId}</Link></td>
              <td>{p.method}</td><td>{p.transactionCode || '—'}</td>
              <td><Badge map={TX_STATUS} value={p.status} /></td><td>{dateTime(p.paidAt) || '—'}</td>
              <td className="r"><b>{money(p.amount)}</b></td>
            </tr>
          ))}</tbody>
        </table>
      )}
      <Pagination page={page} totalPages={data?.totalPages} onChange={setPage} />
      {sel && (
        <Modal title={'Giao dịch #' + sel} onClose={() => setSel(null)} wide>
          {detail.loading || !detail.data ? <Spinner /> : (
            <>
              <p>Đơn #{detail.data.orderId} · {money(detail.data.amount)} · <Badge map={TX_STATUS} value={detail.data.status} /></p>
              <p className="muted small">Tạo {dateTime(detail.data.createdAt)} · Thanh toán {dateTime(detail.data.paidAt) || '—'}</p>
              <b>Dữ liệu cổng thanh toán trả về (đối soát)</b>
              <pre className="pre">{detail.data.gatewayResponse || '(trống)'}</pre>
            </>
          )}
        </Modal>
      )}
    </>
  );
}
