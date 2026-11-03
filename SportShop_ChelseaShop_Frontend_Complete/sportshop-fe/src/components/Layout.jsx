import ShopHeader from './ShopHeader';
import { useEffect, useRef, useState } from 'react';
import { CLUBS, LEAGUES, ACCESSORIES, JERSEY_CAT, ACC_CAT, SOCIAL, MESSENGER } from '../menu';
import { Link, NavLink, Outlet, useNavigate, Navigate, useLocation } from 'react-router-dom';
import { useAuth, useCart, useShop } from '../state';
import { Spinner, useFetch } from './ui';
import { api } from '../api';
import { money } from '../utils';

const ICON = {
  facebook: <svg viewBox="0 0 24 24"><path fill="#fff" d="M14 8h3V4h-3c-2.8 0-4 1.8-4 4v2H7v4h3v8h4v-8h3l1-4h-4V8.5c0-.3.2-.5.5-.5z"/></svg>,
  zalo: <b>Zalo</b>,
  instagram: <svg viewBox="0 0 24 24" fill="none" stroke="#fff" strokeWidth="2"><rect x="3" y="3" width="18" height="18" rx="5"/><circle cx="12" cy="12" r="4"/><circle cx="17.5" cy="6.5" r="1" fill="#fff"/></svg>,
  youtube: <svg viewBox="0 0 24 24"><path fill="#fff" d="M9 7v10l8-5z"/></svg>,
  tiktok: <svg viewBox="0 0 24 24"><path fill="#fff" d="M16 3c.3 2.2 1.6 3.6 4 3.8v3c-1.5 0-2.9-.5-4-1.3V15a6 6 0 11-6-6v3.1A3 3 0 1013 15V3z"/></svg>,
};

export function SocialLinks() {
  return (
    <div className="social">
      {SOCIAL.map((x) => (
        <a key={x.key} className={'soc ' + x.key} href={x.href} target="_blank" rel="noreferrer" title={x.label} aria-label={x.label}>{ICON[x.key]}</a>
      ))}
    </div>
  );
}

export function Header() {
  const { user, logout, isStaff, isAdmin } = useAuth();
  const { count } = useCart();
  const shop = useShop();
  const nav = useNavigate();
  const loc = useLocation();
  const cats = useFetch(() => api.get('/api/categories'), []);

  // tìm id danh mục theo tên (khai báo ở menu.js)
  const catId = (name) => (cats.data || []).find((c) => c.name.trim().toLowerCase() === name.toLowerCase())?.id;
  const jerseyId = catId(JERSEY_CAT);
  const accId = catId(ACC_CAT);
  // tạo link: lọc theo danh mục (nếu có) + từ khóa
  const to = (id, k) => '/products?' + [id ? 'categoryId=' + id : '', k ? 'keyword=' + encodeURIComponent(k) : ''].filter(Boolean).join('&');

  const [kw, setKw] = useState('');
  const [open, setOpen] = useState('');        // menu con đang mở
  const [drawer, setDrawer] = useState(false); // menu trượt trên điện thoại
  const [searching, setSearching] = useState(false);
  const [umenu, setUmenu] = useState(false);
  const ref = useRef();
  const timer = useRef();

  useEffect(() => { setOpen(''); setDrawer(false); setSearching(false); }, [loc.pathname, loc.search]);
  useEffect(() => {
    const h = (e) => ref.current && !ref.current.contains(e.target) && setUmenu(false);
    document.addEventListener('mousedown', h);
    return () => document.removeEventListener('mousedown', h);
  }, []);

  const submit = (e) => {
    e.preventDefault();
    nav('/products' + (kw.trim() ? '?keyword=' + encodeURIComponent(kw.trim()) : ''));
  };
  const free = Number(shop.freeShipThreshold) > 0
    ? 'FREESHIP ĐƠN HÀNG ' + money(shop.freeShipThreshold).replace('₫', 'Đ')
    : 'GIAO HÀNG TOÀN QUỐC';
  const toggle = (k) => setOpen((o) => (o === k ? '' : k));

  // rê chuột (chỉ trên máy tính); đóng menu trễ 0,2 giây để không bị mất list khi chuột lệch
  const hover = (k) => ({
    onMouseEnter: () => {
      if (window.innerWidth <= 900) return;
      clearTimeout(timer.current);
      setOpen(k);
    },
    onMouseLeave: () => {
      if (window.innerWidth <= 900) return;
      clearTimeout(timer.current);
      timer.current = setTimeout(() => setOpen(''), 200);
    },
  });

  return (
    <header className="header">
      <div className="topbar">
        <div className="container tbrow">
          <div className="tbl"><span className="lang">Vietnamese ▾</span><span>{free}</span></div>
          <nav>
            {shop.phone && <a href={'tel:' + shop.phone}>LIÊN HỆ</a>}
            <Link to="/orders">TRA CỨU ĐƠN</Link>
          </nav>
        </div>
      </div>

      <div className="mainbar">
        <div className="container hrow">
          <button className="burger" aria-label="Menu" onClick={() => setDrawer((d) => !d)}>☰</button>
          <Link to="/" className="logo">
            <img src="/logo.png" alt="" className="logo-img" onError={(e) => (e.currentTarget.style.display = 'none')} />
            <span>{(shop.name || 'Sport Shop').toUpperCase()}</span>
          </Link>

          <nav className={'mainnav' + (drawer ? ' show' : '')}>
            <NavLink to="/products?sort=newest">New in ✨</NavLink>

            <div className={'has' + (open === 'club' ? ' open' : '')} {...hover('club')}>
              <button className="navbtn" onClick={() => toggle('club')}>Áo bóng đá <i>▾</i></button>
              <div className="mega">
                <div className="megacol">
                  <h5>Xem áo đấu theo CLB</h5>
                  <ul>{CLUBS.map((c) => <li key={c.label}><Link to={to(jerseyId, c.k)}>{c.label}</Link></li>)}</ul>
                </div>
                <div className="megacol">
                  <h5>Xem theo giải đấu</h5>
                  <ul>{LEAGUES.map((c) => <li key={c.label}><Link to={to(jerseyId, c.k)}>{c.label}</Link></li>)}</ul>
                  <Link to={to(jerseyId)} className="btn sm megaall">Xem tất cả áo bóng đá →</Link>
                </div>
              </div>
            </div>

            {(cats.data || []).length > 0 && (
              <div className={'has' + (open === 'cat' ? ' open' : '')} {...hover('cat')}>
                <button className="navbtn" onClick={() => toggle('cat')}>Danh mục <i>▾</i></button>
                <div className="mega small">
                  <div className="megacol">
                    <ul>{cats.data.map((c) => (
                      <li key={c.id}><Link to={'/products?categoryId=' + c.id}>{c.name}</Link></li>
                    ))}</ul>
                  </div>
                </div>
              </div>
            )}

            <NavLink to="/products?keyword=in%20%E1%BA%A5n">In ấn</NavLink>

            <div className={'has' + (open === 'acc' ? ' open' : '')} {...hover('acc')}>
              <button className="navbtn" onClick={() => toggle('acc')}>Phụ kiện <i>▾</i></button>
              <div className="mega small">
                <div className="megacol">
                  <ul>
                    {ACCESSORIES.map((c) => <li key={c.label}><Link to={to(accId, c.k)}>{c.label}</Link></li>)}
                    <li><Link to={to(accId)}><b>Xem tất cả phụ kiện →</b></Link></li>
                  </ul>
                </div>
              </div>
            </div>

            <NavLink to="/products?sort=price_asc">Big sale 🔥</NavLink>
          </nav>

          <div className="icons">
            <button className="ico" aria-label="Tìm kiếm" onClick={() => setSearching((s) => !s)}>
              <svg viewBox="0 0 24 24" fill="none" stroke="#fff" strokeWidth="2"><circle cx="11" cy="11" r="7" /><path d="M20 20l-4-4" /></svg>
            </button>
            {user ? (
              <div className="user" ref={ref}>
                <button className="ico" aria-label="Tài khoản" onClick={() => setUmenu((m) => !m)}>
                  <svg viewBox="0 0 24 24" fill="none" stroke="#fff" strokeWidth="2"><circle cx="12" cy="8" r="4" /><path d="M4 21c0-4 4-6 8-6s8 2 8 6" /></svg>
                </button>
                {umenu && (
                  <div className="menu" onClick={() => setUmenu(false)}>
                    <div className="menuname">{user.fullName}</div>
                    <Link to="/orders">Đơn hàng của tôi</Link>
                    <Link to="/wishlist">Yêu thích</Link>
                    <Link to="/profile">Tài khoản & địa chỉ</Link>
                    {isStaff && <Link to="/staff">Trang nhân viên</Link>}
                    {isAdmin && <Link to="/admin/reports">Trang quản trị</Link>}
                    <button onClick={() => { logout(); nav('/'); }}>Đăng xuất</button>
                  </div>
                )}
              </div>
            ) : (
              <Link to="/login" className="ico" aria-label="Đăng nhập">
                <svg viewBox="0 0 24 24" fill="none" stroke="#fff" strokeWidth="2"><circle cx="12" cy="8" r="4" /><path d="M4 21c0-4 4-6 8-6s8 2 8 6" /></svg>
              </Link>
            )}
            <NavLink to="/cart" className="ico cartico" aria-label="Giỏ hàng">
              <svg viewBox="0 0 24 24" fill="none" stroke="#fff" strokeWidth="2"><path d="M2 3h3l2.5 12h11L21 7H6" /><circle cx="9" cy="20" r="1.5" /><circle cx="18" cy="20" r="1.5" /></svg>
              <em>{count}</em>
            </NavLink>
          </div>
        </div>
        {searching && (
          <form className="searchpop container" onSubmit={submit}>
            <input autoFocus value={kw} onChange={(e) => setKw(e.target.value)} placeholder="Tìm áo đấu, CLB, cầu thủ…" />
            <button className="btn">Tìm</button>
          </form>
        )}
      </div>
    </header>
  );
}

export function FloatingContact() {
  const shop = useShop();
  const [top, setTop] = useState(false);
  useEffect(() => {
    const h = () => setTop(window.scrollY > 300);
    window.addEventListener('scroll', h);
    return () => window.removeEventListener('scroll', h);
  }, []);
  return (
    <div className="floaters">
      {top && <button className="fl up" aria-label="Lên đầu trang" onClick={() => window.scrollTo({ top: 0, behavior: 'smooth' })}>⌃</button>}

{shop.phone && (
  <a
    className="fl phone cs-phone-button"
    href={'tel:' + shop.phone}
    aria-label="Gọi điện"
    title={'Gọi ' + shop.phone}
  >
    <svg
      viewBox="0 0 24 24"
      width="27"
      height="27"
      fill="currentColor"
      aria-hidden="true"
    >
      <path d="M6.62 10.79a15.05 15.05 0 006.59 6.59l2.2-2.2a1 1 0 011.01-.24c1.12.37 2.33.57 3.58.57a1 1 0 011 1V20a1 1 0 01-1 1C10.61 21 3 13.39 3 4a1 1 0 011-1h3.5a1 1 0 011 1c0 1.25.2 2.46.57 3.58a1 1 0 01-.25 1.01l-2.2 2.2z" />
    </svg>
  </a>
)}

      <a className="fl zalo" href={SOCIAL.find((s) => s.key === 'zalo').href} target="_blank" rel="noreferrer" aria-label="Zalo">Zalo</a>
      <a className="fl mess" href={MESSENGER} target="_blank" rel="noreferrer" aria-label="Messenger">💬</a>
    </div>
  );
}

export function ShopLayout() {
 const shop=useShop();
 return <div className="cs-app"><ShopHeader/><main className="cs-main"><Outlet/></main><footer className="cs-footer"><div className="cs-shell cs-footer-grid"><div><div className="cs-footer-logo">SPORTSHOP<span>★</span></div><p>Đam mê bóng đá, thể hiện phong cách riêng. Áo đấu và phụ kiện dành cho mọi cổ động viên.</p></div><div><h3>KHÁM PHÁ</h3><Link to="/products?sort=newest">Hàng mới</Link><Link to="/products">Tất cả sản phẩm</Link><Link to="/products?keyword=Chelsea">Áo đấu Chelsea</Link><Link to="/products?keyword=Giày">Giày bóng đá</Link></div><div><h3>HỖ TRỢ</h3><Link to="/orders">Theo dõi đơn hàng</Link><Link to="/profile">Tài khoản</Link><Link to="/cart">Giỏ hàng</Link><span>Thanh toán VietQR / COD</span></div><div><h3>LIÊN HỆ</h3><p>{shop.phone||'Hỗ trợ khách hàng'}</p><SocialLinks/></div></div><div className="cs-footer-copy">© {new Date().getFullYear()} SPORTSHOP · THE FOOTBALL STORE</div></footer><FloatingContact/></div>;
}

/** Chặn truy cập nếu chưa đăng nhập / không đủ quyền. */
export function RequireAuth({ role, children }) {
  const { user, loading } = useAuth();
  const loc = useLocation();
  if (loading) return <div className="container main"><Spinner /></div>;
  if (!user) return <Navigate to="/login" state={{ from: loc.pathname + loc.search }} replace />;
  if (role === 'STAFF' && user.role === 'CUSTOMER') return <Navigate to="/" replace />;
  if (role === 'ADMIN' && user.role !== 'ADMIN') return <Navigate to="/staff" replace />;
  return children;
}

export function AdminLayout() {
  const { isAdmin, user, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);

  useEffect(() => {
    setMobileMenuOpen(false);
  }, [location.pathname]);

  const links = [
    { to: '/staff', label: 'Tổng quan', icon: '▦', end: true },
    { to: '/staff/orders', label: 'Đơn hàng', icon: '▤' },
    { to: '/staff/returns', label: 'Yêu cầu trả hàng', icon: '↩' },
    { to: '/staff/payments', label: 'Thanh toán', icon: '▣' },
    { to: '/staff/products', label: 'Sản phẩm', icon: '◈' },
    { to: '/staff/categories', label: 'Danh mục', icon: '☷' },
    { to: '/staff/brands', label: 'Thương hiệu', icon: '◇' },
    { to: '/staff/inventory', label: 'Kho hàng', icon: '▥' },
    { to: '/admin/reports', label: 'Báo cáo doanh thu', icon: '▥' },
  ];
  const adminLinks = [
    { to: '/admin/coupons', label: 'Mã giảm giá', icon: '%' },
    { to: '/admin/users', label: 'Người dùng', icon: '♙' },
  ];

  const renderLink = ({ to, label, icon, end }) => (
    <NavLink
      key={to}
      to={to}
      end={end}
      className={({ isActive }) => 'cs-dash-link' + (isActive ? ' active' : '')}
    >
      <span className="cs-dash-link-icon" aria-hidden="true">{icon}</span>
      <span>{label}</span>
    </NavLink>
  );

  return (
    <div className="cs-app cs-dash-app">
      <ShopHeader />
      <div className="cs-dash-topline">
        <div className="cs-dash-topline-inner">
          <button
            type="button"
            className="cs-dash-menu-button"
            onClick={() => setMobileMenuOpen((v) => !v)}
            aria-expanded={mobileMenuOpen}
            aria-label="Mở hoặc đóng menu quản lý"
          >☰ Menu</button>
          <span className="cs-dash-topline-label">SPORTSHOP / {isAdmin ? 'QUẢN TRỊ' : 'NHÂN VIÊN'}</span>
          <Link to="/" className="cs-dash-back">← Về cửa hàng</Link>
        </div>
      </div>

      <div className="cs-dash-shell">
        {mobileMenuOpen && (
          <button
            type="button"
            className="cs-dash-overlay"
            aria-label="Đóng menu quản lý"
            onClick={() => setMobileMenuOpen(false)}
          />
        )}
        <aside className={'cs-dash-sidebar' + (mobileMenuOpen ? ' is-open' : '')}>
          <div className="cs-dash-brand">
            <div className="cs-dash-brand-mark">S</div>
            <div>
              <strong>SPORTSHOP</strong>
              <small>{isAdmin ? 'ADMIN DASHBOARD' : 'STAFF DASHBOARD'}</small>
            </div>
          </div>
          <div className="cs-dash-profile">
            <div className="cs-dash-avatar">{(user?.fullName || 'S').charAt(0).toUpperCase()}</div>
            <div className="cs-dash-profile-info">
              <strong>{user?.fullName || 'Tài khoản'}</strong>
              <small>{isAdmin ? 'Quản trị viên' : 'Nhân viên'}</small>
            </div>
          </div>
          <nav className="cs-dash-nav" aria-label="Điều hướng quản lý">
            <div className="cs-dash-nav-heading">QUẢN LÝ CỬA HÀNG</div>
            {links.map(renderLink)}
            {isAdmin && (
              <>
                <div className="cs-dash-nav-heading cs-dash-nav-heading-spaced">QUẢN TRỊ HỆ THỐNG</div>
                {adminLinks.map(renderLink)}
              </>
            )}
          </nav>
          <div className="cs-dash-sidebar-bottom">
            <Link to="/profile" className="cs-dash-link"><span className="cs-dash-link-icon">♙</span> Tài khoản</Link>
            <button type="button" className="cs-dash-logout" onClick={() => { logout(); navigate('/'); }}>
              Đăng xuất
            </button>
          </div>
        </aside>
        <main className="cs-dash-main">
          <div className="cs-dash-page-heading">
            <div>
              <span className="cs-dash-eyebrow">SPORTSHOP MANAGEMENT</span>
              <h1>{isAdmin ? 'Trung tâm quản trị' : 'Khu vực nhân viên'}</h1>
              <p>Quản lý cửa hàng với giao diện đồng bộ cùng SportShop.</p>
            </div>
            <span className="cs-dash-role">{isAdmin ? 'ADMIN' : 'STAFF'}</span>
          </div>
          <section className="adminmain cs-dash-content"><Outlet /></section>
        </main>
      </div>
      <style>{`
        .cs-dash-app { min-height: 100vh; background: #f4f7fb; color: #15243a; }
        .cs-dash-topline { background: #034694; color: white; }
        .cs-dash-topline-inner { max-width: 1500px; margin: auto; padding: 12px 24px; display: flex; align-items: center; justify-content: space-between; gap: 16px; }
        .cs-dash-topline-label { font-size: 12px; font-weight: 800; letter-spacing: .13em; }
        .cs-dash-back { color: white; font-size: 13px; text-decoration: none; font-weight: 700; }
        .cs-dash-back:hover { text-decoration: underline; }
        .cs-dash-menu-button { display: none; border: 1px solid #ffffff55; background: transparent; color: white; border-radius: 8px; padding: 8px 12px; cursor: pointer; }
        .cs-dash-shell { max-width: 1500px; margin: 0 auto; padding: 26px 24px 48px; display: grid; grid-template-columns: 260px minmax(0, 1fr); gap: 24px; align-items: start; }
        .cs-dash-sidebar { background: white; border: 1px solid #e1e8f2; border-radius: 16px; overflow: hidden; box-shadow: 0 8px 30px #0d32610a; }
        .cs-dash-brand { background: #034694; color: white; display: flex; align-items: center; gap: 12px; padding: 22px 18px; }
        .cs-dash-brand-mark { background: white; color: #034694; width: 40px; height: 40px; border-radius: 10px; display: grid; place-items: center; font-size: 24px; font-weight: 900; }
        .cs-dash-brand strong, .cs-dash-brand small { display: block; }
        .cs-dash-brand strong { font-size: 17px; letter-spacing: .08em; }
        .cs-dash-brand small { font-size: 10px; opacity: .8; margin-top: 3px; }
        .cs-dash-profile { display: flex; align-items: center; gap: 10px; margin: 18px 14px 8px; padding: 12px; background: #f3f7fd; border-radius: 10px; }
        .cs-dash-avatar { width: 36px; height: 36px; flex-shrink: 0; border-radius: 50%; background: #034694; color: white; display: grid; place-items: center; font-weight: 800; }
        .cs-dash-profile-info { min-width: 0; }
        .cs-dash-profile-info strong { display: block; font-size: 13px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
        .cs-dash-profile-info small { color: #68788c; font-size: 11px; }
        .cs-dash-nav { padding: 8px 12px 16px; }
        .cs-dash-nav-heading { padding: 13px 10px 8px; font-size: 10px; color: #7a8aa0; font-weight: 800; letter-spacing: .12em; }
        .cs-dash-nav-heading-spaced { border-top: 1px solid #e7ecf4; margin-top: 12px; padding-top: 22px; }
        .cs-dash-link { display: flex; align-items: center; gap: 12px; color: #34455d; font-size: 13px; font-weight: 600; text-decoration: none; padding: 12px 11px; border-radius: 9px; margin: 2px 0; transition: background .15s, color .15s; }
        .cs-dash-link:hover { background: #eef4fd; color: #034694; }
        .cs-dash-link.active { background: #034694; color: white; }
        .cs-dash-link-icon { width: 22px; text-align: center; font-size: 17px; flex-shrink: 0; }
        .cs-dash-sidebar-bottom { border-top: 1px solid #e7ecf4; padding: 12px; }
        .cs-dash-logout { width: 100%; border: 1px solid #e1e8f2; border-radius: 9px; background: white; color: #ad2940; text-align: left; padding: 11px 13px; cursor: pointer; font-weight: 700; }
        .cs-dash-logout:hover { background: #fff1f3; }
        .cs-dash-main { min-width: 0; }
        .cs-dash-page-heading { display: flex; align-items: center; justify-content: space-between; gap: 12px; margin-bottom: 20px; padding: 24px; background: white; border: 1px solid #e1e8f2; border-radius: 16px; }
        .cs-dash-eyebrow { color: #034694; font-size: 10px; font-weight: 800; letter-spacing: .16em; }
        .cs-dash-page-heading h1 { font-size: clamp(21px, 2.4vw, 29px); margin: 6px 0; color: #112d54; }
        .cs-dash-page-heading p { font-size: 13px; margin: 0; color: #6b7a90; }
        .cs-dash-role { background: #e8f1fc; color: #034694; border-radius: 20px; font-size: 11px; padding: 8px 12px; font-weight: 800; }
        .cs-dash-content { min-width: 0; width: 100%; background: transparent; padding: 0; margin: 0; }
        .cs-dash-content > * { max-width: 100%; }
        .cs-dash-content table { width: 100%; }
        .cs-dash-content .btn { background: #034694; border-color: #034694; color: white; }
        .cs-dash-content .btn:hover { background: #02346e; border-color: #02346e; }
        .cs-dash-overlay { display: none; }
        @media (max-width: 900px) {
          .cs-dash-shell { display: block; padding: 18px 14px 32px; }
          .cs-dash-topline-inner { padding: 10px 14px; }
          .cs-dash-menu-button { display: block; }
          .cs-dash-topline-label { font-size: 10px; }
          .cs-dash-sidebar { display: none; position: fixed; top: 0; left: 0; bottom: 0; width: min(300px, 85vw); overflow-y: auto; z-index: 1002; border-radius: 0; }
          .cs-dash-sidebar.is-open { display: block; }
          .cs-dash-overlay { display: block; position: fixed; inset: 0; background: #06152a99; border: 0; z-index: 1001; }
          .cs-dash-page-heading { padding: 18px; }
          .cs-dash-page-heading p { font-size: 12px; }
          .cs-dash-content { overflow-x: auto; }
        }
      `}</style>
    </div>
  );
}
