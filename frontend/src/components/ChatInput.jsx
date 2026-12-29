import { useEffect, useRef, useState } from 'react'
import { ArrowUp, Mic, MicOff, Paperclip, Square } from 'lucide-react'

const MIC_GUIDE_SEEN_KEY = 'fraudgpt_mic_guide_seen'
const VOICE_LOCALE_KEY = 'fraudgpt_voice_locale'

function deniedHelpMessage() {
  const ua = typeof navigator !== 'undefined' ? navigator.userAgent : ''
  if (/iPhone|iPad|iPod/i.test(ua)) {
    return 'Microphone access is blocked. On iPhone/iPad, tap the Page Menu in the address bar → Website Settings → Microphone → Allow (or check Settings → Safari → Microphone).'
  }
  if (/Android/i.test(ua)) {
    return 'Microphone access is blocked. Tap the site settings/lock icon next to the URL → Permissions → Microphone → Allow, then reload.'
  }
  return 'Microphone access is blocked. Allow Microphone for this site in your browser address bar or System Settings, then reload.'
}

function normalizeVoiceLocale(lang) {
  if (lang === 'ta-IN' || lang === 'en-IN' || lang === 'en-US') return lang
  return 'ta-IN'
}

export default function ChatInput({
  onSend,
  onStop,
  onVoiceCommand,
  onUpload,
  onRemoveAttachment,
  attachments = [],
  attachmentUploading = false,
  busy,
  model,
  agentMode = false,
  enabledToolCount = 0,
  language = 'ta-IN',
  handsFree = false,
  voiceName = '',
  showUpload = true,
}) {
  const [value, setValue] = useState('')
  const [listening, setListening] = useState(false)
  const [interimText, setInterimText] = useState('')
  const [speechError, setSpeechError] = useState('')
  const [micPermission, setMicPermission] = useState('unknown')
  const [showMicGuide, setShowMicGuide] = useState(false)
  const [voiceLocale, setVoiceLocale] = useState(() => {
    try {
      const saved = localStorage.getItem(VOICE_LOCALE_KEY)
      if (saved === 'ta-IN' || saved === 'en-IN' || saved === 'en-US') return saved
    } catch {
      // Ignore storage errors
    }
    return normalizeVoiceLocale(language)
  })
  const textarea = useRef(null)
  const fileInputRef = useRef(null)
  const recognition = useRef(null)
  const handsFreeIntent = useRef(false)
  const transcript = useRef('')
  const speechSupported = typeof window !== 'undefined'
    && Boolean(window.SpeechRecognition || window.webkitSpeechRecognition)
  const isSecureContextOk = typeof window === 'undefined' || window.isSecureContext

  useEffect(() => {
    if (language === 'ta-IN' || language === 'en-IN' || language === 'en-US') {
      try {
        if (!localStorage.getItem(VOICE_LOCALE_KEY)) setVoiceLocale(language)
      } catch {
        setVoiceLocale(language)
      }
    }
  }, [language])

  useEffect(() => {
    if (typeof navigator === 'undefined' || !navigator.permissions?.query) return undefined
    let active = true
    let statusRef = null
    navigator.permissions.query({ name: 'microphone' })
      .then((status) => {
        if (!active) return
        statusRef = status
        setMicPermission(status.state)
        status.onchange = () => {
          if (active) setMicPermission(status.state)
        }
      })
      .catch(() => {})
    return () => {
      active = false
      if (statusRef) statusRef.onchange = null
    }
  }, [])

  const changeVoiceLocale = (next) => {
    setVoiceLocale(next)
    try {
      localStorage.setItem(VOICE_LOCALE_KEY, next)
    } catch {
      // Ignore storage errors
    }
  }

  const submit = () => {
    const text = value.trim()
    if (!text || busy) return
    onSend(text)
    setValue('')
    if (textarea.current) textarea.current.style.height = 'auto'
  }

  const requestMicrophoneAccess = async () => {
    if (typeof navigator === 'undefined' || !navigator.mediaDevices?.getUserMedia) {
      return true
    }
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true })
      stream.getTracks().forEach((track) => track.stop())
      setMicPermission('granted')
      try {
        localStorage.setItem(MIC_GUIDE_SEEN_KEY, '1')
      } catch {
        // Ignore storage errors
      }
      return true
    } catch (error) {
      const name = error?.name || ''
      if (name === 'NotAllowedError' || name === 'PermissionDeniedError') {
        setMicPermission('denied')
        setSpeechError(deniedHelpMessage())
      } else if (name === 'NotFoundError') {
        setSpeechError('No microphone was found on this device.')
      } else {
        setSpeechError('Could not access the microphone. Check browser permissions and try again.')
      }
      return false
    }
  }

  const beginRecognition = () => {
    const SpeechRecognition = window.SpeechRecognition || window.webkitSpeechRecognition
    if (!SpeechRecognition) {
      setSpeechError('Voice input is not supported in this browser. Open FraudGPT in Chrome or Safari.')
      return
    }

    setSpeechError('')
    setInterimText('')
    setShowMicGuide(false)
    handsFreeIntent.current = handsFree
    transcript.current = ''
    const instance = new SpeechRecognition()
    instance.lang = voiceLocale
    instance.continuous = handsFree
    instance.interimResults = true
    instance.maxAlternatives = 3
    instance.onresult = (event) => {
      let live = ''
      for (let index = event.resultIndex; index < event.results.length; index += 1) {
        const result = event.results[index]
        const bestText = result[0]?.transcript || ''
        if (result.isFinal) {
          transcript.current += ` ${bestText}`
        } else {
          live += bestText
        }
      }
      setInterimText(live.trim())
    }
    instance.onerror = (event) => {
      if (event.error === 'not-allowed' || event.error === 'service-not-allowed') {
        setMicPermission('denied')
        setSpeechError(deniedHelpMessage())
      } else if (event.error === 'audio-capture') {
        setSpeechError('No working microphone was detected on this device.')
      } else if (event.error === 'network') {
        setSpeechError('Browser speech service could not be reached. Check your internet connection.')
      } else if (event.error !== 'aborted' && event.error !== 'no-speech') {
        setSpeechError(`Speech recognition failed: ${event.error}.`)
      }
    }
    instance.onend = () => {
      setListening(false)
      setInterimText('')
      recognition.current = null
      const spokenText = transcript.current.trim()
      if (!spokenText) {
        if (handsFreeIntent.current && !busy) {
          window.setTimeout(() => beginRecognition(), 500)
        }
        return
      }

      if ([
        'stop listening',
        'கேட்பதை நிறுத்து',
        'கேட்காமல் இரு',
      ].includes(spokenText.toLowerCase().trim())) {
        handsFreeIntent.current = false
      }
      if (onVoiceCommand?.(spokenText)) return
      if (agentMode) {
        setValue('')
        onSend(spokenText)
      } else {
        setValue((current) => [current.trim(), spokenText].filter(Boolean).join(' '))
      }
      if (handsFreeIntent.current && !busy) {
        window.setTimeout(() => beginRecognition(), 250)
      }
    }

    recognition.current = instance
    try {
      instance.start()
      setListening(true)
    } catch (error) {
      recognition.current = null
      setSpeechError(error.message || 'Could not start speech recognition.')
      setListening(false)
    }
  }

  const handleMicClick = async () => {
    if (listening) {
      handsFreeIntent.current = false
      recognition.current?.stop()
      return
    }
    setSpeechError('')
    if (!isSecureContextOk) {
      setSpeechError('Voice commands require HTTPS. Open FraudGPT from the secure Tailscale URL.')
      return
    }
    if (!speechSupported) {
      setSpeechError('Voice input is not supported in this browser. Please open FraudGPT in Chrome or Safari.')
      return
    }

    let seenGuide = false
    try {
      seenGuide = localStorage.getItem(MIC_GUIDE_SEEN_KEY) === '1'
    } catch {
      seenGuide = false
    }

    if (micPermission === 'denied') {
      setSpeechError(deniedHelpMessage())
      return
    }

    if (micPermission !== 'granted' && !seenGuide) {
      setShowMicGuide(true)
      return
    }

    const ok = await requestMicrophoneAccess()
    if (ok) beginRecognition()
  }

  const allowAndStartVoice = async () => {
    setShowMicGuide(false)
    const ok = await requestMicrophoneAccess()
    if (ok) beginRecognition()
  }

  useEffect(() => () => {
    if (recognition.current) {
      recognition.current.onend = null
      recognition.current.stop()
    }
  }, [])

  const localeLabel = voiceLocale === 'ta-IN'
    ? 'Tamil'
    : voiceLocale === 'en-IN'
      ? 'Tanglish / EN-IN'
      : 'English'

  return (
    <div className="composer-wrap">
      {showMicGuide && (
        <div className="voice-guide" role="dialog" aria-label="Microphone permission guide">
          <div>
            <strong>Allow microphone access for voice commands</strong>
            <p>
              Tap <b>Enable &amp; Allow</b> below, then choose <b>Allow</b> when your browser asks.
              Tip: pick <b>Tanglish (EN-IN)</b> when mixing Tamil and English words, or <b>தமிழ் (ta-IN)</b> for pure Tamil.
            </p>
          </div>
          <div className="voice-guide-actions">
            <button type="button" className="voice-guide-cancel" onClick={() => setShowMicGuide(false)}>
              Not now
            </button>
            <button type="button" className="voice-guide-allow" onClick={allowAndStartVoice}>
              Enable &amp; Allow
            </button>
          </div>
        </div>
      )}
      {listening && (
        <div className="voice-listening-pill" role="status">
          <span className="voice-pulse" />
          <span>Listening ({localeLabel}){interimText ? `: “${interimText}”` : '… tap Stop when done'}</span>
        </div>
      )}
      {attachmentUploading && (
        <div className="voice-listening-pill uploading-pill" role="status">
          Uploading and reading document…
        </div>
      )}
      <div className="composer">
        {attachments.length > 0 && (
          <div className="attachment-chips" aria-label="Pending attachments">
            {attachments.map((attachment) => (
              <div
                className="attachment-chip"
                key={attachment.id}
                title={attachment.preview || attachment.name}
              >
                <Paperclip size={12} />
                <span>{attachment.name}</span>
                <button
                  type="button"
                  className="attachment-remove"
                  aria-label={`Remove ${attachment.name}`}
                  onClick={(event) => {
                    event.stopPropagation()
                    onRemoveAttachment?.(attachment)
                  }}
                >×</button>
              </div>
            ))}
          </div>
        )}
        <textarea
          ref={textarea}
          rows="1"
          value={value}
          placeholder={agentMode ? 'Describe a task to plan…' : 'Message Veylume (English, தமிழ், or Tanglish)…'}
          onChange={(event) => {
            setValue(event.target.value)
            event.target.style.height = 'auto'
            event.target.style.height = `${Math.min(event.target.scrollHeight, 180)}px`
          }}
          onKeyDown={(event) => {
            if (event.key === 'Enter' && !event.shiftKey) {
              event.preventDefault()
              submit()
            }
          }}
        />
        <div className="composer-actions">
          <div className="composer-left">
            {showUpload && (
              <>
                <button
                  className="icon-btn subtle"
                  title="Upload or drop PDF, DOCX, ZIP, text & code (max 50 MB)"
                  type="button"
                  onClick={() => fileInputRef.current?.click()}
                  disabled={attachmentUploading || busy}
                  aria-label="Upload document"
                >
                  <Paperclip size={17} />
                </button>
                <input
                  ref={fileInputRef}
                  type="file"
                  multiple
                  accept=".pdf,.docx,.zip,.txt,.md,.markdown,.csv,.tsv,.json,.xml,.html,.htm,.log,.yaml,.yml,.ini,.cfg,.properties,.toml,.java,.js,.jsx,.mjs,.cjs,.ts,.tsx,.py,.css,.scss,.sql,.sh,.zsh,.c,.cpp,.h,.go,.rs,.kt,.swift,application/pdf,application/vnd.openxmlformats-officedocument.wordprocessingml.document,application/zip,text/plain,text/markdown,text/csv,application/json,application/xml,text/html"
                  hidden
                  onChange={(event) => {
                    const files = Array.from(event.target.files || [])
                    event.target.value = ''
                    if (files.length) onUpload?.(files)
                  }}
                />
              </>
            )}
            <button
              className={`voice-labeled-btn ${listening ? 'listening' : ''}`}
              type="button"
              onClick={handleMicClick}
              disabled={busy && !listening}
              aria-label={listening ? 'Stop voice input' : 'Start voice input'}
              aria-pressed={listening}
              title={speechSupported
                ? 'Voice input · approve microphone access on first use'
                : 'Speech recognition requires Chrome or Safari'}
            >
              {listening ? <MicOff size={15} /> : <Mic size={15} />}
              <span>{listening ? 'Stop' : 'Speak'}</span>
            </button>
            <select
              className="voice-lang-select"
              aria-label="Voice recognition language"
              value={voiceLocale}
              onChange={(event) => changeVoiceLocale(event.target.value)}
              disabled={listening}
              title="Choose தமிழ் for pure Tamil, or Tanglish (EN-IN) for mixed Tamil + English"
            >
              <option value="ta-IN">தமிழ்</option>
              <option value="en-IN">Tanglish</option>
              <option value="en-US">EN-US</option>
            </select>
            <span
              className="model-select-wrap"
              title={agentMode
                ? (enabledToolCount > 0
                  ? `${enabledToolCount} tool(s) enabled · approval required before execution`
                  : 'Planning only; enable tools in Settings')
                : 'Model configured by the backend'}
            >
              <span className="status-dot" />
              <span>
                {agentMode
                  ? (enabledToolCount > 0
                    ? `${enabledToolCount} tool${enabledToolCount === 1 ? '' : 's'} · approval`
                    : 'Planning only')
                  : model}
              </span>
            </span>
          </div>
          {busy && onStop ? (
            <button
              type="button"
              className="send-btn stop-btn"
              onClick={onStop}
              aria-label={agentMode ? 'Cancel task' : 'Stop response'}
              title={agentMode ? 'Cancel task' : 'Stop generating'}
            >
              <Square size={14} fill="currentColor" />
            </button>
          ) : (
            <button className="send-btn" onClick={submit} disabled={!value.trim() || busy} aria-label="Send message">
              <ArrowUp size={18} />
            </button>
          )}
        </div>
      </div>
      {speechError && <p className="voice-error" role="alert">{speechError}</p>}
      <p className="disclaimer">
        {agentMode
          ? (enabledToolCount > 0
            ? 'Agent Mode proposes steps and waits for your approval before running any enabled tool.'
            : 'Enable web or local tools in Settings to use Agent actions.')
          : 'Veylume can make mistakes. Check important information.'}
        {' '}Use <b>Tanglish</b> for mixed Tamil+English voice, and approve mic access when prompted.
      </p>
    </div>
  )
}
