import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from 'react';
import { api, TOKEN_KEY, USER_KEY } from '../api/client';
import type { AuthResponse, MeResponse } from '../api/types';

interface AuthContextValue {
  user: MeResponse | null;
  token: string | null;
  loading: boolean;
  login: (email: string, password: string) => Promise<void>;
  registerOrganization: (payload: Record<string, unknown>) => Promise<void>;
  logout: () => void;
  refresh: () => Promise<void>;
  hasRole: (...roles: string[]) => boolean;
  isAdmin: boolean;
}

const AuthContext = createContext<AuthContextValue | undefined>(undefined);

function readStoredUser(): MeResponse | null {
  const raw = localStorage.getItem(USER_KEY);
  if (!raw) {
    return null;
  }
  try {
    return JSON.parse(raw) as MeResponse;
  } catch {
    return null;
  }
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [token, setToken] = useState<string | null>(() => localStorage.getItem(TOKEN_KEY));
  const [user, setUser] = useState<MeResponse | null>(() => readStoredUser());
  const [loading, setLoading] = useState(Boolean(localStorage.getItem(TOKEN_KEY)));

  const storeSession = useCallback((session: AuthResponse) => {
    localStorage.setItem(TOKEN_KEY, session.token);
    setToken(session.token);
  }, []);

  const logout = useCallback(() => {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(USER_KEY);
    setToken(null);
    setUser(null);
  }, []);

  const refresh = useCallback(async () => {
    const response = await api.get<MeResponse>('/auth/me');
    setUser(response.data);
    localStorage.setItem(USER_KEY, JSON.stringify(response.data));
  }, []);

  useEffect(() => {
    let cancelled = false;
    if (!token) {
      setLoading(false);
      return () => {
        cancelled = true;
      };
    }
    setLoading(true);
    api
      .get<MeResponse>('/auth/me')
      .then((response) => {
        if (!cancelled) {
          setUser(response.data);
          localStorage.setItem(USER_KEY, JSON.stringify(response.data));
        }
      })
      .catch(() => {
        if (!cancelled) {
          logout();
        }
      })
      .finally(() => {
        if (!cancelled) {
          setLoading(false);
        }
      });
    return () => {
      cancelled = true;
    };
  }, [token, logout]);

  useEffect(() => {
    const onUnauthorized = () => logout();
    window.addEventListener('chainproof:unauthorized', onUnauthorized);
    return () => window.removeEventListener('chainproof:unauthorized', onUnauthorized);
  }, [logout]);

  const login = useCallback(
    async (email: string, password: string) => {
      const response = await api.post<AuthResponse>('/auth/login', { email, password });
      storeSession(response.data);
      localStorage.setItem(USER_KEY, JSON.stringify(response.data.user));
      setUser(response.data.user as MeResponse);
    },
    [storeSession],
  );

  const registerOrganization = useCallback(
    async (payload: Record<string, unknown>) => {
      const response = await api.post<AuthResponse>('/auth/register', payload);
      storeSession(response.data);
      localStorage.setItem(USER_KEY, JSON.stringify(response.data.user));
      setUser(response.data.user as MeResponse);
    },
    [storeSession],
  );

  const hasRole = useCallback(
    (...roles: string[]) => Boolean(user && roles.some((role) => user.roles.includes(role))),
    [user],
  );

  const value = useMemo<AuthContextValue>(
    () => ({
      user,
      token,
      loading,
      login,
      registerOrganization,
      logout,
      refresh,
      hasRole,
      isAdmin: Boolean(user?.roles.includes('PLATFORM_ADMIN')),
    }),
    [user, token, loading, login, registerOrganization, logout, refresh, hasRole],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used inside AuthProvider');
  }
  return context;
}
