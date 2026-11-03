import { useEffect, useRef, useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { api } from '../api';
import { Field } from '../components/ui';
import { useAuth, useToast } from '../state';

const GOOGLE_ID = import.meta.env.VITE_GOOGLE_CLIENT_ID;

const GLOGO = (
  <svg viewBox="0 0 48 48"><path fill="#FFC107" d="M43.6 20.1H42V20H24v8h11.3C33.7 32.7 29.2 36 24 36c-6.6 0-12-5.4-12-12s5.4-12 12-12c3.1 0 5.8 1.2 8 3l5.7-5.7C34 6.1 29.3 4 24 4 13 4 4 13 4 24s9 20 20 20 20-9 20-20c0-1.3-.1-2.7-.4-3.9z"/><path fill="#FF3D00" d="M6.3 14.7l6.6 4.8C14.7 15.1 19 12 24 12c3.1 0 5.8 1.2 8 3l5.7-5.7C34 6.1 29.3 4 24 4 16.3 4 9.7 8.3 6.3 14.7z"/><path fill="#4CAF50" d="M24 44c5.2 0 9.9-2 13.4-5.2l-6.2-5.2C29.2 35.1 26.7 36 24 36c-5.2 0-9.6-3.3-11.3-8l-6.5 5C9.5 39.6 16.2 44 24 44z"/><path fill="#1976D2" d="M43.6 20.1H42V20H24v8h11.3c-.8 2.2-2.2 4.2-4.1 5.6l6.2 5.2C37 39.2 44 34 44 24c0-1.3-.1-2.7-.4-3.9z"/></svg>
);

function GoogleButton({ onDone, label }) {
  const ref = useRef();
  const { google } = useAuth();
  const toast = useToast();
  useEffect(() => {
    if (!GOOGLE_ID) return;
    const init = () => {
      if (!window.google || !ref.current) return;
      window.google.accounts.id.initialize({
        client_id: GOOGLE_ID,
        callback: async (resp) => { try { await google(resp.credential); onDone(); } catch (e) { toast.err(e); } },
      });
      window.google.accounts.id.renderButton(ref.current, { theme: 'outline', size: 'large', width: 340, shape: 'pill', text: label === 'register' ? 'signup_with' : 'signin_with' });
    };
    if (window.google) return init();
    const s = document.createElement('script');
    s.src = 'https://accounts.google.com/gsi/client';
    s.async = true; s.onload = init;
    document.head.appendChild(s);
    // eslint-disable-next-line
  }, []);
  return (
    <>
      <div className="or"><span>hoặc</span></div>
      {GOOGLE_ID ? <div ref={ref} className="gbtn" /> : (
        <button type="button" className="gfake"
          onClick={() => toast.err({ message: 'Chưa cấu hình Google: tạo file .env.local với VITE_GOOGLE_CLIENT_ID=<client id> rồi chạy lại npm run dev' })}>
          {GLOGO} {label === 'register' ? 'Đăng ký bằng Google' : 'Đăng nhập bằng Google'}
        </button>
      )}
    </>
  );
}

function AuthShell({ tab, children }) {
  return (
    <div className="authwrap">
      <div className="authside">
        <h2>Chào mừng<br />đến với shop</h2>
        <ul><li>Theo dõi đơn hàng dễ dàng</li><li>Lưu sản phẩm yêu thích</li><li>Nhận ưu đãi và mã giảm giá</li><li>Đổi trả trong 7 ngày</li></ul>
      </div>
      <div className="authbox">
        <div className="authtabs">
          <Link to="/login" className={tab === 'login' ? 'on' : ''}>Đăng nhập</Link>
          <Link to="/register" className={tab === 'register' ? 'on' : ''}>Đăng ký</Link>
        </div>
        {children}
      </div>
    </div>
  );
}

function useAfterLogin() {
  const nav = useNavigate();
  const loc = useLocation();
  return (u) => nav(loc.state?.from || (u && u.role !== 'CUSTOMER' ? '/staff' : '/'), { replace: true });
}

export function Login() {
  const { login } = useAuth();
  const toast = useToast();
  const after = useAfterLogin();
  const [f, setF] = useState({ email: '', password: '' });
  const [busy, setBusy] = useState(false);
  const submit = async (e) => {
    e.preventDefault(); setBusy(true);
    try { after(await login(f.email, f.password)); } catch (er) { toast.err(er); } finally { setBusy(false); }
  };
  return (
    <AuthShell tab="login">
      <form className="form" onSubmit={submit}>
        <Field label="Email"><input type="email" value={f.email} onChange={(e) => setF({ ...f, email: e.target.value })} required autoFocus /></Field>
        <Field label="Mật khẩu"><input type="password" value={f.password} onChange={(e) => setF({ ...f, password: e.target.value })} required /></Field>
        <button className="btn block lg" disabled={busy}>Đăng nhập</button>
      </form>
      <GoogleButton onDone={() => after()} label="login" />
      <p className="center"><Link to="/forgot-password">Quên mật khẩu?</Link></p>
    </AuthShell>
  );
}

export function Register() {
  const { register } = useAuth();
  const toast = useToast();
  const after = useAfterLogin();
  const [f, setF] = useState({ fullName: '', email: '', phone: '', password: '' });
  const [errs, setErrs] = useState({});
  const [busy, setBusy] = useState(false);
  const set = (k) => (e) => setF({ ...f, [k]: e.target.value });
  const submit = async (e) => {
    e.preventDefault(); setBusy(true); setErrs({});
    try { after(await register({ ...f, phone: f.phone || null })); toast.ok('Đăng ký thành công'); }
    catch (er) { setErrs(er.errors || {}); toast.err(er); } finally { setBusy(false); }
  };
  return (
    <AuthShell tab="register">
      <form className="form" onSubmit={submit}>
        <Field label="Họ tên" error={errs.fullName}><input value={f.fullName} onChange={set('fullName')} required /></Field>
        <Field label="Email" error={errs.email}><input type="email" value={f.email} onChange={set('email')} required /></Field>
        <Field label="Số điện thoại (không bắt buộc)" error={errs.phone}><input value={f.phone} onChange={set('phone')} /></Field>
        <Field label="Mật khẩu (8–72 ký tự)" error={errs.password}><input type="password" value={f.password} onChange={set('password')} required /></Field>
        <button className="btn block lg" disabled={busy}>Đăng ký</button>
      </form>
      <GoogleButton onDone={() => after()} label="register" />
      <p className="center">Đã có tài khoản? <Link to="/login">Đăng nhập</Link></p>
    </AuthShell>
  );
}

export function ForgotPassword() {
  const toast = useToast();
  const nav = useNavigate();
  const [step, setStep] = useState(1);
  const [f, setF] = useState({ email: '', otp: '', newPassword: '' });
  const [busy, setBusy] = useState(false);
  const set = (k) => (e) => setF({ ...f, [k]: e.target.value });

  const send = async (e) => {
    e.preventDefault(); setBusy(true);
    try { const r = await api.post('/api/auth/forgot-password', { email: f.email }); toast.ok(r.message || 'Đã gửi mã OTP, hãy kiểm tra email'); setStep(2); }
    catch (er) { toast.err(er); } finally { setBusy(false); }
  };
  const reset = async (e) => {
    e.preventDefault(); setBusy(true);
    try { await api.post('/api/auth/reset-password', f); toast.ok('Đặt lại mật khẩu thành công'); nav('/login'); }
    catch (er) { toast.err(er); } finally { setBusy(false); }
  };
  return (
    <div className="authbox">
      <h1>Quên mật khẩu</h1>
      {step === 1 ? (
        <form className="form" onSubmit={send}>
          <Field label="Email đã đăng ký"><input type="email" value={f.email} onChange={set('email')} required /></Field>
          <button className="btn block lg" disabled={busy}>Gửi mã OTP</button>
        </form>
      ) : (
        <form className="form" onSubmit={reset}>
          <p className="muted small">Mã OTP gồm 6 chữ số đã được gửi tới {f.email}.</p>
          <Field label="Mã OTP"><input value={f.otp} onChange={set('otp')} maxLength={6} inputMode="numeric" required /></Field>
          <Field label="Mật khẩu mới (8–72 ký tự)"><input type="password" value={f.newPassword} onChange={set('newPassword')} required /></Field>
          <button className="btn block lg" disabled={busy}>Đặt lại mật khẩu</button>
        </form>
      )}
      <p className="center"><Link to="/login">← Quay lại đăng nhập</Link></p>
    </div>
  );
}
