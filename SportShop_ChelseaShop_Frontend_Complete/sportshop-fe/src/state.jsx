import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { api, setToken, getToken } from './api';

/* ---------------- Toast ---------------- */
const ToastCtx = createContext(null);
export const useToast = () => useContext(ToastCtx);

export function ToastProvider({ children }) {
  const [items, setItems] = useState([]);
  const push = useCallback((message, type = 'ok') => {
    const id = Math.random().toString(36).slice(2);
    setItems((l) => [...l, { id, message, type }]);
    setTimeout(() => setItems((l) => l.filter((x) => x.id !== id)), 3800);
  }, []);
  const value = useMemo(
    () => ({ ok: (m) => push(m, 'ok'), err: (e) => push(e?.full || e?.message || String(e), 'err') }),
    [push],
  );
  return (
    <ToastCtx.Provider value={value}>
      {children}
      <div className="toasts">
        {items.map((t) => (
          <div key={t.id} className={'toast ' + t.type}>{t.message}</div>
        ))}
      </div>
    </ToastCtx.Provider>
  );
}

/* ---------------- Auth ---------------- */
const AuthCtx = createContext(null);
export const useAuth = () => useContext(AuthCtx);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(!!getToken());

  useEffect(() => {
    if (!getToken()) return;
    api.get('/api/users/me').then(setUser).catch(() => setToken(null)).finally(() => setLoading(false));
  }, []);

  useEffect(() => {
    const h = () => setUser(null);
    window.addEventListener('auth:expired', h);
    return () => window.removeEventListener('auth:expired', h);
  }, []);

  const accept = (res) => { setToken(res.token); setUser(res.user); return res.user; };
  const value = useMemo(() => ({
    user, loading,
    isStaff: user && (user.role === 'STAFF' || user.role === 'ADMIN'),
    isAdmin: user && user.role === 'ADMIN',
    login: async (email, password) => accept(await api.post('/api/auth/login', { email, password })),
    register: async (data) => accept(await api.post('/api/auth/register', data)),
    google: async (idToken) => accept(await api.post('/api/auth/google', { idToken })),
    logout: () => { setToken(null); setUser(null); },
    setUser,
  }), [user, loading]);
  return <AuthCtx.Provider value={value}>{children}</AuthCtx.Provider>;
}

/* ---------------- Cart ---------------- */
const CartCtx = createContext(null);
export const useCart = () => useContext(CartCtx);

export function CartProvider({ children }) {
  const { user } = useAuth();
  const [cart, setCart] = useState(null);

  const refresh = useCallback(async () => {
    if (!getToken()) { setCart(null); return null; }
    try { const c = await api.get('/api/cart'); setCart(c); return c; } catch { return null; }
  }, []);

  useEffect(() => { user ? refresh() : setCart(null); }, [user, refresh]);

  const value = useMemo(() => ({
    cart,
    count: cart?.totalQuantity || 0,
    refresh,
    add: async (variantId, quantity, printing = {}) => setCart(await api.post('/api/cart/items', { variantId, quantity, ...printing })),
    update: async (itemId, quantity) => setCart(await api.put('/api/cart/items/' + itemId, { quantity })),
    remove: async (itemId) => setCart(await api.del('/api/cart/items/' + itemId)),
    clear: async () => { await api.del('/api/cart'); setCart(null); await refresh(); },
  }), [cart, refresh]);
  return <CartCtx.Provider value={value}>{children}</CartCtx.Provider>;
}

/* ---------------- Shop info ---------------- */
const ShopCtx = createContext({});
export const useShop = () => useContext(ShopCtx);
export function ShopProvider({ children }) {
  const [info, setInfo] = useState({ name: 'SportShop', phone: '', shippingFee: 0, freeShipThreshold: 0 });
  useEffect(() => { api.get('/api/shop-info').then(setInfo).catch(() => {}); }, []);
  return <ShopCtx.Provider value={info}>{children}</ShopCtx.Provider>;
}
