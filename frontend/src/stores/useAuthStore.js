import { create } from 'zustand';
import { persist } from 'zustand/middleware';

export const useAuthStore = create(
  persist(
    (set, get) => ({
      accessToken: null,
      refreshToken: null,
      user: null,

      setSession: (data) => set({
        accessToken: data.accessToken,
        refreshToken: data.refreshToken,
        user: data.user,
      }),

      logout: () => set({ accessToken: null, refreshToken: null, user: null }),

      isAuthenticated: () => !!get().accessToken,

      hasPermission: (permiso) => {
        const perms = get().user?.permisos || [];
        return perms.includes('*') || perms.includes(permiso);
      },

      hasRole: (rol) => {
        const roles = get().user?.roles || [];
        return roles.includes(rol);
      },
    }),
    { name: 'tickets-auth' }
  )
);

// Varias pestañas comparten la sesión en localStorage. Cuando otra pestaña renueva
// el token (o cierra sesión), recargamos el estado aquí; si no, esta pestaña usaría
// un refresh token ya invalidado y cerraría la sesión de todas.
if (typeof window !== 'undefined') {
  window.addEventListener('storage', (e) => {
    if (e.key === 'tickets-auth') {
      useAuthStore.persist.rehydrate();
    }
  });
}
