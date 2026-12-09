import { useEffect, useMemo, useRef, useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import {
  ArrowLeft, ArrowRight, Lock, Eye, EyeOff, AlertCircle, Check,
  Loader2, ShieldCheck, CheckCircle2, X,
} from 'lucide-react';
import { api } from '../lib/api';
import { Logo } from '../components/Logo';

const MIN_LEN = 8;
const RULES = [
  { key: 'len',   test: (v) => v.length >= MIN_LEN, label: 'Mínimo 8 caracteres' },
  { key: 'upper', test: (v) => /[A-Z]/.test(v),    label: 'Una mayúscula' },
  { key: 'lower', test: (v) => /[a-z]/.test(v),    label: 'Una minúscula' },
  { key: 'num',   test: (v) => /\d/.test(v),       label: 'Un número' },
  { key: 'spec',  test: (v) => /[^A-Za-z0-9]/.test(v), label: 'Un carácter especial' },
];

export function ResetPasswordPage() {
  const [params] = useSearchParams();
  const token = params.get('token') || '';
  const navigate = useNavigate();

  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showPwd, setShowPwd] = useState(false);
  const [capsLock, setCapsLock] = useState(false);
  const [loading, setLoading] = useState(false);
  const [success, setSuccess] = useState(false);
  const [error, setError] = useState('');
  const [touched, setTouched] = useState(false);
  const pwdRef = useRef(null);

  useEffect(() => { pwdRef.current?.focus(); }, []);

  const ruleResults = useMemo(
    () => RULES.map((r) => ({ ...r, ok: r.test(newPassword) })),
    [newPassword]
  );
  const allRulesOk = ruleResults.every((r) => r.ok);
  const match = newPassword.length > 0 && newPassword === confirmPassword;
  const canSubmit = !!token && allRulesOk && match;

  const handleCapsLock = (e) => {
    if (typeof e.getModifierState === 'function') {
      setCapsLock(e.getModifierState('CapsLock'));
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setTouched(true);
    if (!canSubmit) return;
    setError('');
    setLoading(true);
    try {
      await api.post('/auth/reset-password', { token, newPassword, confirmPassword });
      setSuccess(true);
      setTimeout(() => navigate('/login', { replace: true }), 2500);
    } catch (err) {
      setError(err.response?.data?.message || 'No se pudo restablecer la contraseña.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="relative flex min-h-screen flex-col overflow-hidden bg-zinc-950 text-zinc-100 antialiased">
      <div aria-hidden className="pointer-events-none fixed inset-0 overflow-hidden">
        <div className="absolute -top-32 left-1/2 h-[520px] w-[720px] -translate-x-1/2 rounded-full bg-brand-500/[0.07] blur-[120px] animate-aurora" />
        <div className="absolute bottom-[-20%] right-[-10%] h-[420px] w-[520px] rounded-full bg-indigo-500/[0.05] blur-[120px] animate-aurora-slow" />
      </div>
      <div
        className="pointer-events-none fixed inset-0 opacity-[0.12]"
        style={{
          backgroundImage:
            'linear-gradient(to right, #27272a 1px, transparent 1px), linear-gradient(to bottom, #27272a 1px, transparent 1px)',
          backgroundSize: '64px 64px',
          maskImage: 'radial-gradient(ellipse 70% 60% at 50% 30%, black 30%, transparent 100%)',
          WebkitMaskImage: 'radial-gradient(ellipse 70% 60% at 50% 30%, black 30%, transparent 100%)',
        }}
        aria-hidden
      />

      <nav className="relative z-10 flex items-center justify-between px-6 py-5 sm:px-10">
        <Link
          to="/login"
          className="inline-flex items-center gap-1.5 text-[13px] text-zinc-500 transition hover:text-zinc-200"
        >
          <ArrowLeft size={14} /> Volver al inicio de sesión
        </Link>
        <Link to="/" className="inline-flex items-center">
          <Logo variant="brand" size={20} />
        </Link>
      </nav>

      <main className="relative z-10 mx-auto flex w-full max-w-sm flex-1 flex-col justify-center px-6 pb-6">
        {!token ? (
          <div className="rounded-xl border border-red-900/60 bg-red-950/40 p-6 text-center backdrop-blur">
            <div className="mx-auto mb-3 inline-flex h-11 w-11 items-center justify-center rounded-full border border-red-500/30 bg-red-500/10">
              <AlertCircle size={20} className="text-red-300" />
            </div>
            <h2 className="text-[18px] font-semibold tracking-tight text-zinc-50">
              Enlace inválido
            </h2>
            <p className="mt-2 text-[13px] text-zinc-400">
              El enlace no incluye un token válido. Solicita uno nuevo desde la pantalla de recuperación.
            </p>
            <Link
              to="/forgot-password"
              className="mt-4 inline-flex h-10 items-center justify-center gap-2 rounded-md bg-zinc-50 px-4 text-[13px] font-medium text-zinc-950 transition hover:bg-white"
            >
              Solicitar nuevo enlace
            </Link>
          </div>
        ) : success ? (
          <div className="rounded-xl border border-emerald-500/30 bg-emerald-500/5 p-7 text-center backdrop-blur">
            <div className="mx-auto mb-4 inline-flex h-12 w-12 items-center justify-center rounded-full border border-emerald-500/30 bg-emerald-500/10">
              <CheckCircle2 size={22} className="text-emerald-300" />
            </div>
            <h2 className="text-[20px] font-semibold tracking-tight text-zinc-50">
              Contraseña actualizada
            </h2>
            <p className="mt-2 text-[13.5px] leading-relaxed text-zinc-400">
              Tu contraseña se restableció correctamente. Te redirigimos al inicio de sesión…
            </p>
            <Loader2 size={18} className="mx-auto mt-4 animate-spin text-zinc-500" />
          </div>
        ) : (
          <>
            <div className="mb-6">
              <h1 className="text-[30px] font-semibold leading-[1.05] tracking-tight text-zinc-50 sm:text-[34px]">
                Nueva contraseña<span className="text-brand-400">.</span>
              </h1>
              <p className="mt-2 text-[14px] leading-relaxed text-zinc-400">
                Define una contraseña segura para tu cuenta.
              </p>
            </div>

            <form
              onSubmit={handleSubmit}
              onKeyUp={handleCapsLock}
              onKeyDown={handleCapsLock}
              className="space-y-5"
              noValidate
            >
              <div>
                <div className="mb-1.5 flex items-center justify-between">
                  <label
                    htmlFor="newPassword"
                    className="text-[11px] font-medium uppercase tracking-wider text-zinc-500"
                  >
                    Nueva contraseña
                  </label>
                  {capsLock && (
                    <span className="inline-flex items-center gap-1 rounded-full border border-amber-500/30 bg-amber-500/10 px-1.5 py-0.5 text-[10px] font-medium uppercase tracking-wider text-amber-300">
                      <AlertCircle size={10} /> Mayús
                    </span>
                  )}
                </div>
                <div className="relative">
                  <Lock
                    size={15}
                    className="pointer-events-none absolute left-3.5 top-1/2 -translate-y-1/2 text-zinc-500"
                  />
                  <input
                    id="newPassword"
                    ref={pwdRef}
                    type={showPwd ? 'text' : 'password'}
                    autoComplete="new-password"
                    required
                    value={newPassword}
                    onChange={(e) => setNewPassword(e.target.value)}
                    placeholder="••••••••"
                    className="input pl-10 pr-11"
                  />
                  <button
                    type="button"
                    onClick={() => setShowPwd((v) => !v)}
                    className="absolute inset-y-0 right-0 flex w-11 items-center justify-center text-zinc-500 transition hover:text-zinc-200"
                    aria-label={showPwd ? 'Ocultar contraseña' : 'Mostrar contraseña'}
                    tabIndex={-1}
                  >
                    {showPwd ? <EyeOff size={16} /> : <Eye size={16} />}
                  </button>
                </div>
              </div>

              <ul className="space-y-1 rounded-md border border-zinc-800/80 bg-zinc-900/40 px-3 py-2.5 backdrop-blur">
                {ruleResults.map((r) => (
                  <li
                    key={r.key}
                    className={[
                      'flex items-center gap-2 text-[12px] transition',
                      r.ok ? 'text-emerald-300' : 'text-zinc-500',
                    ].join(' ')}
                  >
                    {r.ok ? <Check size={13} /> : <X size={13} />}
                    {r.label}
                  </li>
                ))}
              </ul>

              <div>
                <label htmlFor="confirmPassword" className="label">Confirma la contraseña</label>
                <div className="relative">
                  <Lock
                    size={15}
                    className="pointer-events-none absolute left-3.5 top-1/2 -translate-y-1/2 text-zinc-500"
                  />
                  <input
                    id="confirmPassword"
                    type={showPwd ? 'text' : 'password'}
                    autoComplete="new-password"
                    required
                    value={confirmPassword}
                    onChange={(e) => setConfirmPassword(e.target.value)}
                    placeholder="••••••••"
                    aria-invalid={touched && !match}
                    className={[
                      'input pl-10 pr-10',
                      touched && !match
                        ? 'border-red-900/70 focus:border-red-500 focus:ring-red-500/40'
                        : '',
                    ].join(' ')}
                  />
                  {match && (
                    <Check
                      size={15}
                      className="pointer-events-none absolute right-3.5 top-1/2 -translate-y-1/2 text-emerald-400"
                    />
                  )}
                </div>
                {touched && !match && confirmPassword.length > 0 && (
                  <p className="mt-1.5 text-[11.5px] text-red-400">
                    Las contraseñas no coinciden.
                  </p>
                )}
              </div>

              <button
                type="submit"
                disabled={loading || !canSubmit}
                className="group relative inline-flex h-11 w-full items-center justify-center gap-2 rounded-md bg-zinc-50 text-[14px] font-medium text-zinc-950 shadow-[0_1px_0_0_rgba(255,255,255,0.5)_inset,0_8px_24px_-12px_rgba(0,0,0,0.6)] transition hover:bg-white disabled:cursor-not-allowed disabled:opacity-60"
              >
                {loading ? (
                  <span className="inline-flex items-center gap-2">
                    <Loader2 size={14} className="animate-spin" />
                    Actualizando…
                  </span>
                ) : (
                  <>
                    Restablecer contraseña
                    <ArrowRight size={16} className="transition group-hover:translate-x-0.5" />
                  </>
                )}
              </button>

              {error && (
                <div
                  role="alert"
                  className="flex items-start gap-2.5 rounded-md border border-red-900/60 bg-red-950/50 px-3.5 py-2.5 text-[13px] text-red-300 backdrop-blur"
                >
                  <AlertCircle size={14} className="mt-0.5 flex-shrink-0" />
                  <span>{error}</span>
                </div>
              )}
            </form>
          </>
        )}

        <footer className="mt-8 flex items-center justify-between text-[11px] text-zinc-600">
          <span className="inline-flex items-center gap-1.5">
            <ShieldCheck size={11} /> Cifrado TLS 1.3
          </span>
          <span className="font-mono">v1.0 · build 040</span>
        </footer>
      </main>
    </div>
  );
}
