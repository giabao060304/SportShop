import { useCallback, useEffect, useState } from 'react';
import { api, getToken } from './api';
import { useAuth } from './state';

/** Danh sách id sản phẩm yêu thích của người dùng hiện tại. */
export function useWishIds() {
  const { user } = useAuth();
  const [ids, setIds] = useState(new Set());
  useEffect(() => {
    if (!user || !getToken()) { setIds(new Set()); return; }
    api.get('/api/wishlist', { page: 0, size: 200 })
      .then((r) => setIds(new Set(r.content.map((p) => p.id)))).catch(() => {});
  }, [user]);
  const toggle = useCallback(async (productId) => {
    const has = ids.has(productId);
    if (has) await api.del('/api/wishlist/' + productId); else await api.post('/api/wishlist/' + productId);
    setIds((s) => { const n = new Set(s); has ? n.delete(productId) : n.add(productId); return n; });
    return !has;
  }, [ids]);
  return { ids, toggle };
}
