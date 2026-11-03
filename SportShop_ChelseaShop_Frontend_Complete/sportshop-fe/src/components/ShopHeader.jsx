
import { useEffect, useState } from 'react';
import {
  Link,
  useLocation,
  useNavigate
} from 'react-router-dom';

import {
  useAuth,
  useCart,
  useShop
} from '../state';

import {
  LEAGUE_GROUPS,
  ACCESSORY_GROUPS
} from '../menu';

import { money, flattenCategories } from '../utils';
import { api } from '../api';
import { useFetch } from './ui';

export default function ShopHeader() {
  const [active, setActive] = useState('');
  const [mobile, setMobile] = useState(false);
  const [cartOpen, setCartOpen] = useState(false);
  const [q, setQ] = useState('');

  const {
    user,
    logout,
    isAdmin,
    isStaff
  } = useAuth();

  const {
    cart,
    count,
    update,
    remove
  } = useCart();

  const shop = useShop();
  const nav = useNavigate();
  const loc = useLocation();
const categories = useFetch(
  () => api.get('/api/categories'),
  []
);

const flatCategories = flattenCategories(
  categories.data || []
);
  const isManagement =
    loc.pathname.startsWith('/staff') ||
    loc.pathname.startsWith('/admin');

  const canManage = isAdmin || isStaff;

  const managementUrl = isAdmin
    ? '/admin/reports'
    : '/staff';

  const managementLabel = isAdmin
    ? 'TRANG QUẢN TRỊ'
    : 'TRANG NHÂN VIÊN';

  useEffect(() => {
    setActive('');
    setMobile(false);
    setCartOpen(false);
  }, [loc.pathname, loc.search]);

  useEffect(() => {
    const previousOverflow = document.body.style.overflow;

    if (cartOpen) {
      document.body.style.overflow = 'hidden';
    }

    return () => {
      document.body.style.overflow = previousOverflow;
    };
  }, [cartOpen]);

  const go = (s) =>
    '/products?keyword=' + encodeURIComponent(s);
const goAccessory = (name) => {
  const normalize = (value) =>
    String(value || '')
      .normalize('NFD')
      .replace(/[\u0300-\u036f]/g, '')
      .replace(/đ/g, 'd')
      .replace(/Đ/g, 'D')
      .toLowerCase()
      .trim();

  const category = flatCategories.find(
    (c) => normalize(c.name) === normalize(name)
  );

  if (category) {
    return '/products?categoryId=' + category.id;
  }

  // Nếu chưa có danh mục tương ứng trong database,
  // vẫn giữ chức năng tìm kiếm như trước.
  return go(name);
};
  const submit = (e) => {
    e.preventDefault();

    if (!q.trim()) {
      nav('/products');
    } else {
      nav(go(q.trim()));
    }

    setQ('');
  };

  const handleLogout = () => {
    logout();
    setActive('');
    setMobile(false);
    setCartOpen(false);
    nav('/');
  };

  const dropdown = (id, title, groups) => (
    <div
      className={
        'cs-navgroup ' +
        (active === id ? 'expanded' : '')
      }
      onMouseEnter={() => {
        if (window.innerWidth > 760) {
          setActive(id);
        }
      }}
      onMouseLeave={() => {
        if (window.innerWidth > 760) {
          setActive('');
        }
      }}
    >
      <button
        type="button"
        onClick={() =>
          setActive(active === id ? '' : id)
        }
        aria-expanded={active === id}
      >
        {title}
        <span>⌄</span>
      </button>

      <div className="cs-mega">
        <div className="cs-mega-inner">
          {groups.map((g) => (
            <section key={g.label}>
              <h3>{g.label}</h3>

              {(g.clubs || g.items || []).map((s) => (
  <Link
    key={s}
    to={
      id === 'accessories'
        ? goAccessory(s)
        : go(s)
    }
  >
    {s}
  </Link>
))}
            </section>
          ))}

          <Link
            className="cs-mega-all"
            to="/products"
          >
            XEM TẤT CẢ SẢN PHẨM ↗
          </Link>
        </div>
      </div>
    </div>
  );

  return (
    <>
      <div className="cs-announcement">
        MIỄN PHÍ GIAO HÀNG CHO ĐƠN ĐỦ ĐIỀU KIỆN
        <span>✦</span>
        PHONG CÁCH BÓNG ĐÁ MỖI NGÀY
      </div>

      <header className="cs-header">
        <div className="cs-header-main cs-shell">
          <button
            type="button"
            className="cs-mobile-toggle"
            aria-label="Mở menu"
            aria-expanded={mobile}
            onClick={() => setMobile(!mobile)}
          >
            ☰
          </button>


<Link className="cs-brand" to="/">
  <img
    src="/chelsea-logo.png"
    alt="Chelsea FC"
    className="cs-chelsea-logo"
  />

  <span className="cs-brand-text">
    SPORTSHOP
    <small>THE FOOTBALL STORE</small>
  </span>
</Link>


          <form
            className="cs-search"
            onSubmit={submit}
          >
            <input
              aria-label="Tìm sản phẩm"
              placeholder="Tìm áo đấu, câu lạc bộ, phụ kiện..."
              value={q}
              onChange={(e) => setQ(e.target.value)}
            />

            <button
              type="submit"
              aria-label="Tìm kiếm"
            >
              ⌕
            </button>
          </form>

          <div className="cs-actions">
            <Link
              to={user ? '/profile' : '/login'}
              aria-label="Tài khoản"
              title={user?.fullName || 'Tài khoản'}
            >
              ♙
              <span>
                {user
                  ? user.fullName || 'Tài khoản'
                  : 'Đăng nhập'}
              </span>
            </Link>

            <Link
              to="/wishlist"
              aria-label="Yêu thích"
            >
              ♡
              <span>Yêu thích</span>
            </Link>

            <button
              type="button"
              onClick={() => setCartOpen(true)}
              aria-label="Giỏ hàng"
            >
              ♧
              <span>Giỏ hàng</span>
              <b>{count}</b>
            </button>
          </div>
        </div>

        <nav
          className={
            'cs-navigation ' +
            (mobile ? 'is-mobile-open' : '')
          }
          aria-label="Điều hướng chính"
        >
          <div className="cs-shell cs-nav-inner">
            {isManagement && (
              <Link to="/">
                ← VỀ TRANG CHỦ
              </Link>
            )}

            <Link to="/products?sort=newest">
              HÀNG MỚI
            </Link>

            {dropdown(
              'kits',
              'ÁO ĐẤU',
              LEAGUE_GROUPS
            )}

            {dropdown(
              'accessories',
              'PHỤ KIỆN',
              ACCESSORY_GROUPS
            )}

            <Link to="/products?sort=price_asc">
              ƯU ĐÃI
            </Link>

            <Link to="/products">
              TẤT CẢ SẢN PHẨM
            </Link>

            <Link to="/orders">
              TRA CỨU ĐƠN HÀNG
            </Link>

            {canManage && (
              <Link
                to={managementUrl}
                className={
                  isManagement
                    ? 'cs-management-active'
                    : ''
                }
                aria-current={
                  isManagement ? 'page' : undefined
                }
              >
                {managementLabel}
              </Link>
            )}

            {user && (
              <button
                type="button"
                className="cs-logout"
                onClick={handleLogout}
              >
                ĐĂNG XUẤT
              </button>
            )}
          </div>
        </nav>
      </header>

      {cartOpen && (
        <div
          className="cs-cart-backdrop"
          onMouseDown={(e) => {
            if (e.target === e.currentTarget) {
              setCartOpen(false);
            }
          }}
        >
          <aside
            className="cs-cart"
            role="dialog"
            aria-modal="true"
            aria-label="Giỏ hàng"
          >
            <div className="cs-cart-head">
              <h2>GIỎ HÀNG ({count})</h2>

              <button
                type="button"
                onClick={() => setCartOpen(false)}
                aria-label="Đóng"
              >
                ×
              </button>
            </div>

            <div className="cs-cart-items">
              {!cart?.items?.length ? (
                <p>
                  Giỏ hàng của bạn đang trống.
                </p>
              ) : (
                cart.items.map((it) => (
                  <article key={it.itemId}>
                    <strong>
                      {it.productName}
                    </strong>

                    <small>
                      {[
                        it.size,
                        it.color
                      ]
                        .filter(Boolean)
                        .join(' / ')}
                    </small>

                    <div className="cs-cart-line">
                      <div className="cs-qty">
                        <button
                          type="button"
                          onClick={() =>
                            update(
                              it.itemId,
                              Math.max(
                                1,
                                it.quantity - 1
                              )
                            )
                          }
                          disabled={it.quantity <= 1}
                        >
                          −
                        </button>

                        <span>
                          {it.quantity}
                        </span>

                        <button
                          type="button"
                          onClick={() =>
                            update(
                              it.itemId,
                              it.quantity + 1
                            )
                          }
                        >
                          +
                        </button>
                      </div>

                      <b>
                        {money(it.lineTotal)}
                      </b>

                      <button
                        type="button"
                        className="cs-remove"
                        onClick={() =>
                          remove(it.itemId)
                        }
                      >
                        Xóa
                      </button>
                    </div>
                  </article>
                ))
              )}
            </div>

            <div className="cs-cart-foot">
              <div>
                <span>Tạm tính</span>

                <strong>
                  {money(
                    cart?.totalAmount ||
                    cart?.totalPrice ||
                    0
                  )}
                </strong>
              </div>

              <Link
                className="cs-checkout"
                to="/checkout"
                onClick={() => setCartOpen(false)}
              >
                TIẾN HÀNH THANH TOÁN →
              </Link>

              <Link
                to="/cart"
                onClick={() => setCartOpen(false)}
              >
                Xem giỏ hàng đầy đủ
              </Link>
            </div>
          </aside>
        </div>
      )}
    </>
  );
}
