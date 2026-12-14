import React, { createContext, useContext, useEffect, useState } from 'react';
import { api, setAuthLostHandler } from './api.js';

const Ctx = createContext(null);
export const useAuth = () => useContext(Ctx);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [ready, setReady] = useState(false);

  useEffect(() => {
    setAuthLostHandler(() => setUser(null));
    api.restore().then((r) => setUser(r.user)).catch(() => {}).finally(() => setReady(true));
  }, []);

  const value = {
    user, ready,
    login: async (email, password) => setUser((await api.login(email, password)).user),
    register: async (name, email, password) => setUser((await api.register(name, email, password)).user),
    logout: async () => { await api.logout().catch(() => {}); setUser(null); },
    logoutAll: async () => { await api.logoutAll().catch(() => {}); setUser(null); },
    passwordChanged: () => setUser(null),
  };
  return <Ctx.Provider value={value}>{children}</Ctx.Provider>;
}
