import axios from 'axios';
import type { Api, Auth } from './types';

export const http = axios.create({ baseURL: '/api' });
http.interceptors.request.use((c) => {
  const raw = localStorage.getItem('itx_auth');
  if (raw) { const a: Auth = JSON.parse(raw); c.headers.Authorization = `Bearer ${a.accessToken}`; }
  return c;
});
http.interceptors.response.use(
  (r) => r,
  (error) => {
    if (error?.response?.status === 401 && !window.location.pathname.startsWith('/login')) {
      localStorage.removeItem('itx_auth');
      window.location.assign('/login');
    }
    return Promise.reject(error);
  }
);
export async function get<T>(url: string) { const r = await http.get<Api<T>>(url); return r.data.data; }
export async function post<T>(url: string, body?: unknown) { const r = await http.post<Api<T>>(url, body); return r.data.data; }
export async function put<T>(url: string, body?: unknown) { const r = await http.put<Api<T>>(url, body); return r.data.data; }
export function saveAuth(a: Auth) { localStorage.setItem('itx_auth', JSON.stringify(a)); }
export function loadAuth(): Auth | null { const r = localStorage.getItem('itx_auth'); return r ? JSON.parse(r) : null; }
export function clearAuth() { localStorage.removeItem('itx_auth'); }
