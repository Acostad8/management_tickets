import { useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../../lib/api';
import { AuthShell, ErrorBox, SuccessBox, SubmitButton } from './AuthShell';

export function ForgotPasswordPage() {
  const [email, setEmail] = useState('');
  const [loading, setLoading] = useState(false);
  const [sent, setSent] = useState(false);
  const [error, setError] = useState('');

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      await api.post('/auth/forgot-password', { email: email.trim() });
      setSent(true);
    } catch (err) {
      setError(err.response?.data?.message || 'No se pudo procesar la solicitud. Intenta de nuevo.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <AuthShell
      title="Recuperar contraseña"
      subtitle="Escribe el correo de tu cuenta y te enviaremos un enlace para crear una nueva contraseña."
    >
      {sent ? (
        <div className="space-y-5">
          <SuccessBox>
            Si <strong className="font-medium">{email.trim()}</strong> tiene una cuenta, recibirás un correo con
            el enlace en unos minutos. El enlace vence en 30 minutos. Revisa también la carpeta de spam.
          </SuccessBox>
          <Link to="/login" className="block text-center text-[13px] text-zinc-400 transition hover:text-zinc-200">
            Volver a iniciar sesión
          </Link>
        </div>
      ) : (
        <form onSubmit={handleSubmit} className="space-y-5">
          <div>
            <label htmlFor="email" className="label">Correo electrónico</label>
            <input
              id="email"
              type="email"
              autoComplete="email"
              required
              autoFocus
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="tucorreo@empresa.com"
              className="input"
            />
          </div>
          {error && <ErrorBox>{error}</ErrorBox>}
          <SubmitButton loading={loading} loadingText="Enviando…">Enviar enlace</SubmitButton>
        </form>
      )}
    </AuthShell>
  );
}
