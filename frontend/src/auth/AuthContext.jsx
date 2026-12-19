import React, { createContext, useContext, useEffect, useMemo, useState } from 'react';
import { api, clearSession, loginAccount, refreshAccess, registerAccount } from '../api/client';

export const AuthContext = createContext(null);
export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);
  useEffect(() => {
    let mounted = true;
    const onSession = (event) => setUser(event.detail?.user ?? null);
    window.addEventListener('skillswap:session', onSession);
    refreshAccess().then((session) => { if (mounted) setUser(session.user); })
      .catch(() => { if (mounted) setUser(null); })
      .finally(() => { if (mounted) setLoading(false); });
    return () => { mounted = false; window.removeEventListener('skillswap:session', onSession); };
  }, []);
  const value = useMemo(() => ({
    user, loading,
    login: loginAccount,
    register: registerAccount,
    async logout() { await api.post('/auth/logout'); clearSession(); },
    async updateProfile(data) {
      const result = (await api.put('/users/me', data)).data;
      setUser(result);
      return result;
    },
    async changePassword(data) { await api.put('/users/me/password', data); clearSession(); },
  }), [user, loading]);
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
export function useAuth() { return useContext(AuthContext); }

