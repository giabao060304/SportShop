import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { imgUrl } from '../api';
import { money, discountPercent } from '../utils';

export function Badge({ map, value }) {
  const s = map[value] || { label: value, tone: 'gray' };
  return <span className={'badge ' + s.tone}>{s.label}</span>;
}

export function Spinner() {
  return <div className="spinner" aria-label="Đang tải" />;
}

export function Empty({ children }) {
  return <div className="empty">{children}</div>;
}

export function Pagination({ page, totalPages, onChange }) {
  if (!totalPages || totalPages <= 1) return null;
  const pages = [];
  const from = Math.max(0, Math.min(page - 2, totalPages - 5));
  for (let i = from; i < Math.min(totalPages, from + 5); i++) pages.push(i);
  return (
    <div className="pager">
      <button disabled={page === 0} onClick={() => onChange(page - 1)}>‹</button>
      {pages.map((p) => (
        <button key={p} className={p === page ? 'on' : ''} onClick={() => onChange(p)}>{p + 1}</button>
      ))}
      <button disabled={page >= totalPages - 1} onClick={() => onChange(page + 1)}>›</button>
    </div>
  );
}

export function Modal({ title, onClose, children, wide }) {
  useEffect(() => {
    const h = (e) => e.key === 'Escape' && onClose();
    window.addEventListener('keydown', h);
    return () => window.removeEventListener('keydown', h);
  }, [onClose]);
  return (
    <div className="overlay" onMouseDown={(e) => e.target === e.currentTarget && onClose()}>
      <div className={'modal' + (wide ? ' wide' : '')}>
        <div className="modal-head">
          <h3>{title}</h3>
          <button className="x" onClick={onClose} aria-label="Đóng">×</button>
        </div>
        <div className="modal-body">{children}</div>
      </div>
    </div>
  );
}

export function Field({ label, error, children, hint }) {
  return (
    <label className="field">
      <span>{label}</span>
      {children}
      {hint && <small className="hint">{hint}</small>}
      {error && <small className="err">{error}</small>}
    </label>
  );
}

export function Stars({ value = 0, size = 16 }) {
  const v = Math.round(Number(value) || 0);
  return (
    <span className="stars" style={{ fontSize: size }} title={Number(value || 0).toFixed(1) + '/5'}>
      {'★★★★★'.slice(0, v)}<i>{'★★★★★'.slice(v)}</i>
    </span>
  );
}

export function StarInput({ value, onChange }) {
  return (
    <span className="stars input">
      {[1, 2, 3, 4, 5].map((n) => (
        <button type="button" key={n} className={n <= value ? 'on' : ''} onClick={() => onChange(n)}>★</button>
      ))}
    </span>
  );
}

export function ProductCard({ p, onWish, wished }) {
  return (
    <div className="pcard">
      <Link to={'/products/' + p.slug} className="pimg">
        <img src={imgUrl(p.mainImageUrl)} alt={p.name} loading="lazy" />
       {!p.inStock ? (
  <span className="soldout">Hết hàng</span>
) : p.newArrival ? (
  <span className="new-badge">NEW</span>
) : p.reviewCount >= 3 ? (
  <span className="hot">HOT</span>
) : null}
      </Link>
      <div className="pbody">
        <Link to={'/products/' + p.slug} className="pname">{p.name}</Link>
               <div className="pricebox">
          <b className={'price' + (discountPercent(p.originalPrice, p.price) ? ' sale' : '')}>{money(p.price)}</b>
          {discountPercent(p.originalPrice, p.price) > 0 && (
            <>
              <s className="oldprice">{money(p.originalPrice)}</s>
              <span className="offtag">-{discountPercent(p.originalPrice, p.price)}%</span>
            </>
          )}
        </div>
        <Link to={'/products/' + p.slug} className="btn sm block">Chọn tùy chọn</Link>
        {onWish && (
          <button className="wishlink" onClick={() => onWish(p)}>{wished ? '♥ Đã yêu thích' : '♡ Thêm vào yêu thích'}</button>
        )}
      </div>
    </div>
  );
}

/** Hook tải dữ liệu đơn giản. */
export function useFetch(fn, deps) {
  const [state, set] = useState({ data: null, loading: true, error: null });
  const [tick, setTick] = useState(0);
  useEffect(() => {
    let alive = true;
    set((s) => ({ ...s, loading: true, error: null }));
    fn().then((data) => alive && set({ data, loading: false, error: null }))
      .catch((error) => alive && set({ data: null, loading: false, error }));
    return () => { alive = false; };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [...deps, tick]);
  return { ...state, reload: () => setTick((t) => t + 1) };
}

export function useConfirm() {
  return (msg) => window.confirm(msg);
}
