import { useState } from 'react';
import { Link } from 'react-router-dom';
import { api, imgUrl } from '../../api';
import { Empty, Pagination, Spinner, useFetch } from '../../components/ui';
import { useToast } from '../../state';
import { money } from '../../utils';

export default function StaffProducts() {
  const toast = useToast();
  const [kw, setKw] = useState('');
  const [q, setQ] = useState('');
  const [page, setPage] = useState(0);
  const { data, loading, reload } = useFetch(() => api.get('/api/staff/products', { keyword: q, page, limit: 15 }), [q, page]);

  const toggle = async (p) => {
    try { await api.put(`/api/staff/products/${p.id}/active`, { active: !p.active }); toast.ok(p.active ? 'Đã ẩn sản phẩm' : 'Đã hiện sản phẩm'); reload(); }
    catch (e) { toast.err(e); }
  };

  return (
    <>
      <div className="between"><h1>Sản phẩm</h1><Link className="btn" to="/staff/products/new">+ Thêm sản phẩm</Link></div>
      <form className="toolbar" onSubmit={(e) => { e.preventDefault(); setQ(kw); setPage(0); }}>
        <input placeholder="Tìm theo tên…" value={kw} onChange={(e) => setKw(e.target.value)} />
        <button className="btn">Tìm</button>
      </form>
      {loading ? <Spinner /> : data.content.length === 0 ? <Empty>Không có sản phẩm.</Empty> : (
        <table className="table">
          <thead><tr><th /><th>Tên</th><th>Thương hiệu</th><th className="r">Giá</th><th>Kho</th><th>Hiển thị</th><th /></tr></thead>
          <tbody>{data.content.map((p) => (
            <tr key={p.id}>
              <td><img className="thumb" src={imgUrl(p.mainImageUrl)} alt="" /></td>
              <td><Link to={'/staff/products/' + p.id}><b>{p.name}</b></Link></td>
              <td>{p.brandName || '—'}</td>
              <td className="r">{money(p.price)}</td>
              <td>{p.inStock ? <span className="badge green">Còn hàng</span> : <span className="badge red">Hết hàng</span>}</td>
              <td><label className="switch"><input type="checkbox" checked={p.active} onChange={() => toggle(p)} /><i /></label></td>
              <td><Link to={'/staff/products/' + p.id}>Sửa</Link></td>
            </tr>
          ))}</tbody>
        </table>
      )}
      <Pagination page={page} totalPages={data?.totalPages} onChange={setPage} />
    </>
  );
}
