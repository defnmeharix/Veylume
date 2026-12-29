import { useEffect, useRef, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { Code2, Languages, Lightbulb, LogIn, PenLine, RotateCcw, Sparkles } from 'lucide-react'
import { useAuth } from '../context/AuthContext'
import { guestApi } from '../services/api'
import MessageBubble from '../components/MessageBubble'
import ChatInput from '../components/ChatInput'

const GUEST_PROMPTS = [
  { icon: Languages, title: 'Try in Tanglish', text: 'Enakku Spring Boot na enna nu simple ah Tanglish la explain pannu' },
  { icon: Lightbulb, title: 'Brainstorm an idea', text: 'Give me 3 portfolio project ideas using React and Java' },
  { icon: Code2, title: 'Write code', text: 'Write a clean Python function to check if a word is a palindrome' },
  { icon: PenLine, title: 'Draft a message', text: 'Write a short polite message asking for a project deadline update' },
]

export default function GuestWorkspace() {
  const { exitGuestMode } = useAuth()
  const navigate = useNavigate()
  const [messages, setMessages] = useState([])
  const [models, setModels] = useState([])
  const [selectedModel, setSelectedModel] = useState('')
  const [language, setLanguage] = useState('ta-IN')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const streamAbortRef = useRef(null)
  const scrollAnchorRef = useRef(null)

  useEffect(() => {
    let active = true
    guestApi.models()
      .then(({ data }) => {
        if (!active) return
        const available = Array.isArray(data?.models) ? data.models : []
        setModels(available)
        setSelectedModel(data?.defaultModel || available[0] || '')
      })
      .catch(() => {
        if (active) setError('Could not load available AI models right now.')
      })
    return () => {
      active = false
      window.speechSynthesis?.cancel()
      streamAbortRef.current?.abort()
    }
  }, [])

  useEffect(() => {
    scrollAnchorRef.current?.scrollIntoView({ behavior: busy ? 'auto' : 'smooth' })
  }, [messages, busy])

  const stopResponse = () => {
    window.speechSynthesis?.cancel()
    if (streamAbortRef.current) {
      streamAbortRef.current.abort()
      streamAbortRef.current = null
    }
  }

  const send = async (content) => {
    if (busy) return
    setError('')

    const userMessage = { id: `guest-u-${Date.now()}`, role: 'user', content }
    const assistantId = `guest-a-${Date.now()}`
    const historyPayload = [...messages, userMessage]
      .filter((item) => item.content && (item.role === 'user' || item.role === 'assistant'))
      .slice(-20)
      .map(({ role, content: text }) => ({ role, content: text.slice(0, 4000) }))

    setMessages((current) => [
      ...current,
      userMessage,
      { id: assistantId, role: 'assistant', content: '' },
    ])
    setBusy(true)

    const controller = new AbortController()
    streamAbortRef.current = controller

    try {
      await guestApi.stream(
        {
          messages: historyPayload,
          ...(selectedModel ? { modelName: selectedModel } : {}),
        },
        {
          signal: controller.signal,
          onToken: (token) => {
            setMessages((current) => current.map((message) =>
              message.id === assistantId
                ? { ...message, content: message.content + token }
                : message
            ))
          },
        }
      )
    } catch (requestError) {
      if (!(requestError.name === 'AbortError' || controller.signal.aborted)) {
        setError(requestError.message || 'The response could not be generated. Please try again.')
      }
      setMessages((current) => current.filter((message) =>
        message.id !== assistantId || message.content
      ))
    } finally {
      if (streamAbortRef.current === controller) streamAbortRef.current = null
      setBusy(false)
    }
  }

  const clearChat = () => {
    stopResponse()
    setMessages([])
    setError('')
  }

  const leaveGuest = () => {
    stopResponse()
    setMessages([])
    exitGuestMode()
    navigate('/login', { replace: true })
  }

  const handleVoiceCommand = (rawText) => {
    const command = String(rawText || '').trim().toLowerCase()
    if (['stop listening', 'கேட்பதை நிறுத்து', 'கேட்காமல் இரு'].includes(command)) return true
    if (['stop', 'cancel', 'நிறுத்து'].includes(command)) {
      if (busy) stopResponse()
      return true
    }
    if (['clear chat', 'new chat', 'புதிய அரட்டை', 'புதிய உரையாடல்'].includes(command)) {
      clearChat()
      return true
    }
    return false
  }

  return (
    <div className="guest-shell">
      <header className="topbar guest-topbar">
        <div className="brand">
          <span className="brand-mark">;)</span>
          <span className="brand-text">
            <span>Veylume</span>
            <small className="brand-by">by Meharish</small>
          </span>
        </div>
        <div className="guest-controls">
          <select
            className="guest-select"
            aria-label="Voice language"
            value={language}
            onChange={(event) => setLanguage(event.target.value)}
          >
            <option value="ta-IN">Tamil (ta-IN)</option>
            <option value="en-IN">Tanglish (en-IN)</option>
            <option value="en-US">English (en-US)</option>
          </select>
          {models.length > 0 && (
            <select
              className="guest-select"
              aria-label="Ollama model"
              value={selectedModel}
              onChange={(event) => setSelectedModel(event.target.value)}
              disabled={busy}
            >
              {models.map((model) => <option key={model} value={model}>{model}</option>)}
            </select>
          )}
          <button type="button" className="guest-header-btn" onClick={clearChat} disabled={messages.length === 0 && !busy} title="Clear temporary chat">
            <RotateCcw size={14} /><span>Clear</span>
          </button>
          <button type="button" className="guest-header-btn primary" onClick={leaveGuest}>
            <LogIn size={14} /><span>Sign in</span>
          </button>
        </div>
      </header>

      <div className="guest-banner" role="status">
        <strong>Guest mode:</strong> Your chats are temporary and will be deleted once you close this tab or leave guest mode.
      </div>

      <section className={`conversation ${messages.length === 0 ? 'conversation-empty' : ''}`}>
        {messages.length === 0 ? (
          <div className="welcome">
            <div className="welcome-copy">
              <div className="auth-icon"><Sparkles size={22} /></div>
              <h1>Try Veylume as a guest</h1>
              <p>Ask in English, தமிழ், or Tanglish — temporary session, no account required.</p>
            </div>
            <div className="suggestion-grid guest-suggestions">
              {GUEST_PROMPTS.map(({ icon: Icon, title, text }) => (
                <button className="suggestion-card" key={title} type="button" onClick={() => send(text)} disabled={busy}>
                  <Icon size={18} />
                  <strong>{title}</strong>
                  <span>{text}</span>
                </button>
              ))}
            </div>
          </div>
        ) : (
          <div className="message-list">
            {messages.map((message, index) => (
              <MessageBubble
                key={message.id}
                message={message}
                language={language}
                isStreaming={busy && index === messages.length - 1}
              />
            ))}
            {busy && <div className="typing"><span /><span /><span /> Veylume is thinking…</div>}
            <div className="scroll-anchor" ref={scrollAnchorRef} />
          </div>
        )}
      </section>

      {error && <div className="inline-error" role="alert">{error}<button onClick={() => setError('')}>Dismiss</button></div>}
      <ChatInput
        onSend={send}
        onStop={stopResponse}
        onVoiceCommand={handleVoiceCommand}
        busy={busy}
        model={selectedModel || 'Default model'}
        language={language}
        showUpload={false}
      />
    </div>
  )
}
