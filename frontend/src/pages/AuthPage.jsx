import { useState } from 'react'
import { Link, useNavigate, useLocation } from 'react-router-dom'
import { Sparkles } from 'lucide-react'
import { useAuth } from '../context/AuthContext'

export default function AuthPage({ mode='login' }) {
  const isRegister=mode==='register', {login,register,enterGuestMode}=useAuth(), navigate=useNavigate(), location=useLocation()
  const [name,setName]=useState(''),[email,setEmail]=useState(''),[password,setPassword]=useState(''),[error,setError]=useState(''),[busy,setBusy]=useState(false)
  const submit=async e=>{e.preventDefault();setError('');setBusy(true);try{if(isRegister)await register(name,email,password);else await login(email,password);navigate(location.state?.from || '/',{replace:true})}catch(err){const status=err.response?.status;setError(err.response?.data?.message || (status ? `Request failed (HTTP ${status}). Please refresh and try again.` : 'Could not connect. Make sure your local Veylume backend and Ollama are running.'))}finally{setBusy(false)}}
  const startGuest=()=>{enterGuestMode();navigate('/',{replace:true})}
  const isGitHubPages=typeof window!=='undefined'&&window.location.hostname.endsWith('github.io')
  const liveAppUrl=import.meta.env.VITE_LIVE_APP_URL||''
  return <main className="auth-shell"><div className="auth-glow"/><div className="auth-card">
    <div className="auth-brand"><span className="brand-mark">;)</span><span className="brand-text"><span>Veylume</span><small className="brand-by">by Meharish</small></span></div>
    {isGitHubPages&&liveAppUrl&&<div className="live-app-banner"><strong>Use the live server:</strong><a href={liveAppUrl} className="live-app-link">Open FraudGPT Login ↗</a><small>GitHub Pages cannot share secure login cookies cross-site with the Mac backend.</small></div>}
    <div className="auth-about">
      <p>Your private AI assistant powered by local Ollama models — chat, code, analyze files (PDF, DOCX, ZIP), and use Tamil or English voice.</p>
      <div className="auth-pills">
        <span>Local AI</span>
        <span>Tamil &amp; Tanglish</span>
        <span>Private Chats</span>
        <span>Files &amp; ZIP</span>
      </div>
    </div>
    <button type="button" className="guest-btn guest-btn-cta" onClick={startGuest} disabled={busy}>Try now — no account</button>
    <div className="guest-note">Guest chats are temporary and deleted once you close this session.</div>
    <div className="auth-divider"><span>or sign in for saved history</span></div>
    <div className="auth-icon"><Sparkles size={20}/></div><h1>{isRegister?'Create your space':'Welcome back'}</h1><p className="auth-sub">{isRegister?'Keep your own private chats, projects and uploads.':'Pick up where your ideas left off.'}</p>
    <form onSubmit={submit}>{isRegister&&<label>Your name<input value={name} onChange={e=>setName(e.target.value)} placeholder="Your name" required/></label>}<label>Email address<input type="email" value={email} onChange={e=>setEmail(e.target.value)} placeholder="you@example.com" required/></label><label>Password<input type="password" value={password} onChange={e=>setPassword(e.target.value)} placeholder="At least 8 characters" minLength="8" maxLength="72" required/></label>
    {isRegister&&<div className="password-note">Keep your password safe. Password recovery is not available yet — if you lose it, you won&apos;t be able to sign in again.</div>}
    {error&&<div className="form-error">{error}</div>}<button className="primary-btn auth-submit" disabled={busy}>{busy?'Please wait…':isRegister?'Create account':'Sign in'}</button></form>
    <div className="auth-switch">{isRegister?'Already have an account?':'New to FraudGPT?'} <Link to={isRegister?'/login':'/register'}>{isRegister?'Sign in':'Create an account'}</Link></div>
    <div className="auth-foot">100% local open-source AI workspace powered by Ollama.</div>
  </div></main>
}
