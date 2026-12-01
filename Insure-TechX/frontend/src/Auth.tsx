import { useState } from 'react';
import type { Auth } from './types';
import { clearAuth, loadAuth, saveAuth } from './api';
import { AuthContext } from './authContext';

export function AuthProvider({children}:{children:React.ReactNode}) {
  const [auth,setAuth]=useState<Auth|null>(loadAuth());
  return <AuthContext.Provider value={{auth, login:(a)=>{saveAuth(a);setAuth(a);}, logout:()=>{clearAuth();setAuth(null);}}}>{children}</AuthContext.Provider>;
}
