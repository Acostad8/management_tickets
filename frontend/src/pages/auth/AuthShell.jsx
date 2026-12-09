import { Link } from 'react-router-dom';
import { ArrowLeft, AlertCircle, CheckCircle2 } from 'lucide-react';
import { LogoMark } from '../../components/Logo';
import { GridBackdrop } from '../LoginPage';

/** Marco común de las pantallas públicas de recuperación de contraseña (mismo estilo que el login). */
export function AuthShell({ title, subtitle, children }) {
  return (
    <div className="relative min-h-screen bg-zinc-950 text-zinc-100 antialiased">
      <GridBackdrop />

      <nav className="relative z-10 flex items-center justify-between px-6 py-5 sm:px-10">
        <Link to="/login" className="inline-flex items-center gap-1.5 text-[13px] text-zinc-500 transition hover:text-zinc-200">
          <ArrowLeft size={14} /> Volver al login
        </Link>
        <Link to="/" className="inline-flex items-center gap-2.5">
          <LogoMark size={20} className="text-brand-500" />
          <span className="text-[13px] font-medium text-zinc-300">Sistemas Integrados <span className="text-zinc-500">S.A.</span></span>
        </Link>
      </nav>

      <main className="relative z-10 mx-auto flex min-h-[calc(100vh-72px)] max-w-sm flex-col justify-center px-6 pb-16">
        <div className="mb-10">
          <h1 className="text-[32px] font-semibold leading-tight tracking-tight text-zinc-50">{title}</h1>
          {subtitle && <p className="mt-2 text-[14px] text-zinc-400">{subtitle}</p>}
        </div>
        {children}
      </main>
    </div>
  );
}

export function ErrorBox({ children }) {
  return (
    <div className="flex items-start gap-2.5 rounded-md border border-red-900/50 bg-red-950/40 px-3.5 py-2.5 text-[13px] text-red-300">
      <AlertCircle size={14} className="mt-0.5 flex-shrink-0" />
      <span>{children}</span>
    </div>
  );
}

export function SuccessBox({ children }) {
  return (
    <div className="flex items-start gap-2.5 rounded-md border border-emerald-900/50 bg-emerald-950/30 px-3.5 py-3 text-[13px] text-emerald-300">
      <CheckCircle2 size={14} className="mt-0.5 flex-shrink-0" />
      <span>{children}</span>
    </div>
  );
}

export function SubmitButton({ loading, loadingText, children }) {
  return (
    <button
      type="submit"
      disabled={loading}
      className="inline-flex h-11 w-full items-center justify-center gap-2 rounded-md bg-zinc-50 text-[14px] font-medium text-zinc-950 transition hover:bg-white disabled:cursor-not-allowed disabled:opacity-60"
    >
      {loading ? (
        <span className="inline-flex items-center gap-2">
          <span className="h-3.5 w-3.5 animate-spin rounded-full border-2 border-zinc-900/30 border-t-zinc-900" />
          {loadingText}
        </span>
      ) : children}
    </button>
  );
}
