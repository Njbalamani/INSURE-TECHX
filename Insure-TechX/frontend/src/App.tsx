import { BrowserRouter, Link, Navigate, Route, Routes, useNavigate } from 'react-router-dom';
import { useCallback, useEffect, useRef, useState, type ReactNode } from 'react';
import { Chart as ChartJS, ArcElement, CategoryScale, LinearScale, BarElement, PointElement, LineElement, Tooltip, Legend } from 'chart.js';
import { Bar, Doughnut } from 'react-chartjs-2';
import { get, post, http } from './api';
import { AuthProvider } from './Auth';
import { useAuth } from './authContext';
import type { Auth } from './types';
import './App.css';
ChartJS.register(ArcElement, CategoryScale, LinearScale, BarElement, PointElement, LineElement, Tooltip, Legend);
const TODAY = new Date().toISOString().slice(0, 10);

const Nav = ({to,label}:{to:string,label:string}) => <Link to={to}>{label}</Link>;
function Shell({children}:{children:ReactNode}) {
  const {auth,logout}=useAuth(); const nav=useNavigate();
  const isCust = auth?.roles.includes('CUSTOMER');
  const has=(...roles:string[])=>!!auth?.roles.some(r=>roles.includes(r));
  return <div className="shell"><aside className="side"><div className="brand">InsureTechX</div><div className="sub">Enterprise Insurance Platform</div>
    {auth && <nav>
      <Nav to="/dashboard" label="Dashboard"/>
      {has('SUPER_ADMIN','COMPANY_ADMIN','AUDITOR')&&<Nav to="/audit" label="Audit"/>}
      {has('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','CLAIMS_OFFICER','AUDITOR')&&<Nav to="/investigations" label="Investigations"/>}
      {has('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','AGENT')&&<Nav to="/products" label="Products"/>}
      {has('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','AGENT','UNDERWRITER','CLAIMS_OFFICER','FINANCE_OFFICER','AUDITOR')&&<Nav to="/customers" label="Customers"/>}
      {has('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','UNDERWRITER')&&<Nav to="/underwriting" label="Underwriting"/>}
      {has('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','UNDERWRITER','CLAIMS_OFFICER','AUDITOR')&&<Nav to="/risk" label="Risk"/>}
      <Nav to="/policies" label="Policies"/><Nav to="/claims" label="Claims"/>
      {has('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','FINANCE_OFFICER','CLAIMS_OFFICER','AUDITOR','CUSTOMER')&&<Nav to="/payments" label="Payments"/>}
      <Nav to="/documents" label="Documents"/><Nav to="/notifications" label="Notifications"/>
      {isCust && <Nav to="/portal" label="My Portal"/>}
    </nav>}
    <div className="side-foot">{auth ? <><div className="who">{auth.fullName}<small>{auth.roles.join(', ')}</small></div><button className="ghost" onClick={()=>{logout();nav('/login')}}>Logout</button></> : <span>Sandbox Simulation</span>}</div>
  </aside><main className="main">{children}</main></div>;
}
function Guard({children,roles}:{children:ReactNode,roles?:string[]}) { const {auth}=useAuth(); if(!auth) return <Navigate to="/login" replace/>; if(roles && !auth.roles.some(r=>roles.includes(r))) return <div className="err">Access denied for role.</div>; return <>{children}</>; }

function Login() {
  const {login,auth}=useAuth(); const nav=useNavigate();
  const [username,setU]=useState('admin'); const [password,setP]=useState('Password123!'); const [err,setErr]=useState('');
  if(auth) return <Navigate to="/dashboard" replace/>;
  const submit=async(e:any)=>{e.preventDefault(); setErr(''); try{ const a=await post<Auth>('/auth/login',{username,password}); login(a); nav('/dashboard'); } catch(e:any){ setErr(e?.response?.data?.message||'Login failed'); }};
  return <div className="center"><form className="glass card login" onSubmit={submit}><h1>Welcome back</h1><p className="muted">Sign in to InsureTechX. Sandbox simulation only.</p>
    <label>Username<input value={username} onChange={e=>setU(e.target.value)}/></label>
    <label>Password<input type="password" value={password} onChange={e=>setP(e.target.value)}/></label>
    {err && <div className="err">{err}</div>}<button type="submit">Sign in</button>
    <div className="hint">Demo: admin/manager/agent/underwriter/claims/finance/auditor/customer - Password123!</div></form></div>;
}

function Stat({label,value}:{label:string,value:any}){ return <div className="glass stat"><div className="label">{label}</div><div className="value">{value ?? '-'}</div></div>; }
function useAsync<T>(fn:()=>Promise<T>, deps:any[]=[]){
  const [data,setData]=useState<T|null>(null); const [err,setErr]=useState('');
  const fnRef=useRef(fn);
  useEffect(()=>{ fnRef.current=fn; });
  const key=JSON.stringify(deps);
  const load=useCallback(()=>{ setErr(''); fnRef.current().then(setData).catch(e=>setErr(e?.response?.data?.message||e.message||'Failed')); },[]);
  useEffect(()=>{ let alive=true; fnRef.current().then(d=>{ if(alive) setData(d); }).catch(e=>{ if(alive) setErr(e?.response?.data?.message||e.message||'Failed'); }); return ()=>{ alive=false; }; },[key]);
  return {data,err,load,setData,setErr};
}

function Dashboard(){
  const {auth}=useAuth();
  const path = auth?.roles.includes('CUSTOMER') ? '/analytics/customer-dashboard' : '/analytics/dashboard';
  const {data:d,err}=useAsync<any>(()=>get<any>(path),[path]);
  if(err) return <div className="err">{err}</div>; if(!d) return <div className="muted">Loading dashboard...</div>;
  const prod=d.productPerformance||[]; const status=d.claimStatusBreakdown||{};
  return <div className="page"><div className="head"><div><h2>{auth?.roles.includes('CUSTOMER')?'My Dashboard':'Executive Dashboard'}</h2><p className="muted">Premium/risk outputs are deterministic simulations, not insurer quotations.</p></div></div>
    <div className="grid stats"><Stat label="Customers" value={d.totalCustomers}/><Stat label="Policies" value={d.totalPolicies}/><Stat label="Active Policies" value={d.activePolicies}/><Stat label="Claims" value={d.totalClaims}/><Stat label="Premium Volume" value={`$${d.totalPremiumVolume}`}/><Stat label="Settlements" value={`$${d.settlementAmounts}`}/></div>
    <div className="grid two"><div className="glass card"><h3>Product Premium</h3>{prod.length?<Bar data={{labels:prod.map((p:any)=>p.productName), datasets:[{label:'Premium', data:prod.map((p:any)=>p.totalPremium), backgroundColor:'#22d3eeaa'}]}} options={{plugins:{legend:{labels:{color:'#cbd5e1'}}},scales:{x:{ticks:{color:'#94a3b8'}},y:{ticks:{color:'#94a3b8'}}}}}/>:<div className="muted">No product data</div>}</div>
    <div className="glass card"><h3>Claims by Status</h3><Doughnut data={{labels:Object.keys(status), datasets:[{data:Object.values(status), backgroundColor:['#22d3ee','#f59e0b','#3b82f6','#10b981','#ef4444','#a78bfa','#64748b','#14b8a6','#f97316']}]}} options={{plugins:{legend:{position:'bottom',labels:{color:'#cbd5e1'}}}}}/></div></div></div>;
}

function Msg({msg,err}:{msg:string,err:string}){ return <>{msg&&<div className="hint" style={{color:'#22d3ee',textAlign:'left',marginBottom:10}}>{msg}</div>}{err&&<div className="err" style={{marginBottom:10}}>{err}</div>}</>; }
function Table({cols,rows,actions}:{cols:{k:string,l:string}[],rows:any[],actions?:(r:any)=>ReactNode}) {
  return <div className="glass card table-wrap"><table><thead><tr>{cols.map(c=><th key={c.k}>{c.l}</th>)}{actions&&<th>Actions</th>}</tr></thead><tbody>
    {rows.map((r,i)=><tr key={r.id||i}>{cols.map(c=><td key={c.k}>{String(r[c.k] ?? '-') }</td>)}{actions&&<td><div style={{display:'flex',gap:6,flexWrap:'wrap'}}>{actions(r)}</div></td>}</tr>)}
    {!rows.length && <tr><td colSpan={cols.length+(actions?1:0)} className="muted">No records</td></tr>}
  </tbody></table></div>;
}

function Products(){
  const {auth}=useAuth();
  const canCreate=!!auth?.roles.some(r=>['SUPER_ADMIN','COMPANY_ADMIN'].includes(r));
  const {data,err,load}=useAsync<any[]>(()=>get<any[]>('/products/catalog'),[]);
  const [msg,setMsg]=useState(''); const [e2,setE2]=useState('');
  const [f,setF]=useState({code:'NEW-100',name:'New Product',type:'HEALTH',category:'health',description:'Demo',basePremium:'300',sumInsuredMin:'10000',sumInsuredMax:'100000',defaultTermMonths:'12'});
  const create=async(e:any)=>{e.preventDefault(); setMsg(''); setE2(''); try{ await post('/products',{...f,basePremium:Number(f.basePremium),sumInsuredMin:Number(f.sumInsuredMin),sumInsuredMax:Number(f.sumInsuredMax),defaultTermMonths:Number(f.defaultTermMonths),active:true,premiumRules:'{}',exclusions:[],coverages:[]}); setMsg('Product created'); load(); }catch(x:any){setE2(x?.response?.data?.message||'Failed');}};
  return <div className="page"><div className="head"><h2>Products</h2></div><Msg msg={msg} err={err||e2}/>
    {canCreate&&<form className="glass card" onSubmit={create} style={{marginBottom:16,display:'grid',gridTemplateColumns:'repeat(6,1fr)',gap:10}}>
      {Object.entries(f).map(([k,v])=><label key={k}>{k}<input value={v} onChange={e=>setF({...f,[k]:e.target.value})}/></label>)}
      <div style={{display:'flex',alignItems:'end'}}><button type="submit">Create</button></div>
    </form>}
    <Table cols={[{k:'code',l:'Code'},{k:'name',l:'Name'},{k:'type',l:'Type'},{k:'basePremium',l:'Base'},{k:'active',l:'Active'}]} rows={data||[]}/>
  </div>;
}

function Policies(){
  const {auth}=useAuth(); const [rows,setRows]=useState<any[]>([]); const [err,setErr]=useState(''); const [msg,setMsg]=useState('');
  const [f,setF]=useState({productId:'1',customerId:'',sumInsured:'100000',termMonths:'12',notes:''});
  const load=()=>get<any>('/policies').then(d=>setRows(d.content||d.items||[])).catch(e=>setErr(e?.response?.data?.message||'Failed'));
  useEffect(()=>{load();},[]);
  const create=async(e:any)=>{e.preventDefault(); setErr(''); setMsg(''); try{ await post('/policies',{productId:Number(f.productId),customerId:f.customerId?Number(f.customerId):undefined,sumInsured:Number(f.sumInsured),termMonths:Number(f.termMonths),notes:f.notes}); setMsg('Policy application created'); load(); }catch(e:any){setErr(e?.response?.data?.message||'Create failed');}};
  const act=async(id:number,method:'patch'|'post',url:string,body?:any)=>{setErr('');setMsg(''); try{ if(method==='patch') await http.patch(`/policies/${id}${url}`,body); else await post(`/policies/${id}${url}`,body); setMsg('Action OK'); load(); }catch(e:any){setErr(e?.response?.data?.message||'Action failed');}};
  const canManage = auth?.roles.some(r=>['SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','AGENT','CUSTOMER'].includes(r));
  const hasRole=(...roles:string[])=>!!auth?.roles.some(r=>roles.includes(r));
  const actions=(r:any)=>{
    const s=r.status; const b:ReactNode[]=[];
    if(s==='DRAFT'&&hasRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','AGENT','CUSTOMER')) b.push(<button key="sub" className="ghost" onClick={()=>act(r.id,'patch','/submit')}>Submit</button>);
    if(s==='SUBMITTED'&&hasRole('SUPER_ADMIN','COMPANY_ADMIN','UNDERWRITER')) b.push(<button key="rev" className="ghost" onClick={()=>act(r.id,'patch','/review')}>Review</button>);
    if((s==='SUBMITTED'||s==='UNDER_REVIEW')&&hasRole('SUPER_ADMIN','COMPANY_ADMIN','UNDERWRITER')){
      b.push(<button key="apr" className="ghost" onClick={()=>act(r.id,'patch','/approve',{notes:'Approved via UI'})}>Approve</button>);
      b.push(<button key="rej" className="ghost" onClick={()=>act(r.id,'patch','/reject',{reason:'Rejected via UI'})}>Reject</button>);
    }
    if((s==='ACTIVE'||s==='EXPIRED')&&hasRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','AGENT','CUSTOMER')) b.push(<button key="ren" className="ghost" onClick={()=>act(r.id,'post','/renew')}>Renew</button>);
    if((s==='ACTIVE'||s==='APPROVED')&&hasRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','CUSTOMER')) b.push(<button key="can" className="ghost" onClick={()=>act(r.id,'patch','/cancel',{reason:'Cancelled via UI'})}>Cancel</button>);
    return b;
  };
  return <div className="page"><div className="head"><h2>Policies</h2></div><Msg msg={msg} err={err}/>
    {canManage && <form className="glass card" onSubmit={create} style={{marginBottom:16,display:'grid',gridTemplateColumns:'repeat(5,1fr) auto',gap:10,alignItems:'end'}}>
      <label>Product ID<input value={f.productId} onChange={e=>setF({...f,productId:e.target.value})}/></label>
      <label>Customer ID<input value={f.customerId} onChange={e=>setF({...f,customerId:e.target.value})} placeholder="auto for customer"/></label>
      <label>Sum Insured<input value={f.sumInsured} onChange={e=>setF({...f,sumInsured:e.target.value})}/></label>
      <label>Term Months<input value={f.termMonths} onChange={e=>setF({...f,termMonths:e.target.value})}/></label>
      <label>Notes<input value={f.notes} onChange={e=>setF({...f,notes:e.target.value})}/></label><button type="submit">Create</button></form>}
    <Table cols={[{k:'policyNumber',l:'Policy #'},{k:'status',l:'Status'},{k:'customerId',l:'Cust'},{k:'productId',l:'Prod'},{k:'totalPremium',l:'Premium'}]} rows={rows} actions={actions}/></div>;
}

function Claims(){
  const {auth}=useAuth(); const [rows,setRows]=useState<any[]>([]); const [err,setErr]=useState(''); const [msg,setMsg]=useState('');
  const [f,setF]=useState({policyId:'',claimCategory:'ACCIDENT',amountClaimed:'1000',description:'Claim submission',incidentLocation:'',incidentDate:TODAY});
  const load=()=>get<any>('/claims').then(d=>setRows(d.content||d.items||[])).catch(e=>setErr(e?.response?.data?.message||'Failed'));
  useEffect(()=>{load();},[]);
  const submit=async(e:any)=>{e.preventDefault(); setErr(''); setMsg(''); try{ await post('/claims',{policyId:Number(f.policyId),claimCategory:f.claimCategory,amountClaimed:Number(f.amountClaimed),description:f.description,incidentLocation:f.incidentLocation,incidentDate:f.incidentDate}); setMsg('Claim submitted'); load(); }catch(e:any){setErr(e?.response?.data?.message||'Submit failed');}};
  const act=async(id:number,url:string,body?:any)=>{setErr('');setMsg(''); try{ await http.patch(`/claims/${id}${url}`,body); setMsg('Action OK'); load(); }catch(e:any){setErr(e?.response?.data?.message||'Action failed');}};
  const hasRole=(...roles:string[])=>!!auth?.roles.some(r=>roles.includes(r));
  const canSubmit=hasRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','CLAIMS_OFFICER','CUSTOMER');
  const canHandle=hasRole('SUPER_ADMIN','COMPANY_ADMIN','CLAIMS_OFFICER');
  const actions=(r:any)=>{
    if(!canHandle && !hasRole('FINANCE_OFFICER')) return [];
    const s=r.status; const b:ReactNode[]=[];
    if(canHandle&&s==='SUBMITTED') b.push(<button key="reg" className="ghost" onClick={()=>act(r.id,'/register')}>Register</button>);
    if(canHandle&&s==='REGISTERED') b.push(<button key="inv" className="ghost" onClick={()=>act(r.id,'/investigate')}>Investigate</button>);
    if(canHandle&&s==='UNDER_INVESTIGATION'){ b.push(<button key="rev" className="ghost" onClick={()=>act(r.id,'/review')}>Review</button>,<button key="doc" className="ghost" onClick={()=>act(r.id,'/request-documents',{reason:'Provide supporting documents'})}>Req Docs</button>); }
    if(canHandle&&s==='PENDING_DOCUMENTS') b.push(<button key="rcv" className="ghost" onClick={()=>act(r.id,'/documents-received')}>Docs Received</button>);
    if(canHandle&&(s==='UNDER_REVIEW'||s==='UNDER_INVESTIGATION')){ b.push(<button key="apr" className="ghost" onClick={()=>act(r.id,'/approve',{approvedAmount:r.amountClaimed,reason:'Approved in sandbox'})}>Approve</button>,<button key="rej" className="ghost" onClick={()=>act(r.id,'/reject',{reason:'Insufficient evidence'})}>Reject</button>); }
    if(s==='APPROVED'&&hasRole('SUPER_ADMIN','COMPANY_ADMIN','FINANCE_OFFICER')) b.push(<button key="set" className="ghost" onClick={()=>act(r.id,'/settle')}>Settle</button>);
    if((s==='SETTLED'||s==='REJECTED')&&canHandle) b.push(<button key="cls" className="ghost" onClick={()=>act(r.id,'/close')}>Close</button>);
    return b;
  };
  return <div className="page"><div className="head"><h2>Claims</h2></div><Msg msg={msg} err={err}/>
    {canSubmit&&<form className="glass card" onSubmit={submit} style={{marginBottom:16,display:'grid',gridTemplateColumns:'repeat(6,1fr) auto',gap:10,alignItems:'end'}}>
      <label>Policy ID<input value={f.policyId} onChange={e=>setF({...f,policyId:e.target.value})}/></label>
      <label>Category<input value={f.claimCategory} onChange={e=>setF({...f,claimCategory:e.target.value})}/></label>
      <label>Amount<input value={f.amountClaimed} onChange={e=>setF({...f,amountClaimed:e.target.value})}/></label>
      <label>Incident Date<input value={f.incidentDate} onChange={e=>setF({...f,incidentDate:e.target.value})}/></label>
      <label>Location<input value={f.incidentLocation} onChange={e=>setF({...f,incidentLocation:e.target.value})}/></label>
      <label>Description<input value={f.description} onChange={e=>setF({...f,description:e.target.value})}/></label><button type="submit">Submit</button></form>}
    <Table cols={[{k:'claimNumber',l:'Claim #'},{k:'status',l:'Status'},{k:'amountClaimed',l:'Amount'},{k:'amountApproved',l:'Approved'},{k:'duplicateIndicator',l:'Duplicate'}]} rows={rows} actions={actions}/></div>;
}

function Customers(){
  const {auth}=useAuth();
  const canCreate=!!auth?.roles.some(r=>['SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','AGENT'].includes(r));
  const {data,err,load}=useAsync<any[]>(()=>get<any>('/customers').then(d=>d.content||d.items||[]),[]);
  const [msg,setMsg]=useState(''); const [e2,setE2]=useState('');
  const [f,setF]=useState({firstName:'Demo',lastName:'Customer',email:'demo.customer@insuretechx.local',phone:'5550001111',city:'NYC',country:'USA'});
  const create=async(e:any)=>{e.preventDefault(); setMsg(''); setE2(''); try{ await post('/customers',f); setMsg('Customer created'); load(); }catch(x:any){setE2(x?.response?.data?.message||'Failed');}};
  return <div className="page"><div className="head"><h2>Customers</h2></div><Msg msg={msg} err={err||e2}/>
    {canCreate&&<form className="glass card" onSubmit={create} style={{marginBottom:16,display:'grid',gridTemplateColumns:'repeat(6,1fr)',gap:10}}>
      {Object.entries(f).map(([k,v])=><label key={k}>{k}<input value={v} onChange={e=>setF({...f,[k]:e.target.value})}/></label>)}
      <div style={{display:'flex',alignItems:'end'}}><button type="submit">Create</button></div></form>}
    <Table cols={[{k:'id',l:'ID'},{k:'firstName',l:'First'},{k:'lastName',l:'Last'},{k:'email',l:'Email'},{k:'verificationStatus',l:'Verification'}]} rows={data||[]}/>
  </div>;
}

function Underwriting(){
  const {auth}=useAuth();
  const {data,err,load}=useAsync<any[]>(()=>get<any>('/underwriting').then(d=>d.content||d.items||[]),[]);
  const [msg,setMsg]=useState(''); const [e2,setE2]=useState(''); const [policyId,setPolicyId]=useState('');
  const hasRole=(...roles:string[])=>!!auth?.roles.some(r=>roles.includes(r));
  const canOpen=hasRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','UNDERWRITER');
  const canAssign=hasRole('UNDERWRITER');
  const canDecide=hasRole('SUPER_ADMIN','COMPANY_ADMIN','UNDERWRITER');
  const run=async(fn:()=>Promise<any>)=>{setMsg('');setE2(''); try{ await fn(); setMsg('Updated'); load(); }catch(x:any){setE2(x?.response?.data?.message||'Failed');}};
  const open=async(e:any)=>{e.preventDefault(); await run(()=>post(`/underwriting/policy/${policyId}/open`));};
  const act=(id:number,action:string,body?:any)=>run(()=>http.patch(`/underwriting/${id}/${action}`,body||{}));
  return <div className="page"><div className="head"><h2>Underwriting</h2></div><Msg msg={msg} err={err||e2}/>
    {canOpen&&<form className="glass card" onSubmit={open} style={{marginBottom:16,display:'flex',gap:10,alignItems:'end'}}>
      <label>Policy ID<input value={policyId} onChange={e=>setPolicyId(e.target.value)} placeholder="policy to open"/></label><button type="submit">Open Case</button></form>}
    <Table cols={[{k:'caseNumber',l:'Case #'},{k:'policyId',l:'Policy'},{k:'status',l:'Status'},{k:'riskScore',l:'Risk'},{k:'riskCategory',l:'Category'},{k:'documentsVerified',l:'Docs'}]} rows={data||[]} actions={r=><>
      {(r.status==='PENDING'||r.status==='IN_REVIEW')&&canAssign&&<button className="ghost" onClick={()=>act(r.id,'assign',{underwriterId:auth?.userId})}>Assign</button>}
      {r.status==='PENDING'&&canDecide&&<button className="ghost" onClick={()=>act(r.id,'start-review')}>Start</button>}
      {(r.status==='PENDING'||r.status==='IN_REVIEW')&&canDecide&&<button className="ghost" onClick={()=>act(r.id,'documents',{documentsVerified:true,notes:'Documents verified via UI'})}>Verify Docs</button>}
      {r.status==='IN_REVIEW'&&canDecide&&<><button className="ghost" onClick={()=>act(r.id,'decision',{decision:'APPROVE',reason:'Approved with standard terms'})}>Approve</button><button className="ghost" onClick={()=>act(r.id,'decision',{decision:'REJECT',reason:'Risk too high'})}>Reject</button></>}
    </>}/></div>;
}

function Payments(){
  const {auth}=useAuth(); const isCustomer=auth?.roles.includes('CUSTOMER')||false;
  const canSettle=!!auth?.roles.some(r=>['SUPER_ADMIN','COMPANY_ADMIN','FINANCE_OFFICER'].includes(r));
  const paymentsPath=isCustomer&&auth?.customerId?`/payments/customer/${auth.customerId}`:'/payments';
  const canPay=!!auth?.roles.some(r=>['SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','FINANCE_OFFICER','CUSTOMER'].includes(r));
  const {data,err,load}=useAsync<any[]>(()=>get<any[]>(paymentsPath),[paymentsPath]);
  const {data:setts,load:loadSetts}=useAsync<any[]>(()=>isCustomer?Promise.resolve([]):get<any[]>('/payments/settlements'),[isCustomer]);
  const {data:myPolicies}=useAsync<any[]>(()=>isCustomer?get<any[]>('/policies/mine'):Promise.resolve([]),[isCustomer]);
  const [msg,setMsg]=useState(''); const [e2,setE2]=useState('');
  const [p,setP]=useState({policyId:'',amount:'500',method:'CARD',remarks:'Premium payment'});
  const effectivePolicyId=p.policyId||(isCustomer?(myPolicies?.[0]?.id?String(myPolicies[0].id):''):'1');
  const pay=async(e:any)=>{e.preventDefault(); setMsg(''); setE2(''); try{ await post('/payments/premium',{policyId:Number(effectivePolicyId),amount:Number(p.amount),method:p.method,remarks:p.remarks}); setMsg('Premium payment simulated'); load(); }catch(x:any){setE2(x?.response?.data?.message||'Failed');}};
  const settleAction=async(id:number,action:string)=>{setMsg('');setE2(''); try{ await (action==='approve'?http.patch(`/payments/settlements/${id}/approve`):post(`/payments/settlements/${id}/pay`)); setMsg('Settlement updated'); load(); loadSetts(); }catch(x:any){setE2(x?.response?.data?.message||'Failed');}};
  return <div className="page"><div className="head"><h2>Payments</h2></div><Msg msg={msg} err={err||e2}/>
    {canPay&&<form className="glass card" onSubmit={pay} style={{marginBottom:16,display:'grid',gridTemplateColumns:'repeat(4,1fr) auto',gap:10,alignItems:'end'}}>
      {isCustomer
        ? <label>policyId<select value={effectivePolicyId} onChange={e=>setP({...p,policyId:e.target.value})}>{(myPolicies||[]).map((x:any)=><option key={x.id} value={x.id}>{x.policyNumber} ({x.status})</option>)}{!(myPolicies||[]).length&&<option value="">No policies</option>}</select></label>
        : <label>policyId<input value={p.policyId} placeholder="1" onChange={e=>setP({...p,policyId:e.target.value})}/></label>}
      {['amount','method','remarks'].map(k=><label key={k}>{k}<input value={(p as any)[k]} onChange={e=>setP({...p,[k]:e.target.value})}/></label>)}<button type="submit">Pay Premium</button></form>}
    <h3>Payments</h3><Table cols={[{k:'paymentReference',l:'Payment #'},{k:'status',l:'Status'},{k:'amount',l:'Amount'},{k:'paymentType',l:'Purpose'},{k:'method',l:'Method'}]} rows={data||[]}/>
    {!isCustomer&&<><h3 style={{marginTop:16}}>Settlements</h3><Table cols={[{k:'id',l:'ID'},{k:'claimId',l:'Claim'},{k:'approvalStatus',l:'Status'},{k:'amount',l:'Amount'}]} rows={setts||[]} actions={r=>canSettle?<><button className="ghost" onClick={()=>settleAction(r.id,'approve')}>Approve</button><button className="ghost" onClick={()=>settleAction(r.id,'pay')}>Pay</button></>:<span className="muted">View only</span>}/></>}</div>;
}

function Risk(){
  const {auth}=useAuth();
  const hasRole=(...roles:string[])=>!!auth?.roles.some(r=>roles.includes(r));
  const canRule=hasRole('SUPER_ADMIN','COMPANY_ADMIN');
  const canAssess=hasRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','UNDERWRITER','CLAIMS_OFFICER');
  const {data,err,load}=useAsync<any[]>(()=>get<any[]>('/risk/rules'),[]);
  const [msg,setMsg]=useState(''); const [e2,setE2]=useState('');
  const [f,setF]=useState({code:'RULE_UI',name:'UI Rule',appliesTo:'CLAIM',conditionType:'CLAIM_AMOUNT_ABOVE',threshold:'1000',points:'10',enabled:true,description:'Demo rule'});
  const [assess,setAssess]=useState({entityType:'CLAIM',entityId:'1',claimCount12m:'1',duplicateClaimIndicator:false,claimAmount:'1000',policySumInsured:'100000',customerAge:'35',missingDocuments:'0',daysToExpiry:'180',priorRejections:'0',manualReviewFlag:false});
  const [result,setResult]=useState<any>(null);
  const create=async(e:any)=>{e.preventDefault(); setMsg('');setE2(''); try{ await post('/risk/rules',{...f,threshold:Number(f.threshold),points:Number(f.points),enabled:!!f.enabled}); setMsg('Rule saved'); load(); }catch(x:any){setE2(x?.response?.data?.message||'Failed');}};
  const runAssess=async(e:any)=>{e.preventDefault(); setMsg('');setE2(''); try{ const r=await post('/risk/assess',{entityType:assess.entityType,entityId:Number(assess.entityId),claimCount12m:Number(assess.claimCount12m),duplicateClaimIndicator:assess.duplicateClaimIndicator,claimAmount:Number(assess.claimAmount),policySumInsured:Number(assess.policySumInsured),customerAge:Number(assess.customerAge),missingDocuments:Number(assess.missingDocuments),daysToExpiry:Number(assess.daysToExpiry),priorRejections:Number(assess.priorRejections),manualReviewFlag:assess.manualReviewFlag}); setResult(r); setMsg('Assessment complete (advisory)'); }catch(x:any){setE2(x?.response?.data?.message||'Failed');}};
  return <div className="page"><div className="head"><h2>Risk Rules & Assessment</h2></div><Msg msg={msg} err={err||e2}/>
    <div className="grid two">{canRule&&<form className="glass card" onSubmit={create} style={{display:'grid',gridTemplateColumns:'repeat(2,1fr)',gap:10}}>
      <h3 style={{gridColumn:'1/-1'}}>Create Rule</h3>
      {['code','name','appliesTo','conditionType','threshold','points','description'].map(k=><label key={k}>{k}<input value={(f as any)[k]} onChange={e=>setF({...f,[k]:e.target.value})}/></label>)}
      <label style={{display:'flex',alignItems:'center',gap:8}}><input type="checkbox" checked={f.enabled} onChange={e=>setF({...f,enabled:e.target.checked})}/>enabled</label>
      <div style={{display:'flex',alignItems:'end'}}><button type="submit">Save Rule</button></div></form>}
      {canAssess&&<form className="glass card" onSubmit={runAssess} style={{display:'grid',gridTemplateColumns:'repeat(2,1fr)',gap:10}}>
      <h3 style={{gridColumn:'1/-1'}}>Run Assessment</h3>
      {['entityType','entityId','claimCount12m','claimAmount','policySumInsured','customerAge','missingDocuments','daysToExpiry','priorRejections'].map(k=><label key={k}>{k}<input value={(assess as any)[k]} onChange={e=>setAssess({...assess,[k]:e.target.value})}/></label>)}
      <label style={{display:'flex',alignItems:'center',gap:8}}><input type="checkbox" checked={assess.duplicateClaimIndicator} onChange={e=>setAssess({...assess,duplicateClaimIndicator:e.target.checked})}/>duplicate claim</label>
      <label style={{display:'flex',alignItems:'center',gap:8}}><input type="checkbox" checked={assess.manualReviewFlag} onChange={e=>setAssess({...assess,manualReviewFlag:e.target.checked})}/>manual review</label>
      <div style={{display:'flex',alignItems:'end'}}><button type="submit">Assess</button></div>
      {result && <div style={{gridColumn:'1/-1'}} className="hint">Score: {result.score} | {result.category} | {result.explanation}</div>}</form>}</div>
    <div style={{marginTop:16}}><Table cols={[{k:'code',l:'Code'},{k:'name',l:'Name'},{k:'appliesTo',l:'Applies To'},{k:'conditionType',l:'Condition'},{k:'threshold',l:'Threshold'},{k:'points',l:'Points'},{k:'enabled',l:'Enabled'}]} rows={data||[]}/></div></div>;
}

function Documents(){
  const {auth}=useAuth(); const isCustomer=auth?.roles.includes('CUSTOMER')||false;
  const [ownerType,setOwnerType]=useState(isCustomer?'CUSTOMER':'POLICY');
  const [ownerId,setOwnerId]=useState(auth?.customerId?.toString()||'');
  const [category,setCategory]=useState('OTHER'); const [notes,setNotes]=useState('');
  const [docs,setDocs]=useState<any[]>([]); const [err,setErr]=useState(''); const [msg,setMsg]=useState('');
  const [file,setFile]=useState<File|null>(null);
  const load=()=>{ if(!ownerType||!ownerId){setDocs([]);return;} get<any[]>(`/documents?ownerType=${encodeURIComponent(ownerType)}&ownerId=${encodeURIComponent(ownerId)}`).then(setDocs).catch(e=>setErr(e?.response?.data?.message||'Failed')); };
  useEffect(()=>{ if(!ownerType||!ownerId) return; let alive=true; get<any[]>(`/documents?ownerType=${encodeURIComponent(ownerType)}&ownerId=${encodeURIComponent(ownerId)}`).then(d=>{ if(alive) setDocs(d); }).catch(e=>{ if(alive) setErr(e?.response?.data?.message||'Failed'); }); return ()=>{ alive=false; }; },[ownerType,ownerId]);
  const visibleDocs=(!ownerType||!ownerId)?[]:docs;
  const upload=async(e:any)=>{e.preventDefault(); if(!file){setErr('Choose a file to upload');return;} setMsg(''); setErr(''); const fd=new FormData(); fd.append('file',file); fd.append('ownerType',ownerType); fd.append('ownerId',ownerId); fd.append('category',category); if(notes) fd.append('notes',notes); try{ await http.post('/documents/upload', fd, {headers:{'Content-Type':'multipart/form-data'}}); setMsg('Uploaded'); setFile(null); setNotes(''); load(); }catch(x:any){setErr(x?.response?.data?.message||'Upload failed');}};
  const download=async(id:number,name:string)=>{ const r=await http.get(`/documents/${id}/download`,{responseType:'blob'}); const url=URL.createObjectURL(r.data); const a=document.createElement('a'); a.href=url; a.download=name||'document'; a.click(); URL.revokeObjectURL(url); };
  const categories=['IDENTITY_PROOF','ADDRESS_PROOF','INCOME_PROOF','MEDICAL_RECORD','POLICY_DOCUMENT','CLAIM_EVIDENCE','INSPECTION_REPORT','OTHER'];
  return <div className="page"><div className="head"><h2>Documents</h2></div><Msg msg={msg} err={err}/>
    <form className="glass card" onSubmit={upload} style={{marginBottom:16,display:'grid',gridTemplateColumns:'repeat(6,1fr) auto',gap:10,alignItems:'end'}}>
      <label>Owner Type<select value={ownerType} onChange={e=>setOwnerType(e.target.value)}>{['CUSTOMER','POLICY','CLAIM'].map(t=><option key={t} value={t}>{t}</option>)}</select></label>
      <label>Owner ID<input value={ownerId} onChange={e=>setOwnerId(e.target.value)} placeholder={isCustomer?'your customer id':'owner id'}/></label>
      <label>Category<select value={category} onChange={e=>setCategory(e.target.value)}>{categories.map(c=><option key={c} value={c}>{c}</option>)}</select></label>
      <label>Notes<input value={notes} onChange={e=>setNotes(e.target.value)}/></label>
      <label>File<input type="file" onChange={e=>setFile(e.target.files?.[0]||null)}/></label><button type="submit">Upload</button></form>
    <Table cols={[{k:'id',l:'ID'},{k:'name',l:'Name'},{k:'category',l:'Category'},{k:'contentType',l:'Type'},{k:'reviewStatus',l:'Status'},{k:'createdAt',l:'Created'}]} rows={visibleDocs} actions={r=><button className="ghost" onClick={()=>download(r.id,r.name)}>Download</button>}/></div>;
}

function Notifications(){
  const {auth}=useAuth(); const [rows,setRows]=useState<any[]>([]); const [err,setErr]=useState('');
  const load=useCallback(()=>get<any[]>('/notifications').then(setRows).catch(e=>setErr(e?.response?.data?.message||'Failed')),[]);
  useEffect(()=>{ load(); let stomp:any; (async()=>{ try { const {Client}=await import('@stomp/stompjs'); const Sock=(await import('sockjs-client' as any)).default as any; stomp=new Client({webSocketFactory:()=>new Sock('/ws'), reconnectDelay:5000, onConnect:()=>{ stomp.subscribe('/topic/notifications',()=>load()); if(auth?.username) stomp.subscribe('/user/queue/notifications',()=>load()); }}); stomp.activate(); } catch {} })();
    const t=setInterval(load,15000); return ()=>{clearInterval(t); try{stomp?.deactivate();}catch{}}; },[load,auth?.username]);
  const read=async(id:number)=>{ await http.patch(`/notifications/${id}/read`,{}); load(); };
  const readAll=async()=>{ await http.patch('/notifications/read-all',{}); load(); };
  return <div className="page"><div className="head"><h2>Notifications</h2><div style={{display:'flex',gap:8,alignItems:'center'}}><span className="muted">Live WS + 15s fallback</span><button className="ghost" onClick={readAll}>Mark all read</button></div></div>{err&&<div className="err">{err}</div>}
    <Table cols={[{k:'title',l:'Title'},{k:'type',l:'Type'},{k:'message',l:'Message'},{k:'createdAt',l:'Created'},{k:'readAt',l:'Read At'}]} rows={rows.map(r=>({...r,readAt:r.readAt||'-'}))} actions={r=>!r.readAt||r.readAt==='-'?<button className="ghost" onClick={()=>read(r.id)}>Mark read</button>:<span className="muted">Read</span>}/></div>;
}


function Portal(){
  const {data,err}=useAsync<any>(()=>get<any>('/analytics/customer-dashboard'),[]);
  return <div className="page"><div className="head"><h2>Customer Portal</h2></div>{err&&<div className="err">{err}</div>}
    {data && <div className="grid stats"><Stat label="My Policies" value={data.totalPolicies}/><Stat label="Active" value={data.activePolicies}/><Stat label="My Claims" value={data.totalClaims}/><Stat label="Premium" value={`$${data.totalPremiumVolume}`}/></div>}
    <div className="grid two"><div className="glass card"><h3>Quick Links</h3><p className="muted">Use Policies to apply/renew, Claims to submit/track, Documents to upload KYC/supporting files, Payments for premium sandbox payments.</p></div>
    <div className="glass card"><h3>Simulation Notice</h3><p className="muted">All risk scores, premiums, and payments are sandbox simulations for demonstration only. No real insurer quotation or bank transfer occurs.</p></div></div></div>;
}

function Audit(){
  const {data,err}=useAsync<any>(()=>get<any>('/audit?size=50'),[]);
  const rows=(data?.content||[]).map((a:any)=>({id:a.id,actor:a.actor,action:a.action,entityType:a.entityType,entityId:a.entityId,occurredAt:a.occurredAt,details:String(a.details||'').slice(0,90)}));
  return <div className="page"><div className="head"><h2>Audit Logs</h2></div>{err&&<div className="err">{err}</div>}<Table cols={[{k:'occurredAt',l:'Time'},{k:'actor',l:'Actor'},{k:'action',l:'Action'},{k:'entityType',l:'Entity'},{k:'entityId',l:'ID'},{k:'details',l:'Details'}]} rows={rows}/></div>;
}

function Investigations(){
  const {auth}=useAuth();
  const hasRole=(...roles:string[])=>!!auth?.roles.some(r=>roles.includes(r));
  const canAct=hasRole('SUPER_ADMIN','COMPANY_ADMIN','CLAIMS_OFFICER');
  const canOpen=canAct;
  const [rows,setRows]=useState<any[]>([]); const [sel,setSel]=useState<any|null>(null); const [check,setCheck]=useState<any[]>([]); const [notes,setNotes]=useState<any[]>([]); const [msg,setMsg]=useState(''); const [err,setErr]=useState(''); const [claimId,setClaimId]=useState(''); const [note,setNote]=useState('');
  const load=()=>get<any[]>('/investigations').then(setRows).catch(e=>setErr(e?.response?.data?.message||'Failed'));
  const loadDetail=async(id:number)=>{ const d=await get<any>(`/investigations/${id}`); setSel(d); setCheck(await get<any[]>(`/investigations/${id}/checklist`)); setNotes(await get<any[]>(`/investigations/${id}/notes`)); };
  useEffect(()=>{load();},[]);
  const open=async()=>{ setMsg('');setErr(''); try{ await post(`/investigations/claim/${claimId}/open`); setMsg('Opened'); load(); }catch(e:any){setErr(e?.response?.data?.message||'Failed');}};
  const act=async(id:number,action:string,body?:any)=>{ setMsg('');setErr(''); try{ await http.patch(`/investigations/${id}/${action}`,body); setMsg('Updated'); load(); if(sel?.id===id) await loadDetail(id);}catch(e:any){setErr(e?.response?.data?.message||'Failed');}};
  const addNote=async()=>{ if(!sel) return; await post(`/investigations/${sel.id}/notes`,{note}); setNote(''); loadDetail(sel.id); };
  return <div className="page"><div className="head"><h2>Investigations</h2></div><Msg msg={msg} err={err}/>
    {canOpen&&<div className="glass card" style={{marginBottom:16,display:'flex',gap:10,alignItems:'end'}}><label>Claim ID<input value={claimId} onChange={e=>setClaimId(e.target.value)}/></label><button onClick={open}>Open Investigation</button></div>}
    <Table cols={[{k:'caseNumber',l:'Case #'},{k:'claimId',l:'Claim'},{k:'status',l:'Status'},{k:'decision',l:'Decision'}]} rows={rows} actions={r=><>
      <button className="ghost" onClick={()=>loadDetail(r.id)}>View</button>
      {canAct&&r.status==='OPEN'&&<button className="ghost" onClick={()=>act(r.id,'start')}>Start</button>}
      {canAct&&r.status==='IN_PROGRESS'&&<><button className="ghost" onClick={()=>act(r.id,'decision',{decision:'APPROVE'})}>Approve</button><button className="ghost" onClick={()=>act(r.id,'decision',{decision:'REJECT'})}>Reject</button></>}
    </>}/>
    {sel && <div className="glass card" style={{marginTop:16}}><h3>Investigation {sel.caseNumber} (Claim {sel.claimId})</h3>
      <div className="muted">Status: {sel.status} | Decision: {sel.decision||'-'} | Findings: {sel.findings||'-'}</div>
      {canAct&&<div style={{display:'flex',gap:8,margin:'10px 0'}}><button className="ghost" onClick={()=>act(sel.id,'findings',{findings:'Reviewed evidence in sandbox',recommendation:'Proceed per policy terms'})}>Save Findings</button></div>}
      <h4>Checklist</h4><ul>{check.map(c=><li key={c.id}><label><input type="checkbox" disabled={!canAct} checked={!!c.completed} onChange={e=>http.patch(`/investigations/${sel.id}/checklist/${c.id}`,{completed:e.target.checked,notes:c.notes||''}).then(()=>loadDetail(sel.id))}/> {c.item}</label></li>)}{!check.length&&<li className="muted">No items</li>}</ul>
      <h4>Notes</h4>{canAct&&<div style={{display:'flex',gap:8}}><input value={note} onChange={e=>setNote(e.target.value)} placeholder="Add note"/><button className="ghost" onClick={addNote}>Add</button></div>}
      <ul>{notes.map(n=><li key={n.id}>{n.createdAt}: {n.note}</li>)}</ul>
    </div>}
  </div>;
}

export default function App(){
  return <AuthProvider><BrowserRouter><Shell><Routes>
    <Route path="/login" element={<Login/>}/>
    <Route path="/dashboard" element={<Guard><Dashboard/></Guard>}/>
    <Route path="/products" element={<Guard roles={['SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','AGENT']}><Products/></Guard>}/>
    <Route path="/policies" element={<Guard><Policies/></Guard>}/>
    <Route path="/claims" element={<Guard><Claims/></Guard>}/>
    <Route path="/customers" element={<Guard roles={['SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','AGENT','UNDERWRITER','CLAIMS_OFFICER','FINANCE_OFFICER','AUDITOR']}><Customers/></Guard>}/>
    <Route path="/underwriting" element={<Guard roles={['SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','UNDERWRITER']}><Underwriting/></Guard>}/>
    <Route path="/payments" element={<Guard roles={['SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','FINANCE_OFFICER','CLAIMS_OFFICER','AUDITOR','CUSTOMER']}><Payments/></Guard>}/>
    <Route path="/risk" element={<Guard roles={['SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','UNDERWRITER','CLAIMS_OFFICER','AUDITOR']}><Risk/></Guard>}/>
    <Route path="/documents" element={<Guard><Documents/></Guard>}/>
    <Route path="/notifications" element={<Guard><Notifications/></Guard>}/>
    <Route path="/portal" element={<Guard roles={['CUSTOMER']}><Portal/></Guard>}/>
    <Route path="/audit" element={<Guard roles={['SUPER_ADMIN','COMPANY_ADMIN','AUDITOR']}><Audit/></Guard>}/>
    <Route path="/investigations" element={<Guard roles={['SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','CLAIMS_OFFICER','AUDITOR']}><Investigations/></Guard>}/>
    <Route path="*" element={<Navigate to="/dashboard" replace/>}/>
  </Routes></Shell></BrowserRouter></AuthProvider>;
}



