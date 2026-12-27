import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from 'react';
import { api, ApiError, setUnauthorizedHandler, tokenStore, type AuthResponse, type User } from './api';

interface AuthState {
  user: User | null;
  loading: boolean;
  login: (email: string, password: string) => Promise<void>;
  register: (name: string, email: string, password: string) => Promise<void>;
  logout: () => void;
  refresh: () => Promise<void>;
  /** Reemplaza los datos del usuario (después de editar la cuenta). */
  setUser: (u: User) => void;
  /** Guarda un token nuevo (por ejemplo, después de cambiar la contraseña). */
  setSession: (res: AuthResponse) => void;
}

const AuthContext = createContext<AuthState | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(null);
  const [loading, setLoading] = useState(!!tokenStore.get());

  const logout = useCallback(() => {
    tokenStore.clear();
    setUser(null);
  }, []);

  const refresh = useCallback(async () => {
    // Solo un 401 cierra la sesión (lo maneja api.ts). Si el servidor no responde un momento
    // (reinicio, red caída), se reintenta sin borrar el token.
    for (let attempt = 0; tokenStore.get(); attempt++) {
      try {
        setUser(await api.get<User>('/api/auth/me'));
        break;
      } catch (e) {
        if ((e instanceof ApiError && e.status === 401) || attempt >= 4) break;
        await new Promise((r) => setTimeout(r, 1500 * (attempt + 1)));
      }
    }
    setLoading(false);
  }, []);

  useEffect(() => {
    setUnauthorizedHandler(logout);
    refresh();
  }, [logout, refresh]);

  const handleAuth = (res: AuthResponse) => {
    tokenStore.set(res.token);
    setUser(res.user);
  };

  const value: AuthState = {
    user,
    loading,
    logout,
    refresh,
    setUser,
    setSession: handleAuth,
    login: async (email, password) => handleAuth(await api.post<AuthResponse>('/api/auth/login', { email, password })),
    register: async (name, email, password) =>
      handleAuth(await api.post<AuthResponse>('/api/auth/register', { name, email, password })),
  };

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth fuera de AuthProvider');
  return ctx;
}
