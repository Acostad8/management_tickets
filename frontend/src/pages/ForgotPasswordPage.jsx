import { useEffect, useMemo, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  ArrowLeft, ArrowRight, Mail, AlertCircle, Check, Loader2, ShieldCheck, MailCheck,
} from 'lucide-react';
import { api } from '../lib/api';
import { Logo } from '../components/Logo';

const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

export function ForgotPasswordPage() {
  const [email, setEmail] = useState('');
  const [emailTouched, setEmailTouched] = useState(false);
  const [loading, setLoading] = useState(false);
  const [sent, setSent] = useState(false);
  const [error, setError] = useState('');
  const emailRef = useRef(null);

  useEffect(() => { emailRef.current?.focus(); }, []);

  const emailValid = useMemo(() => EMAIL_RE.test(email), [email]);
  const emailInvalid = emailTouched && email.length > 0 && !emailValid;

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (!emailValid) {
      setEmailTouched(true);
      return;
    }
    setError('');
    setLoading(true);
    try {
      await api.post('/auth/forgot-password', { email });
      setSent(true);
    } catch (err) {
      setError(err.response?.data?.message || 'No se pudo procesar la solicitud.');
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
        {!sent ? (
          <>
            <div className="mb-6">
              <h1 className="text-[30px] font-semibold leading-[1.05] tracking-tight text-zinc-50 sm:text-[34px]">
                Recupera tu cuenta<span className="text-brand-400">.</span>
              </h1>
              <p className="mt-2 text-[14px] leading-relaxed text-zinc-400">
                Ingresa tu correo corporativo. Te enviaremos un enlace para restablecer tu contraseña.
              </p>
            </div>

            <form onSubmit={handleSubmit} className="space-y-5" noValidate>
              <div>
                <label htmlFor="email" className="label">Correo electrónico</label>
                <div className="relative">
                  <Mail
                    size={15}
                    className="pointer-events-none absolute left-3.5 top-1/2 -translate-y-1/2 text-zinc-500"
                  />
                  <input
                    id="email"
                    ref={emailRef}
                    type="email"
                    autoComplete="email"
                    required
                    value={email}
                    onChange={(e) => setEmail(e.target.value)}
                    onBlur={() => setEmailTouched(true)}
                    placeholder="tucorreo@empresa.com"
                    aria-invalid={emailInvalid}
                    className={[
                      'input pl-10 pr-10',
                      emailInvalid
                        ? 'border-red-900/70 focus:border-red-500 focus:ring-red-500/40'
                        : '',
                    ].join(' ')}
                  />
                  {emailValid && (
                    <Check
                      size={15}
                      className="pointer-events-none absolute right-3.5 top-1/2 -translate-y-1/2 text-emerald-400"
                    />
                  )}
                </div>
                {emailInvalid && (
                  <p className="mt-1.5 text-[11.5px] text-red-400">
                    Formato de correo inválido.
                  </p>
                )}
              </div>

              <button
                type="submit"
                disabled={loading}
                className="group relative inline-flex h-11 w-full items-center justify-center gap-2 rounded-md bg-zinc-50 text-[14px] font-medium text-zinc-950 shadow-[0_1px_0_0_rgba(255,255,255,0.5)_inset,0_8px_24px_-12px_rgba(0,0,0,0.6)] transition hover:bg-white disabled:cursor-not-allowed disabled:opacity-60"
              >
                {loading ? (
                  <span className="inline-flex items-center gap-2">
                    <Loader2 size={14} className="animate-spin" />
                    Enviando…
                  </span>
                ) : (
                  <>
                    Enviar enlace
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

              <p className="text-center text-[12px] text-zinc-500">
                ¿Recordaste tu contraseña?{' '}
                <Link
                  to="/login"
                  className="text-zinc-300 underline-offset-4 hover:text-zinc-100 hover:underline"
                >
                  Inicia sesión
                </Link>
              </p>
            </form>
          </>
        ) : (
          <div className="rounded-xl border border-zinc-800/80 bg-zinc-900/60 p-7 text-center backdrop-blur">
            <div className="mx-auto mb-4 inline-flex h-12 w-12 items-center justify-center rounded-full border border-emerald-500/30 bg-emerald-500/10">
              <MailCheck size={22} className="text-emerald-300" />
            </div>
            <h2 className="text-[20px] font-semibold tracking-tight text-zinc-50">
              Revisa tu bandeja
            </h2>
            <p className="mt-2 text-[13.5px] leading-relaxed text-zinc-400">
              Si <span className="text-zinc-200">{email}</span> está registrado, recibirás un enlace
              para restablecer tu contraseña. El enlace expira en 30 minutos.
            </p>
            <Link
              to="/login"
              className="mt-5 inline-flex h-10 items-center justify-center gap-2 rounded-md border border-zinc-700/80 bg-zinc-900 px-4 text-[13px] font-medium text-zinc-200 transition hover:bg-zinc-800"
            >
              <ArrowLeft size={14} /> Volver al inicio de sesión
            </Link>
          </div>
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
