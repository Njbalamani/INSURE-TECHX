export type Role='SUPER_ADMIN'|'COMPANY_ADMIN'|'BRANCH_MANAGER'|'AGENT'|'UNDERWRITER'|'CLAIMS_OFFICER'|'FINANCE_OFFICER'|'AUDITOR'|'CUSTOMER';
export interface Auth { accessToken:string; username:string; fullName:string; roles:Role[]; userId:number; customerId?:number; }
export interface Api<T> { success:boolean; message:string; data:T; timestamp:string; }
export const apiBase = '/api';
