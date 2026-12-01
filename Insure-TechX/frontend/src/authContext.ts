import { createContext, useContext } from 'react';
import type { Auth } from './types';

export const AuthContext = createContext<{ auth: Auth | null; login: (a: Auth) => void; logout: () => void }>({
  auth: null,
  login: () => {},
  logout: () => {},
});

export const useAuth = () => useContext(AuthContext);
