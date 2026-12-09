import { useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { Eye, EyeOff } from 'lucide-react';
import { api } from '../../lib/api';
import { AuthShell, ErrorBox, SuccessBox, SubmitButton } from './AuthShell';

// Misma regla que @ValidPassword en el backend.
const REGLAS = [
  { test: (p) => p.length >= 8, label: 'Al menos 8 caracteres' },
  { test: (p) => /[A-Z]/.test(p), label: 'Una mayúscula' },
  { test: (p) => /[a-z]/.test(p), label: 'Una minúscula' },
  { test: (p) => /\d/.test(p), label: 'Un número' },
  { test: (p) => /[^A-Za-z0-9]/.test(p), label: 'Un símbolo (!, @, #, …)' },
];

export function ResetPasswordPage() {
  const [params] = useSearchParams();
  const token = params.get('token') || '';
  const navigate = useNavigate();

  const [password, setPassword] = useState('');
  const [confirm, setConfirm] = useState('');
  const [showPwd, setShowPwd] = useState(false);
  const [loading, setLoading] = useState(false);
  const [done, setDone] = useState(false);
  const [error, setError] = useState('');

  const cumple = REGLAS.every((r) => r.test(password));
  const coinciden = password.length > 0 && password === confirm;

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    if (!cumple) return setError('La contraseña no cumple los requisitos.');
    if (!coinciden) return setError('Las contraseñas no coinciden.');
    setLoading(true);
    try {
      await api.post('/auth/reset-password', { token, newPassword: password, confirmPassword: confirm });
      setDone(true);
      setTimeout(() => navigate('/login', { replace: true }), 3000);
    } catch (err) {
      setError(err.response?.data?.message || 'No se pudo cambiar la contraseña.');
    } finally {
      setLoading(false);
    }
  };

  if (!token) {
    return (
      <AuthShell title="Enlace inválido">
        <div className="space-y-5">
          <ErrorBox>Este enlace no es válido. Pide uno nuevo desde la pantalla de recuperación.</ErrorBox>
          <Link to="/recuperar-contrasena" className="block text-center text-[13px] text-zinc-400 transition hover:text-zinc-200">
            Solicitar un nuevo enlace
          </Link>
        </div>
      </AuthShell>
    );
  }

  return (
    <AuthShell title="Nueva contraseña" subtitle="Elige una contraseña nueva para tu cuenta.">
      {done ? (
        <SuccessBox>Contraseña actualizada. Te llevamos al inicio de sesión…</SuccessBox>
      ) : (
        <form onSubmit={handleSubmit} className="space-y-5">
          <div>
            <label htmlFor="password" className="label">Nueva contraseña</label>
            <div className="relative">
              <input
                id="password"
                type={showPwd ? 'text' : 'password'}
                autoComplete="new-password"
                required
                autoFocus
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                className="input pr-11"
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
            <ul className="mt-2 grid grid-cols-2 gap-x-3 gap-y-1 text-[11.5px]">
              {REGLAS.map((r) => (
                <li key={r.label} className={r.test(password) ? 'text-emerald-400' : 'text-zinc-500'}>
                  {r.test(password) ? '✓' : '·'} {r.label}
                </li>
              ))}
            </ul>
          </div>

          <div>
            <label htmlFor="confirm" className="label">Confirmar contraseña</label>
            <input
              id="confirm"
              type={showPwd ? 'text' : 'password'}
              autoComplete="new-password"
              required
              value={confirm}
              onChange={(e) => setConfirm(e.target.value)}
              className="input"
            />
            {confirm && !coinciden && <p className="mt-1.5 text-[11.5px] text-amber-300">No coinciden.</p>}
          </div>

          {error && (
            <ErrorBox>
              {error}{' '}
              {/token/i.test(error) && (
                <Link to="/recuperar-contrasena" className="underline">Pedir otro enlace</Link>
              )}
            </ErrorBox>
          )}
          <SubmitButton loading={loading} loadingText="Guardando…">Guardar contraseña</SubmitButton>
        </form>
      )}
    </AuthShell>
  );
}
