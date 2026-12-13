import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from 'react';
import { refreshAccessToken, setUnauthorizedHandler, tokenStorage } from '../services/api';
import { authService } from '../services/authService';
import type { LoginPayload, RegisterPayload, User } from '../types/auth';

interface AuthContextValue {
  user: User | null;
  isAuthenticated: boolean;
  isLoading: boolean;
  login: (payload: LoginPayload) => Promise<void>;
  register: (payload: RegisterPayload) => Promise<void>;
  logout: () => Promise<void>;
  refreshUser: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | undefined>(undefined);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(null);
  const [isLoading, setIsLoading] = useState<boolean>(true);

  const clearSession = useCallback(() => {
    tokenStorage.clear();
    setUser(null);
  }, []);

  const refreshUser = useCallback(async () => {
    if (!tokenStorage.getAccessToken() && !tokenStorage.hasSessionHint()) {
      setUser(null);
      return;
    }
    try {
      if (!tokenStorage.getAccessToken()) {
        const refreshed = await refreshAccessToken();
        if (!refreshed) {
          clearSession();
          return;
        }
      }
      const me = await authService.getMe();
      setUser(me);
    } catch {
      clearSession();
    }
  }, [clearSession]);

  useEffect(() => {
    setUnauthorizedHandler(clearSession);
    return () => setUnauthorizedHandler(null);
  }, [clearSession]);

  useEffect(() => {
    let active = true;
    async function bootstrap() {
      try {
        if (tokenStorage.getAccessToken() || tokenStorage.hasSessionHint()) {
          if (!tokenStorage.getAccessToken()) {
            const refreshed = await refreshAccessToken();
            if (!refreshed) {
              if (active) clearSession();
              return;
            }
          }
          const me = await authService.getMe();
          if (active) setUser(me);
        }
      } catch {
        if (active) clearSession();
      } finally {
        if (active) setIsLoading(false);
      }
    }
    bootstrap();
    return () => {
      active = false;
    };
  }, [clearSession]);

  const login = async (payload: LoginPayload) => {
    const res = await authService.login(payload);
    tokenStorage.setAccessToken(res.accessToken);
    setUser(res.user);
  };

  const register = async (payload: RegisterPayload) => {
    const res = await authService.register(payload);
    tokenStorage.setAccessToken(res.accessToken);
    setUser(res.user);
  };

  const logout = async () => {
    try {
      await authService.logout();
    } catch {
      // Clear local session even if server logout call fails.
    } finally {
      clearSession();
    }
  };

  return (
    <AuthContext.Provider
      value={{
        user,
        isAuthenticated: user !== null,
        isLoading,
        login,
        register,
        logout,
        refreshUser,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return ctx;
}
