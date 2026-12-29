import { Bot, Check, Copy, Square, UserRound, Volume2 } from 'lucide-react'
import { useEffect, useRef, useState } from 'react'
import MarkdownText from './MarkdownText'

const TAMIL_SCRIPT_PATTERN = /[\u0B80-\u0BFF]/

function toSpeechText(markdown) {
  return String(markdown || '')
    .replace(/```[\s\S]*?```/g, ' code block omitted. ')
    .replace(/`([^`]+)`/g, '$1')
    .replace(/\[([^\]]+)\]\((https?:\/\/[^\s)]+)\)/g, '$1')
    .replace(/^[#>*_~-]+/gm, '')
    .replace(/[*_~]+/g, '')
    .replace(/\s+/g, ' ')
    .trim()
}

function findBestVoiceWithFallback(voices, targetLang, preferredName) {
  const prefix = targetLang.slice(0, 2).toLowerCase()
  const exactPreferred = preferredName
    ? voices.find((voice) => voice.name === preferredName
      && voice.lang.toLowerCase().startsWith(prefix))
    : null
  if (exactPreferred) return { voice: exactPreferred, fallback: null }

  const exactLang = voices.find((voice) => voice.lang.toLowerCase() === targetLang.toLowerCase())
  if (exactLang) return { voice: exactLang, fallback: null }

  const samePrefix = voices.find((voice) => voice.lang.toLowerCase().startsWith(prefix))
  if (samePrefix) return { voice: samePrefix, fallback: null }

  // Graceful fallback chain when Tamil/requested language voice isn't installed:
  // Prefer Indian English (en-IN) for Tamil/Tanglish pronunciation, then any English voice.
  if (prefix === 'ta') {
    const indianEnglish = voices.find((voice) => voice.lang.toLowerCase() === 'en-in')
      || voices.find((voice) => voice.lang.toLowerCase().startsWith('en-in'))
    if (indianEnglish) return { voice: indianEnglish, fallback: 'en-IN' }
    const anyEnglish = voices.find((voice) => voice.lang.toLowerCase().startsWith('en'))
    if (anyEnglish) return { voice: anyEnglish, fallback: anyEnglish.lang }
  }
  return { voice: null, fallback: 'default' }
}

export default function MessageBubble({
  message,
  language = 'ta-IN',
  voiceName = '',
  autoSpeak = false,
  isStreaming = false,
}) {
  const [copied, setCopied] = useState(false)
  const [speaking, setSpeaking] = useState(false)
  const [speechHint, setSpeechHint] = useState('')
  const autoSpokenRef = useRef(false)
  const role = String(message.role || '').toLowerCase()
  const isUser = role === 'user'
  const content = message.content ?? message.text ?? ''
  const speechSupported = typeof window !== 'undefined'
    && Boolean(window.speechSynthesis && window.SpeechSynthesisUtterance)

  const copyText = () => {
    navigator.clipboard?.writeText(content)
    setCopied(true)
    window.setTimeout(() => setCopied(false), 1500)
  }

  const stopSpeaking = () => {
    window.speechSynthesis?.cancel()
    setSpeaking(false)
  }

  const speak = () => {
    if (!speechSupported) return
    setSpeechHint('')
    const text = toSpeechText(content)
    if (!text) return
    window.speechSynthesis.cancel()

    const hasTamilScript = TAMIL_SCRIPT_PATTERN.test(text)
    const targetLang = hasTamilScript ? 'ta-IN' : (language === 'ta-IN' ? 'ta-IN' : language === 'en-IN' ? 'en-IN' : 'en-US')

    const startUtterance = () => {
      const voices = window.speechSynthesis.getVoices()
      const utterance = new SpeechSynthesisUtterance(text)
      const { voice, fallback } = findBestVoiceWithFallback(voices, targetLang, voiceName)
      utterance.lang = voice?.lang || targetLang
      if (voice) utterance.voice = voice
      if (fallback && targetLang.startsWith('ta')) {
        setSpeechHint(
          fallback === 'en-IN'
            ? 'No Tamil voice installed — using Indian English (en-IN) fallback. Add a Tamil voice in device settings for native pronunciation.'
            : 'No Tamil voice installed on this device — using fallback voice. On macOS/iOS, add a Tamil voice in Accessibility → Spoken Content, or try Chrome.'
        )
      }
      utterance.onstart = () => setSpeaking(true)
      utterance.onend = () => setSpeaking(false)
      utterance.onerror = () => setSpeaking(false)
      window.speechSynthesis.speak(utterance)
    }

    if (window.speechSynthesis.getVoices().length === 0) {
      let started = false
      const runOnce = () => {
        if (started) return
        started = true
        window.speechSynthesis.removeEventListener('voiceschanged', runOnce)
        startUtterance()
      }
      window.speechSynthesis.addEventListener('voiceschanged', runOnce)
      window.setTimeout(runOnce, 400)
    } else {
      startUtterance()
    }
  }

  useEffect(() => {
    if (autoSpeak && !isStreaming && !isUser && content && !autoSpokenRef.current) {
      autoSpokenRef.current = true
      speak()
    }
  }, [autoSpeak, isStreaming, isUser, content, language, voiceName])

  return (
    <div className={`message ${isUser ? 'message-user' : 'message-assistant'}`}>
      <div className={`message-avatar ${isUser ? 'user-avatar' : 'ai-avatar'}`}>
        {isUser ? <UserRound size={16} /> : <Bot size={17} />}
      </div>
      <div className="message-content">
        <div className="message-author">{isUser ? 'You' : 'Veylume'}</div>
        {isUser ? (
          <div className="message-text">{content}</div>
        ) : (
          <div className="message-text message-markdown">
            <MarkdownText content={content} />
          </div>
        )}
        {!isUser && content && (
          <div className="message-tools">
            <button
              className="copy-btn"
              onClick={copyText}
              title={copied ? 'Copied' : 'Copy response'}
              aria-label="Copy response"
            >
              {copied ? <Check size={14} /> : <Copy size={14} />}
              <span>{copied ? 'Copied' : 'Copy'}</span>
            </button>
            <button
              className="copy-btn"
              onClick={speaking ? stopSpeaking : speak}
              title={speaking ? 'Stop speaking' : 'Read response aloud (Tamil & English with smart fallback)'}
              aria-label={speaking ? 'Stop speaking' : 'Listen to response'}
              disabled={!speechSupported}
            >
              {speaking ? <Square size={12} fill="currentColor" /> : <Volume2 size={14} />}
              <span>{speaking ? 'Stop' : 'Listen'}</span>
            </button>
          </div>
        )}
        {speechHint && <p className="speech-hint" role="status">{speechHint}</p>}
      </div>
    </div>
  )
}
