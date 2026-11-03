import { useState } from 'react';
import { api } from '../../api';
import { Empty, Field, Pagination, Spinner, useFetch } from '../../components/ui';
import { useToast } from '../../state';
import { dateTime } from '../../utils';

const REASON = { IMPORT: 'Nhập kho', ORDER: 'Bán hàng', CANCEL: 'Hủy đơn', RETURN: 'Hàng hoàn về', ADJUST: 'Điều chỉnh' };

export default function StaffInventory() {
  const toast = useToast();
  const [threshold, setThreshold] = useState(5);
  const low = useFetch(() => api.get('/api/staff/inventory/low-stock', { threshold, limit: 50 }), [threshold]);
  const [vid, setVid] = useState('');
  const [mode, setMode] = useState('import');
  const [qty, setQty] = useState('');
  const [note, setNote] = useState('');
  const [busy, setBusy] = useState(false);
  const [view, setView] = useState('');
  const [page, setPage] = useState(0);
  const mv = useFetch(() => (view ? api.get(`/api/staff/inventory/variants/${view}/movements`, { page, size: 15 }) : Promise.resolve(null)), [view, page]);

  const submit = async (e) => {
    e.preventDefault(); setBusy(true);
    try {
      const r = mode === 'import'
        ? await api.post('/api/staff/inventory/import', { variantId: Number(vid), quantity: Number(qty), note: note || null })
        : await api.post('/api/staff/inventory/adjust', { variantId: Number(vid), delta: Number(qty), note });
      toast.ok(`Tồn kho mới của phiên bản #${r.variantId}: ${r.stockQuantity}`);
      setQty(''); setNote(''); low.reload(); if (view) mv.reload();
    } catch (er) { toast.err(er); } finally { setBusy(false); }
  };

  return (
    <>
      <h1>Kho hàng</h1>
      <div className="two top">
        <form className="card form" onSubmit={submit}>
          <div className="tabs"><button type="button" className={mode === 'import' ? 'on' : ''} onClick={() => setMode('import')}>Nhập kho</button>
            <button type="button" className={mode === 'adjust' ? 'on' : ''} onClick={() => setMode('adjust')}>Điều chỉnh</button></div>
          <Field label="ID phiên bản (variantId)" hint="Xem ở bảng “Sắp hết hàng” hoặc trang sửa sản phẩm"><input type="number" value={vid} onChange={(e) => setVid(e.target.value)} required /></Field>
          <Field label={mode === 'import' ? 'Số lượng nhập' : 'Số lượng thay đổi (+ tăng, − giảm)'}>
            <input type="number" value={qty} min={mode === 'import' ? 1 : undefined} onChange={(e) => setQty(e.target.value)} required />
          </Field>
          <Field label={mode === 'import' ? 'Ghi chú' : 'Lý do điều chỉnh (bắt buộc)'}><input value={note} onChange={(e) => setNote(e.target.value)} required={mode === 'adjust'} /></Field>
          <button className="btn" disabled={busy}>{mode === 'import' ? 'Nhập kho' : 'Điều chỉnh tồn kho'}</button>
        </form>

        <div className="card">
          <div className="between"><h3>Sắp hết hàng</h3>
            <label className="small">Ngưỡng ≤ <input className="w60" type="number" min="0" value={threshold} onChange={(e) => setThreshold(Number(e.target.value))} /></label></div>
          {low.loading ? <Spinner /> : !low.data?.length ? <p className="muted">Không có.</p> : (
            <table className="table"><thead><tr><th>ID</th><th>Sản phẩm</th><th>Size/Màu</th><th className="r">Tồn</th><th /></tr></thead>
              <tbody>{low.data.map((i) => (
                <tr key={i.variantId}><td>{i.variantId}</td><td>{i.productName}<div className="muted small">{i.sku}</div></td><td>{i.size}/{i.color}</td>
                  <td className="r"><b className={i.stockQuantity === 0 ? 'bad' : ''}>{i.stockQuantity}</b></td>
                  <td><button className="link" onClick={() => { setVid(String(i.variantId)); setView(String(i.variantId)); setPage(0); }}>Chọn</button></td></tr>
              ))}</tbody></table>
          )}
        </div>
      </div>

      <div className="card">
        <div className="between"><h3>Lịch sử biến động kho</h3>
          <span className="row"><input type="number" placeholder="variantId" value={view} onChange={(e) => { setView(e.target.value); setPage(0); }} /></span></div>
        {!view ? <p className="muted">Nhập variantId để xem lịch sử.</p> : mv.loading ? <Spinner /> : mv.error ? <Empty>{mv.error.message}</Empty> : !mv.data?.content.length ? <Empty>Chưa có biến động.</Empty> : (
          <>
            <table className="table"><thead><tr><th>Thời gian</th><th>Lý do</th><th className="r">Thay đổi</th><th className="r">Tồn sau</th><th>Đơn</th><th>Ghi chú</th></tr></thead>
              <tbody>{mv.data.content.map((m) => (
                <tr key={m.id}><td>{dateTime(m.createdAt)}</td><td>{REASON[m.reason] || m.reason}</td>
                  <td className={'r ' + (m.changeQty > 0 ? 'ok' : 'bad')}><b>{m.changeQty > 0 ? '+' : ''}{m.changeQty}</b></td>
                  <td className="r">{m.stockAfter}</td><td>{m.refOrderId ? '#' + m.refOrderId : ''}</td><td>{m.note}</td></tr>
              ))}</tbody></table>
            <Pagination page={page} totalPages={mv.data.totalPages} onChange={setPage} />
          </>
        )}
      </div>
    </>
  );
}
