import { useEffect, useRef, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { api, imgUrl } from '../api';
import { Badge, Empty, Field, Modal, Spinner, StarInput, useFetch } from '../components/ui';
import { useToast } from '../state';
import { ORDER_STATUS, PAYMENT_STATUS, PAY_METHOD, RETURN_STATUS, dateTime, money } from '../utils';

export default function OrderDetail() {
  const { id } = useParams();
  const toast = useToast();
  const { data: o, loading, error, reload } = useFetch(() => api.get('/api/orders/' + id), [id]);
  const ret = useFetch(() => api.get(`/api/orders/${id}/return-request`).catch(() => null), [id, o?.status]);
  const [reviewItem, setReviewItem] = useState(null);
  const [returning, setReturning] = useState(false);
  const [busy, setBusy] = useState(false);

  if (loading) return <Spinner />;
  if (error) return <Empty>{error.message}</Empty>;

  const cancel = async () => {
    if (!window.confirm('Bạn chắc chắn muốn hủy đơn này?')) return;
    setBusy(true);
    try { await api.put(`/api/orders/${o.id}/cancel`); toast.ok('Đã hủy đơn hàng'); reload(); } catch (e) { toast.err(e); } finally { setBusy(false); }
  };
  const payVnpay = async () => {
    setBusy(true);
    try { const r = await api.post(`/api/payments/${o.id}/vnpay-url`); window.location.href = r.paymentUrl; }
    catch (e) { toast.err(e); setBusy(false); }
  };

  const canCancel = ['PENDING', 'CONFIRMED'].includes(o.status);
  const canPay = o.paymentMethod === 'VNPAY' && o.paymentStatus === 'UNPAID' && o.status === 'PENDING';
  const rr = ret.data;

  return (
    <>
      <div className="crumbs"><Link to="/orders">← Đơn hàng của tôi</Link></div>
      <div className="between">
        <h1>Đơn {o.orderCode}</h1>
        <div className="badges"><Badge map={ORDER_STATUS} value={o.status} /><Badge map={PAYMENT_STATUS} value={o.paymentStatus} /></div>
      </div>
      <p className="muted">Đặt lúc {dateTime(o.createdAt)}</p>

      {o.status === 'DELIVERY_FAILED' && <div className="notice bad">Giao hàng không thành công. Hàng đã được hoàn về kho.</div>}
      {o.status === 'RETURNED' && <div className="notice">Đơn hàng đã được trả lại cửa hàng.</div>}
      {canPay && <div className="notice">Đơn chưa thanh toán{o.expiresAt && <> — sẽ tự hủy lúc <b>{dateTime(o.expiresAt)}</b></>}.
        <button className="btn sm" disabled={busy} onClick={payVnpay}>Thanh toán VNPay</button></div>}

      <div className="cartgrid">
        <div className="card nopad">
          {o.items.map((it) => (
            <div className="citem" key={it.id}>
              <div>
                <b>{it.productName}</b><div className="muted small">Size {it.size} · {it.color}</div>
                {it.printingType === 'PLAYER' && <div className="small">In áo: {it.printName} · Số {it.printNumber}</div>}
                {it.printingType === 'CUSTOM' && <div className="small">Yêu cầu in: {it.printDescription}</div>}
              </div>
              <div className="muted">{money(it.unitPrice)} × {it.quantity}</div>
              <div className="right"><b>{money(it.lineTotal)}</b>
                {o.status === 'COMPLETED' && <div><button className="link" onClick={() => setReviewItem(it)}>Đánh giá</button></div>}
              </div>
            </div>
          ))}
        </div>
        <aside className="card sum">
          <h3>Giao đến</h3>
          <b>{o.receiverName}</b> · {o.receiverPhone}
          <p className="muted">{o.shippingAddress}</p>
          {o.note && <p className="small">Ghi chú: {o.note}</p>}
          <hr />
          <div className="between"><span>Thanh toán</span><span>{PAY_METHOD[o.paymentMethod]?.split(' (')[0]}</span></div>
          <div className="between"><span>Tạm tính</span><span>{money(o.subtotal)}</span></div>
          {Number(o.discountAmount) > 0 && <div className="between ok"><span>Giảm giá</span><span>−{money(o.discountAmount)}</span></div>}
          <div className="between"><span>Vận chuyển</span><span>{Number(o.shippingFee) ? money(o.shippingFee) : 'Miễn phí'}</span></div>
          <div className="between total"><span>Tổng cộng</span><b>{money(o.totalAmount)}</b></div>
          {canCancel && <button className="btn danger block" disabled={busy} onClick={cancel}>Hủy đơn hàng</button>}
        </aside>
      </div>

      {(rr || o.status === 'COMPLETED') && (
        <div className="card">
          <h3>Trả hàng</h3>
          {rr ? (
            <>
              <p>Trạng thái: <span className={'badge ' + RETURN_STATUS[rr.status]?.tone}>{RETURN_STATUS[rr.status]?.label}</span>
                <span className="muted small"> · gửi lúc {dateTime(rr.createdAt)}</span></p>
              {rr.reason && <p>Lý do: {rr.reason}</p>}
              <div className="imgrow">{rr.imageUrls?.map((u) => <a key={u} href={imgUrl(u)} target="_blank" rel="noreferrer"><img src={imgUrl(u)} alt="Minh chứng" /></a>)}</div>
              {rr.staffNote && <p className="muted">Phản hồi của cửa hàng: {rr.staffNote}</p>}
            </>
          ) : (
            <>
              <p className="muted">Hàng nhận về không đúng ý? Chụp ảnh minh chứng kèm nhận xét, cửa hàng sẽ xem xét và duyệt yêu cầu trả hàng.</p>
              <button className="btn ghost" onClick={() => setReturning(true)}>Yêu cầu trả hàng</button>
            </>
          )}
        </div>

      )}

      {reviewItem && <ReviewModal item={reviewItem} onClose={() => setReviewItem(null)} />}
      {returning && <ReturnModal orderId={o.id} onClose={() => setReturning(false)} onDone={() => { setReturning(false); ret.reload(); }} />}
    </>
  );
}


function ReviewModal({ orderId, onClose, onDone }) {
  const toast = useToast();

  const [rating, setRating] = useState(5);
  const [comment, setComment] = useState('');
  const [files, setFiles] = useState([]);
  const [busy, setBusy] = useState(false);
  const [uploading, setUploading] = useState(0);

  const inputRef = useRef(null);
  const filesRef = useRef([]);

  const MAX_FILES = 5;
  const IMAGE_LIMIT = 5 * 1024 * 1024;
  const VIDEO_LIMIT = 50 * 1024 * 1024;

  useEffect(() => {
    filesRef.current = files;
  }, [files]);

  useEffect(() => {
    return () => {
      filesRef.current.forEach((item) => {
        URL.revokeObjectURL(item.preview);
      });
    };
  }, []);

  const pickFiles = (event) => {
    const selected = Array.from(event.target.files || []);

    if (!selected.length) return;

    const remaining = MAX_FILES - files.length;

    if (remaining <= 0) {
      toast.err({
        message: 'Mỗi đánh giá chỉ được tối đa 5 ảnh/video',
      });
      event.target.value = '';
      return;
    }

    const accepted = [];

    for (const file of selected) {
      if (accepted.length >= remaining) break;

      const isImage = [
        'image/jpeg',
        'image/png',
        'image/webp',
      ].includes(file.type);

      const isVideo = [
        'video/mp4',
        'video/webm',
      ].includes(file.type);

      if (!isImage && !isVideo) {
        toast.err({
          message: `Không hỗ trợ định dạng: ${file.name}`,
        });
        continue;
      }

      const maxSize = isVideo
        ? VIDEO_LIMIT
        : IMAGE_LIMIT;

      if (file.size > maxSize) {
        toast.err({
          message: `${file.name} vượt quá ${
            isVideo ? '50 MB' : '5 MB'
          }`,
        });
        continue;
      }

      const duplicated = [...files, ...accepted].some(
        (entry) =>
          entry.file.name === file.name &&
          entry.file.size === file.size &&
          entry.file.lastModified === file.lastModified
      );

      if (duplicated) continue;

      accepted.push({
        id: `${Date.now()}-${Math.random()}`,
        file,
        type: isVideo ? 'VIDEO' : 'IMAGE',
        preview: URL.createObjectURL(file),
      });
    }

    if (selected.length > remaining) {
      toast.err({
        message: 'Chỉ được chọn tối đa 5 ảnh/video',
      });
    }

    setFiles((old) => [...old, ...accepted]);
    event.target.value = '';
  };

  const removeFile = (id) => {
    if (busy) return;

    setFiles((old) => {
      const target = old.find((entry) => entry.id === id);

      if (target) {
        URL.revokeObjectURL(target.preview);
      }

      return old.filter((entry) => entry.id !== id);
    });
  };

  const submit = async (event) => {
    event.preventDefault();

    if (busy) return;

    setBusy(true);
    setUploading(0);

    try {
      const uploadedMedia = [];

      for (let i = 0; i < files.length; i++) {
        const entry = files[i];

        setUploading(i + 1);

        const formData = new FormData();
        formData.append('file', entry.file);

        const result = await api.upload(
          '/api/reviews/media/upload',
          formData
        );

        if (!result?.url || !result?.type) {
          throw new Error(
            'Upload tệp không trả về URL hợp lệ'
          );
        }

        uploadedMedia.push({
          url: result.url,
          type: result.type,
        });
      }

      await api.post('/api/reviews', {
        orderItemId: item.id,
        rating,
        comment: comment.trim(),
        media: uploadedMedia,
      });

      toast.ok('Đã gửi đánh giá thành công!');
      onClose();
    } catch (error) {
      toast.err(error);
    } finally {
      setBusy(false);
      setUploading(0);
    }
  };

  return (
    <Modal
      title={'Đánh giá: ' + item.productName}
      onClose={() => {
        if (!busy) onClose();
      }}
    >
      <form
        className="form review-upload-form"
        onSubmit={submit}
      >
        <div className="review-product-title">
          <span>Đánh giá sản phẩm</span>
          <strong>{item.productName}</strong>
          <small>
            Size {item.size} · {item.color}
          </small>
        </div>

        <Field label="Chất lượng sản phẩm">
          <StarInput
            value={rating}
            onChange={setRating}
          />
        </Field>

        <Field label="Nhận xét của bạn">
          <textarea
            maxLength={1000}
            rows={4}
            value={comment}
            onChange={(e) =>
              setComment(e.target.value)
            }
            placeholder="Chia sẻ cảm nhận về chất lượng, mẫu mã, kích thước và trải nghiệm sử dụng..."
          />
          <div className="review-character-count">
            {comment.length}/1000 ký tự
          </div>
        </Field>

        <div className="review-media-heading">
          <strong>Ảnh / Video sản phẩm</strong>
          <span>{files.length}/5 tệp</span>
        </div>

        <p className="review-media-hint">
          Có thể kết hợp ảnh và video. Mỗi ảnh tối đa
          5 MB, mỗi video tối đa 50 MB.
        </p>

        <input
          ref={inputRef}
          type="file"
          accept="image/jpeg,image/png,image/webp,video/mp4,video/webm"
          multiple
          hidden
          disabled={busy}
          onChange={pickFiles}
        />

        <div className="review-media-grid">
          {files.map((entry) => (
            <div
              className="review-media-preview"
              key={entry.id}
            >
              {entry.type === 'VIDEO' ? (
                <video
                  src={entry.preview}
                  controls
                  preload="metadata"
                />
              ) : (
                <img
                  src={entry.preview}
                  alt={entry.file.name}
                />
              )}

              <button
                type="button"
                className="review-media-remove"
                disabled={busy}
                onClick={() => removeFile(entry.id)}
                aria-label="Xóa tệp"
                title="Xóa tệp"
              >
                ×
              </button>

              <span className="review-media-type">
                {entry.type === 'VIDEO'
                  ? 'VIDEO'
                  : 'ẢNH'}
              </span>
            </div>
          ))}

          {files.length < MAX_FILES && (
            <button
              type="button"
              className="review-media-add"
              disabled={busy}
              onClick={() =>
                inputRef.current?.click()
              }
            >
              <span className="review-media-plus">＋</span>
              <span>Thêm ảnh/video</span>
            </button>
          )}
        </div>

        {busy && uploading > 0 && (
          <p className="review-upload-progress">
            Đang tải tệp {uploading}/{files.length}...
          </p>
        )}

        <div className="review-upload-footer">
          <button
            type="button"
            className="btn ghost"
            disabled={busy}
            onClick={onClose}
          >
            Hủy
          </button>

          <button
            type="submit"
            className="btn review-submit-button"
            disabled={busy}
          >
            {busy ? 'Đang gửi...' : 'Gửi đánh giá'}
          </button>
        </div>
      </form>
    </Modal>
  );
}



function ReturnModal({ orderId, onClose, onDone }) {
  const toast = useToast();
  const [reason, setReason] = useState('');
  const [files, setFiles] = useState([]);
  const [busy, setBusy] = useState(false);
  const pick = (e) => setFiles(Array.from(e.target.files || []).slice(0, 5));
  const submit = async (e) => {
    e.preventDefault();
    if (files.length === 0) return toast.err({ message: 'Hãy đính kèm ít nhất 1 ảnh minh chứng' });
    setBusy(true);
    const fd = new FormData();
    fd.append('reason', reason);
    files.forEach((f) => fd.append('images', f));
    try { await api.upload(`/api/orders/${orderId}/return-request`, fd); toast.ok('Đã gửi yêu cầu trả hàng'); onDone(); }
    catch (er) { toast.err(er); } finally { setBusy(false); }
  };
  return (
    <Modal title="Yêu cầu trả hàng" onClose={onClose}>
      <form className="form" onSubmit={submit}>
        <Field label="Nhận xét / lý do trả hàng"><textarea value={reason} onChange={(e) => setReason(e.target.value)} placeholder="Ví dụ: sản phẩm bị lỗi đường may, sai size…" required /></Field>
        <Field label="Ảnh minh chứng (tối đa 5 ảnh)" hint="Chụp rõ tình trạng sản phẩm">
          <input type="file" accept="image/*" multiple onChange={pick} />
        </Field>
        <div className="imgrow">{files.map((f) => <img key={f.name + f.size} src={URL.createObjectURL(f)} alt="" />)}</div>
        <button className="btn" disabled={busy}>Gửi yêu cầu</button>
      </form>
    </Modal>
  );
}
