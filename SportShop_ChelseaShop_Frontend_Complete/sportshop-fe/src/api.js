const BASE = import.meta.env.VITE_API_URL || '';

export const imgUrl = (u) => (!u ? '/placeholder.svg' : u.startsWith('http') ? u : BASE + u);

let token = null;
try { token = localStorage.getItem('token'); } catch { /* ignore */ }

export function setToken(t) {
  token = t;
  try { t ? localStorage.setItem('token', t) : localStorage.removeItem('token'); } catch { /* ignore */ }
}
export const getToken = () => token;

export class ApiError extends Error {
  constructor(status, message, errors) {
    super(message);
    this.status = status;
    this.errors = errors || null; // {field: message}
  }
  /** Gộp lỗi từng trường thành 1 câu để hiển thị. */
  get full() {
    if (this.errors && Object.keys(this.errors).length) return Object.values(this.errors).join(' • ');
    return this.message;
  }
}

function qs(params) {
  const p = new URLSearchParams();
  Object.entries(params || {}).forEach(([k, v]) => {
    if (v !== undefined && v !== null && v !== '') p.append(k, v);
  });
  const s = p.toString();
  return s ? '?' + s : '';
}

async function request(method, url, { body, params, form } = {}) {
  const headers = {};
  if (token) headers.Authorization = 'Bearer ' + token;
  let payload;
  if (form) payload = form;
  else if (body !== undefined) {
    headers['Content-Type'] = 'application/json';
    payload = JSON.stringify(body);
  }
  let res;
  try {
    res = await fetch(BASE + url + qs(params), { method, headers, body: payload });
  } catch {
    throw new ApiError(0, 'Không kết nối được máy chủ. Hãy kiểm tra backend đã chạy chưa.');
  }
  if (res.status === 204) return null;
  const text = await res.text();
  let data = null;
  try { data = text ? JSON.parse(text) : null; } catch { data = text; }
  if (!res.ok) {
    if (res.status === 401 && token) {
      setToken(null);
      window.dispatchEvent(new Event('auth:expired'));
    }
    throw new ApiError(res.status, (data && data.message) || 'Có lỗi xảy ra (' + res.status + ')', data && data.errors);
  }
  return data;
}

export const api = {
  get: (url, params) => request('GET', url, { params }),
  post: (url, body) => request('POST', url, { body }),
  put: (url, body) => request('PUT', url, { body }),
  del: (url) => request('DELETE', url),
  upload: (url, form, method = 'POST') => request(method, url, { form }),
};
