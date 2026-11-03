import { useState } from 'react';
import { api } from '../../api';
import { Field, Modal, Spinner, useFetch } from '../../components/ui';
import { useToast } from '../../state';
import { flattenCategories } from '../../utils';

export default function StaffCategories() {
  const toast = useToast();
  const { data, loading, reload } = useFetch(() => api.get('/api/categories'), []);
  const [edit, setEdit] = useState(null);
  const flat = flattenCategories(data);

  const del = async (c) => {
    if (!window.confirm(`Xóa danh mục “${c.name}”?`)) return;
    try { await api.del('/api/staff/categories/' + c.id); toast.ok('Đã xóa'); reload(); } catch (e) { toast.err(e); }
  };

  return (
    <>
      <div className="between"><h1>Danh mục</h1><button className="btn" onClick={() => setEdit({ name: '', parentId: '' })}>+ Thêm danh mục</button></div>
      {loading ? <Spinner /> : (
        <div className="card nopad">
          {flat.length === 0 && <p className="muted pad">Chưa có danh mục.</p>}
          {flat.map((c) => (
            <div className="lrow" key={c.id} style={{ paddingLeft: 16 + c.depth * 24 }}>
              <span>{c.depth > 0 && '└ '}{c.name}</span>
              <span className="row">
                <button className="link" onClick={() => setEdit({ id: c.id, name: c.name, parentId: findParent(data, c.id) ?? '' })}>Sửa</button>
                <button className="link danger" onClick={() => del(c)}>Xóa</button>
              </span>
            </div>
          ))}
        </div>
      )}
      {edit && <CatForm item={edit} flat={flat} onClose={() => setEdit(null)} onSaved={() => { setEdit(null); reload(); }} />}
    </>
  );
}

function findParent(nodes, id, parent = null) {
  for (const n of nodes || []) {
    if (n.id === id) return parent;
    const r = findParent(n.children, id, n.id);
    if (r !== undefined) return r;
  }
  return undefined;
}

function CatForm({ item, flat, onClose, onSaved }) {
  const toast = useToast();
  const [f, setF] = useState(item);
  const submit = async (e) => {
    e.preventDefault();
    const body = { name: f.name, parentId: f.parentId ? Number(f.parentId) : null };
    try {
      f.id ? await api.put('/api/staff/categories/' + f.id, body) : await api.post('/api/staff/categories', body);
      toast.ok('Đã lưu'); onSaved();
    } catch (er) { toast.err(er); }
  };
  return (
    <Modal title={f.id ? 'Sửa danh mục' : 'Thêm danh mục'} onClose={onClose}>
      <form className="form" onSubmit={submit}>
        <Field label="Tên danh mục"><input value={f.name} onChange={(e) => setF({ ...f, name: e.target.value })} required autoFocus /></Field>
        <Field label="Danh mục cha">
          <select value={f.parentId} onChange={(e) => setF({ ...f, parentId: e.target.value })}>
            <option value="">— Danh mục gốc —</option>
            {flat.filter((c) => c.id !== f.id).map((c) => <option key={c.id} value={c.id}>{'— '.repeat(c.depth) + c.name}</option>)}
          </select>
        </Field>
        <button className="btn">Lưu</button>
      </form>
    </Modal>
  );
}
