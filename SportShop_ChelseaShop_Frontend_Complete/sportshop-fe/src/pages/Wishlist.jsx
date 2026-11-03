import { useState } from 'react';
import { api } from '../api';
import { Empty, Pagination, ProductCard, Spinner, useFetch } from '../components/ui';
import { useToast } from '../state';

export default function Wishlist() {
  const [page, setPage] = useState(0);
  const toast = useToast();
  const { data, loading, reload } = useFetch(() => api.get('/api/wishlist', { page, size: 12 }), [page]);
  const remove = async (p) => {
    try { await api.del('/api/wishlist/' + p.id); toast.ok('Đã bỏ khỏi yêu thích'); reload(); } catch (e) { toast.err(e); }
  };
  return (
    <>
      <h1>Sản phẩm yêu thích</h1>
      {loading ? <Spinner /> : data.content.length === 0 ? <Empty>Bạn chưa yêu thích sản phẩm nào.</Empty> : (
        <div className="grid">{data.content.map((p) => <ProductCard key={p.id} p={p} onWish={remove} wished />)}</div>
      )}
      <Pagination page={page} totalPages={data?.totalPages} onChange={setPage} />
    </>
  );
}
