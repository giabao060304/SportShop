import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { api, imgUrl } from '../../api';
import { Field, Spinner, useFetch } from '../../components/ui';
import { useToast } from '../../state';
import { GENDERS, flattenCategories, discountPercent } from '../../utils';

const BLANK = { name: '', description: '', categoryId: '', brandId: '', gender: 'UNISEX', sportType: '', price: '', originalPrice: '', newArrival: false };

export default function StaffProductForm() {
  const { id } = useParams();
  const isNew = !id;
  const nav = useNavigate();
  const toast = useToast();
  const cats = useFetch(() => api.get('/api/categories'), []);
  const brands = useFetch(() => api.get('/api/brands'), []);
  const prod = useFetch(() => (isNew ? Promise.resolve(null) : api.get('/api/staff/products/' + id)), [id]);

  const [f, setF] = useState(BLANK);
  const [variants, setVariants] = useState([{ sku: '', size: '', color: '' }]);
  const [pics, setPics] = useState([]);   // [{file, url}] ảnh chọn khi thêm mới
  const [mainIdx, setMainIdx] = useState(0);
  const [errs, setErrs] = useState({});
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    const p = prod.data;
    if (p) setF({ name: p.name, description: p.description || '', categoryId: p.categoryId, brandId: p.brandId || '', gender: p.gender, sportType: p.sportType || '', price: p.price, originalPrice: p.originalPrice ?? '', newArrival: Boolean(p.newArrival) });
  }, [prod.data]);

  const set = (k) => (e) => setF((x) => ({ ...x, [k]: e.target.value }));
  const body = () => ({
    name: f.name, description: f.description || null, categoryId: Number(f.categoryId),
    brandId: f.brandId ? Number(f.brandId) : null, gender: f.gender, sportType: f.sportType || null, price: Number(f.price), originalPrice: f.originalPrice ? Number(f.originalPrice) : null, newArrival: Boolean(f.newArrival),
  });

  const pickPics = (e) => {
    const files = Array.from(e.target.files || []);
    e.target.value = '';
    setPics((old) => [...old, ...files.map((file) => ({ file, url: URL.createObjectURL(file) }))].slice(0, 10));
  };
  const removePic = (i) => {
    setPics((old) => old.filter((_, k) => k !== i));
    setMainIdx((m) => (i === m ? 0 : i < m ? m - 1 : m));
  };

  const submit = async (e) => {
    e.preventDefault(); setBusy(true); setErrs({});
    try {
      if (isNew) {
        const vs = variants.filter((v) => v.sku || v.size || v.color);
        const p = await api.post('/api/staff/products', { ...body(), variants: vs });
        // tải ảnh ngay sau khi tạo; ảnh chính tải trước
        const order = pics.map((x, i) => ({ ...x, main: i === mainIdx })).sort((a, b) => Number(b.main) - Number(a.main));
        let fail = 0;
        for (const pic of order) {
          const fd = new FormData();
          fd.append('file', pic.file);
          fd.append('main', String(pic.main));
          try { await api.upload(`/api/staff/products/${p.id}/images`, fd); } catch { fail++; }
        }
        if (fail) toast.err({ message: `Đã tạo sản phẩm nhưng ${fail} ảnh tải lên lỗi. Hãy thêm lại ở trang này.` });
        else toast.ok('Đã tạo sản phẩm' + (pics.length ? ` kèm ${pics.length} ảnh` : '') + '. Hãy nhập kho ở mục Kho hàng.');
        nav('/staff/products/' + p.id, { replace: true });
      } else {
        await api.put('/api/staff/products/' + id, body());
        toast.ok('Đã lưu thay đổi'); prod.reload();
      }
    } catch (er) { setErrs(er.errors || {}); toast.err(er); } finally { setBusy(false); }
  };

  if (!isNew && prod.loading) return <Spinner />;
  const flat = flattenCategories(cats.data);

  return (
    <>
      <div className="crumbs"><Link to="/staff/products">← Danh sách sản phẩm</Link></div>
      <h1>{isNew ? 'Thêm sản phẩm' : 'Sửa sản phẩm'}</h1>
      <form className="card form" onSubmit={submit}>
        <Field label="Tên sản phẩm" error={errs.name}><input value={f.name} onChange={set('name')} required /></Field>
        <div className="two">
          <Field label="Danh mục" error={errs.categoryId}>
            <select value={f.categoryId} onChange={set('categoryId')} required>
              <option value="">— Chọn —</option>
              {flat.map((c) => <option key={c.id} value={c.id}>{'— '.repeat(c.depth) + c.name}</option>)}
            </select>
          </Field>
          <Field label="Thương hiệu">
            <select value={f.brandId} onChange={set('brandId')}>
              <option value="">— Không —</option>
              {(brands.data || []).map((b) => <option key={b.id} value={b.id}>{b.name}</option>)}
            </select>
          </Field>
        </div>
        <div className="three">
          <Field label="Giới tính" error={errs.gender}><select value={f.gender} onChange={set('gender')}>{Object.entries(GENDERS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}</select></Field>
          <Field label="Môn thể thao"><input value={f.sportType} onChange={set('sportType')} /></Field>
          <Field label="Giá (VNĐ)" error={errs.price}><input type="number" min="0" step="1" value={f.price} onChange={set('price')} required /></Field>
        </div>
                <Field label="Giá gốc (VNĐ) — để trống nếu không giảm giá" error={errs.originalPrice}
          hint={discountPercent(f.originalPrice, f.price) ? `Khách sẽ thấy giảm ${discountPercent(f.originalPrice, f.price)}%` : 'Phải lớn hơn giá bán thì mới hiện giảm giá'}>
          <input type="number" min="0" step="1" value={f.originalPrice} onChange={set('originalPrice')} />
        </Field>
        <label className="new-arrival-option" style={{ display: 'flex', alignItems: 'center', gap: 12, padding: '16px 18px', margin: '16px 0', border: '1px solid #c8d9f2', borderRadius: 14, background: '#f2f7ff', cursor: 'pointer' }}>
          <input type="checkbox" checked={Boolean(f.newArrival)} onChange={(e) => setF((old) => ({ ...old, newArrival: e.target.checked }))} style={{ width: 20, height: 20, accentColor: '#034694', flexShrink: 0 }} />
          <span style={{ display: 'grid', gap: 3 }}>
            <strong style={{ color: '#034694' }}>Đánh dấu HÀNG MỚI VỀ <span style={{ background: '#034694', color: 'white', fontSize: 11, padding: '3px 8px', borderRadius: 5 }}>NEW</span></strong>
            <small style={{ color: '#52647e' }}>Hiển thị nhãn NEW trên sản phẩm và đưa vào mục Hàng mới về ở trang chủ.</small>
          </span>
        </label>
        <Field label="Mô tả"><textarea rows={4} value={f.description} onChange={set('description')} /></Field>

        {isNew && (
          <>
            <h3>Hình ảnh sản phẩm</h3>
            <p className="muted small">Chọn nhiều ảnh một lần (tối đa 10). Bấm “Ảnh chính” để chọn ảnh hiển thị đầu tiên.</p>
            <div className="imgrow big">
              {pics.map((x, i) => (
                <div key={x.url} className={'imgbox' + (i === mainIdx ? ' main' : '')}>
                  <img src={x.url} alt="" />
                  {i === mainIdx ? <span className="tag">Ảnh chính</span> : <button type="button" className="link" onClick={() => setMainIdx(i)}>Ảnh chính</button>}
                  <button type="button" className="link danger" onClick={() => removePic(i)}>Xóa</button>
                </div>
              ))}
              {pics.length < 10 && (
                <label className="addpic">+ Thêm ảnh<input type="file" accept="image/*" multiple hidden onChange={pickPics} /></label>
              )}
            </div>

            <h3>Phiên bản (size / màu)</h3>
            {variants.map((v, i) => (
              <div className="three vrow" key={i}>
                <input placeholder="SKU" value={v.sku} onChange={(e) => setVariants(variants.map((x, j) => j === i ? { ...x, sku: e.target.value } : x))} />
                <input placeholder="Size" value={v.size} onChange={(e) => setVariants(variants.map((x, j) => j === i ? { ...x, size: e.target.value } : x))} />
                <input placeholder="Màu" value={v.color} onChange={(e) => setVariants(variants.map((x, j) => j === i ? { ...x, color: e.target.value } : x))} />
                {variants.length > 1 && <button type="button" className="link danger" onClick={() => setVariants(variants.filter((_, j) => j !== i))}>Xóa</button>}
              </div>
            ))}
            <button type="button" className="link" onClick={() => setVariants([...variants, { sku: '', size: '', color: '' }])}>+ Thêm phiên bản</button>
            {errs.variants && <small className="err">{errs.variants}</small>}
          </>
        )}
        <div><button className="btn" disabled={busy}>{busy ? 'Đang lưu…' : isNew ? 'Tạo sản phẩm' : 'Lưu thay đổi'}</button></div>
      </form>

      {!isNew && prod.data && (
        <>
          <Variants product={prod.data} reload={prod.reload} />
          <Images product={prod.data} reload={prod.reload} />
        </>
      )}
    </>
  );
}

function Variants({ product, reload }) {
  const toast = useToast();
  const [nv, setNv] = useState({ sku: '', size: '', color: '', price: '' });
  const add = async (e) => {
    e.preventDefault();
    try {
      await api.post(`/api/staff/products/${product.id}/variants`, { sku: nv.sku, size: nv.size, color: nv.color, price: nv.price ? Number(nv.price) : null });
      toast.ok('Đã thêm phiên bản'); setNv({ sku: '', size: '', color: '', price: '' }); reload();
    } catch (er) { toast.err(er); }
  };
  return (
    <div className="card">
      <h3>Phiên bản & tồn kho</h3>
      <p className="muted small">Giá riêng để trống = dùng giá sản phẩm. Nhập/điều chỉnh tồn kho ở mục “Kho hàng”.</p>
      <table className="table">
        <thead><tr><th>SKU</th><th>Size</th><th>Màu</th><th>Giá riêng</th><th className="r">Tồn</th><th>Bán</th><th /></tr></thead>
        <tbody>{product.variants.map((v) => <VariantRow key={v.id} v={v} reload={reload} />)}</tbody>
      </table>
      <form className="vadd" onSubmit={add}>
        <input placeholder="SKU" value={nv.sku} onChange={(e) => setNv({ ...nv, sku: e.target.value })} required />
        <input placeholder="Size" value={nv.size} onChange={(e) => setNv({ ...nv, size: e.target.value })} required />
        <input placeholder="Màu" value={nv.color} onChange={(e) => setNv({ ...nv, color: e.target.value })} required />
        <input type="number" min="0" placeholder="Giá riêng" value={nv.price} onChange={(e) => setNv({ ...nv, price: e.target.value })} />
        <button className="btn sm">+ Thêm</button>
      </form>
    </div>
  );
}

function VariantRow({ v, reload }) {
  const toast = useToast();
  const [f, setF] = useState({ sku: v.sku, size: v.size, color: v.color, active: v.active, price: v.price ?? '' });
  const dirty = f.sku !== v.sku || f.size !== v.size || f.color !== v.color || f.active !== v.active || String(f.price) !== String(v.price ?? '');
  const save = async () => {
    try {
      await api.put('/api/staff/variants/' + v.id, { sku: f.sku, size: f.size, color: f.color, active: f.active, price: f.price === '' ? null : Number(f.price) });
      toast.ok('Đã lưu phiên bản'); reload();
    } catch (er) { toast.err(er); }
  };
  return (
    <tr>
      <td><input value={f.sku} onChange={(e) => setF({ ...f, sku: e.target.value })} /></td>
      <td><input className="w60" value={f.size} onChange={(e) => setF({ ...f, size: e.target.value })} /></td>
      <td><input value={f.color} onChange={(e) => setF({ ...f, color: e.target.value })} /></td>
      <td><input type="number" min="0" className="w100" value={f.price} onChange={(e) => setF({ ...f, price: e.target.value })} /></td>
      <td className="r"><b>{v.stockQuantity}</b></td>
      <td><label className="switch"><input type="checkbox" checked={f.active} onChange={(e) => setF({ ...f, active: e.target.checked })} /><i /></label></td>
      <td>{dirty && <button className="btn sm" onClick={save}>Lưu</button>}</td>
    </tr>
  );
}

function Images({ product, reload }) {
  const toast = useToast();
  const [busy, setBusy] = useState(false);
  const upload = async (e) => {
    const files = Array.from(e.target.files || []);
    e.target.value = '';
    if (!files.length) return;
    setBusy(true);
    try {
      for (let i = 0; i < files.length; i++) {
        const fd = new FormData();
        fd.append('file', files[i]);
        fd.append('main', String(product.images.length === 0 && i === 0));
        await api.upload(`/api/staff/products/${product.id}/images`, fd);
      }
      toast.ok('Đã tải ảnh lên'); reload();
    } catch (er) { toast.err(er); } finally { setBusy(false); }
  };
  const setMain = async (im) => { try { await api.put(`/api/staff/products/${product.id}/images/${im.id}/main`); reload(); } catch (e) { toast.err(e); } };
  const del = async (im) => {
    if (!window.confirm('Xóa ảnh này?')) return;
    try { await api.del(`/api/staff/products/${product.id}/images/${im.id}`); reload(); } catch (e) { toast.err(e); }
  };
  return (
    <div className="card">
      <h3>Hình ảnh ({product.images.length})</h3>
      <div className="imgrow big">
        {product.images.map((im) => (
          <div key={im.id} className={'imgbox' + (im.main ? ' main' : '')}>
            <img src={imgUrl(im.url)} alt="" />
            {im.main ? <span className="tag">Ảnh chính</span> : <button className="link" onClick={() => setMain(im)}>Đặt ảnh chính</button>}
            <button className="link danger" onClick={() => del(im)}>Xóa</button>
          </div>
        ))}
      </div>
      <input type="file" accept="image/*" multiple disabled={busy} onChange={upload} />
    </div>
  );
}