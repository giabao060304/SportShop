import { useState } from 'react';
import { Link } from 'react-router-dom';
import { api, imgUrl } from '../../api';
import { Badge, Empty, Modal, Pagination, Spinner, useFetch } from '../../components/ui';
import { useToast } from '../../state';
import { RETURN_STATUS, dateTime } from '../../utils';

export default function StaffReturns() {
  const [status, setStatus] = useState('PENDING');
  const [page, setPage] = useState(0);
  const [sel, setSel] = useState(null);
  const { data, loading, reload } = useFetch(() => api.get('/api/staff/return-requests', { status, page, size: 10 }), [status, page]);

  return (
    <>
      <h1>Yêu cầu trả hàng</h1>
      <div className="tabs">
        {[['', 'Tất cả'], ...Object.entries(RETURN_STATUS).map(([k, v]) => [k, v.label])].map(([k, l]) => (
          <button key={k} className={status === k ? 'on' : ''} onClick={() => { setStatus(k); setPage(0); }}>{l}</button>
        ))}
      </div>
      {loading ? <Spinner /> : data.content.length === 0 ? <Empty>Không có yêu cầu nào.</Empty> : (
        <table className="table">
          <thead><tr><th>#</th><th>Đơn hàng</th><th>Lý do</th><th>Gửi lúc</th><th>Trạng thái</th><th /></tr></thead>
          <tbody>{data.content.map((r) => (
            <tr key={r.id}>
              <td>{r.id}</td>
              <td><Link to={'/staff/orders/' + r.orderId}>#{r.orderId}</Link></td>
              <td className="clip">{r.reason}</td>
              <td>{dateTime(r.createdAt)}</td>
              <td><Badge map={RETURN_STATUS} value={r.status} /></td>
              <td><button className="btn sm ghost" onClick={() => setSel(r)}>Xem & xử lý</button></td>
            </tr>
          ))}</tbody>
        </table>
      )}
      <Pagination page={page} totalPages={data?.totalPages} onChange={setPage} />
      {sel && <Decision req={sel} onClose={() => setSel(null)} onDone={() => { setSel(null); reload(); }} />}
    </>
  );
}

function Decision({ req, onClose, onDone }) {
  const toast = useToast();
  const [note, setNote] = useState('');
  const [busy, setBusy] = useState(false);
  const act = async (kind) => {
    const msg = kind === 'approve'
      ? 'Chấp nhận trả hàng? Hàng sẽ được cộng lại vào kho.'
      : 'Từ chối yêu cầu trả hàng này?';
    if (!window.confirm(msg)) return;
    setBusy(true);
    try { await api.put(`/api/staff/return-requests/${req.id}/${kind}`, { note: note || null }); toast.ok(kind === 'approve' ? 'Đã chấp nhận trả hàng' : 'Đã từ chối'); onDone(); }
    catch (e) { toast.err(e); } finally { setBusy(false); }
  };
  return (
    <Modal title={`Yêu cầu trả hàng #${req.id} — đơn #${req.orderId}`} onClose={onClose} wide>
      <p><b>Nhận xét của khách:</b> {req.reason || '(không có)'}</p>
      <div className="imgrow big">
        {req.imageUrls?.map((u) => <a key={u} href={imgUrl(u)} target="_blank" rel="noreferrer"><img src={imgUrl(u)} alt="Minh chứng" /></a>)}
      </div>
      <p className="muted small">Gửi lúc {dateTime(req.createdAt)}</p>
      {req.status === 'PENDING' ? (
        <>
          <textarea value={note} onChange={(e) => setNote(e.target.value)} maxLength={500} placeholder="Ghi chú phản hồi cho khách (không bắt buộc)" />
          <div className="row">
            <button className="btn" disabled={busy} onClick={() => act('approve')}>Chấp nhận trả hàng</button>
            <button className="btn danger" disabled={busy} onClick={() => act('reject')}>Từ chối</button>
          </div>
        </>
      ) : (
        <p><Badge map={RETURN_STATUS} value={req.status} /> {req.staffNote && <>— {req.staffNote}</>} <span className="muted small">{dateTime(req.decidedAt)}</span></p>
      )}
    </Modal>
  );
}
