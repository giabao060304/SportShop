import { useState } from 'react';
import { api, imgUrl } from '../../api';
import { Field, Modal, Spinner, useFetch } from '../../components/ui';
import { useToast } from '../../state';

export default function StaffBrands() {
  const toast = useToast();
  const { data, loading, reload } = useFetch(() => api.get('/api/brands'), []);
  const [edit, setEdit] = useState(null);

  const del = async (b) => {
    if (!window.confirm(`Xóa thương hiệu “${b.name}”?`)) return;
    try { await api.del('/api/staff/brands/' + b.id); toast.ok('Đã xóa'); reload(); } catch (e) { toast.err(e); }
  };
  const submit = async (e) => {
    e.preventDefault();
    const body = { name: edit.name, logoUrl: edit.logoUrl || null };
    try {
      edit.id ? await api.put('/api/staff/brands/' + edit.id, body) : await api.post('/api/staff/brands', body);
      toast.ok('Đã lưu'); setEdit(null); reload();
    } catch (er) { toast.err(er); }
  };

  return (
    <>
      <div className="between"><h1>Thương hiệu</h1><button className="btn" onClick={() => setEdit({ name: '', logoUrl: '' })}>+ Thêm thương hiệu</button></div>
      {loading ? <Spinner /> : (
        <div className="card nopad">
          {data.length === 0 && <p className="muted pad">Chưa có thương hiệu.</p>}
          {data.map((b) => (
            <div className="lrow" key={b.id}>
              <span className="row">{b.logoUrl && <img className="thumb sm" src={imgUrl(b.logoUrl)} alt="" />}{b.name}</span>
              <span className="row">
                <button className="link" onClick={() => setEdit({ ...b, logoUrl: b.logoUrl || '' })}>Sửa</button>
                <button className="link danger" onClick={() => del(b)}>Xóa</button>
              </span>
            </div>
          ))}
        </div>
      )}
      {edit && (
        <Modal title={edit.id ? 'Sửa thương hiệu' : 'Thêm thương hiệu'} onClose={() => setEdit(null)}>
          <form className="form" onSubmit={submit}>
            <Field label="Tên thương hiệu"><input value={edit.name} onChange={(e) => setEdit({ ...edit, name: e.target.value })} required autoFocus /></Field>
            <Field label="Logo (đường dẫn ảnh)"><input value={edit.logoUrl} onChange={(e) => setEdit({ ...edit, logoUrl: e.target.value })} placeholder="https://…" /></Field>
            <button className="btn">Lưu</button>
          </form>
        </Modal>
      )}
    </>
  );
}
