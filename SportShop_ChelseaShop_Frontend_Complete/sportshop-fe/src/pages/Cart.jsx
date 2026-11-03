import { Link, useNavigate } from 'react-router-dom';
import { Empty } from '../components/ui';
import { useCart, useShop, useToast } from '../state';
import { money } from '../utils';

export default function Cart() {
  const { cart, update, remove, clear } = useCart();
  const toast = useToast();
  const nav = useNavigate();
  const shop = useShop();

  if (!cart) return <p className="muted">Đang tải giỏ hàng…</p>;
  if (cart.items.length === 0) return <Empty>Giỏ hàng trống. <Link to="/products">Tiếp tục mua sắm</Link></Empty>;

  const act = (fn) => fn().catch((e) => toast.err(e));

  return (
    <>
      <div className="between"><h1>Giỏ hàng ({cart.totalQuantity})</h1>
        <button className="link danger" onClick={() => window.confirm('Xóa toàn bộ giỏ hàng?') && act(clear)}>Xóa tất cả</button></div>
      <div className="cartgrid">
        <div className="card">
          {cart.items.map((it) => (
            <div className={'citem' + (it.available ? '' : ' off')} key={it.itemId}>
              <div>
                <b>{it.productName}</b>
                <div className="muted small">Size {it.size} · {it.color}</div>
                {it.printingType === 'PLAYER' && <div className="small">In áo: {it.printName} · Số {it.printNumber}</div>}
                {it.printingType === 'CUSTOM' && <div className="small">Yêu cầu in: {it.printDescription}</div>}
                {!it.available && <div className="bad small">Không đủ hàng (còn {it.stockQuantity}) — hãy giảm số lượng hoặc xóa</div>}
                <button className="link danger" onClick={() => act(() => remove(it.itemId))}>Xóa</button>
              </div>
              <div className="qty">
                <button onClick={() => it.quantity > 1 && act(() => update(it.itemId, it.quantity - 1))}>−</button>
                <input readOnly value={it.quantity} />
                <button onClick={() => it.quantity < 99 && act(() => update(it.itemId, it.quantity + 1))}>+</button>
              </div>
              <div className="right"><div className="muted small">{money(it.unitPrice)}</div><b>{money(it.lineTotal)}</b></div>
            </div>
          ))}
        </div>
        <aside className="card sum">
          <h3>Tóm tắt</h3>
          <div className="between"><span>Tạm tính</span><b>{money(cart.subtotal)}</b></div>
          {shop.freeShipThreshold > 0 && (
            <p className="muted small">
              {Number(cart.subtotal) >= Number(shop.freeShipThreshold)
                ? 'Đơn của bạn được miễn phí vận chuyển.'
                : `Mua thêm ${money(Number(shop.freeShipThreshold) - Number(cart.subtotal))} để được miễn phí vận chuyển.`}
            </p>
          )}
          <button className="btn block lg" disabled={cart.hasUnavailableItems} onClick={() => nav('/checkout')}>Tiến hành đặt hàng</button>
          {cart.hasUnavailableItems && <p className="bad small">Có sản phẩm không đủ hàng, hãy xử lý trước khi đặt.</p>}
        </aside>
      </div>
    </>
  );
}
