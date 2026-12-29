import { useEffect, useRef, useState } from 'react'
import { Menu, Sparkles, Code2, Lightbulb, PenLine, ChevronDown, Wifi, WifiOff, Bot, LoaderCircle, StopCircle, Paperclip } from 'lucide-react'
import Sidebar from '../components/Sidebar'
import ChatInput from '../components/ChatInput'
import MessageBubble from '../components/MessageBubble'
import AgentToolSettings from '../components/AgentToolSettings'
import { agentApi, authApi, chatApi, documentApi, modelApi, projectApi } from '../services/api'

const suggestions = [
  { icon: Lightbulb, title: 'Ask in Tanglish', text: 'Enakku API na enna nu simple ah Tanglish la explain pannu' },
  { icon: Code2, title: 'Write some code', text: 'Help me build a clean React component' },
  { icon: PenLine, title: 'Summarize or draft', text: 'Help me write a clear, thoughtful email or summarize a file I drop here' },
]

const normalizeMessages = (items) => (Array.isArray(items) ? items : []).map((message) => ({
  ...message,
  role: String(message.role || '').toLowerCase(),
}))

export default function Workspace() {
  const [chats, setChats] = useState([])
  const [projects, setProjects] = useState([])
  const [activeProject, setActiveProject] = useState(null)
  const [active, setActive] = useState(null)
  const [messages, setMessages] = useState([])
  const [busy, setBusy] = useState(false)
  const [collapsed, setCollapsed] = useState(false)
  const [mobileOpen, setMobileOpen] = useState(false)
  const [online, setOnline] = useState(false)
  const [error, setError] = useState('')
  const [models, setModels] = useState([])
  const [selectedModel, setSelectedModel] = useState('')
  const [modelsLoading, setModelsLoading] = useState(true)
  const [agentMode, setAgentMode] = useState(false)
  const [agentTask, setAgentTask] = useState(null)
  const [agentTasks, setAgentTasks] = useState([])
  const [agentSubmitting, setAgentSubmitting] = useState(false)
  const [agentCancelling, setAgentCancelling] = useState(false)
  const [agentTools, setAgentTools] = useState([])
  const [settingsOpen, setSettingsOpen] = useState(false)
  const [settingsLoading, setSettingsLoading] = useState(false)
  const [settingsError, setSettingsError] = useState('')
  const [updatingTool, setUpdatingTool] = useState('')
  const [executingStep, setExecutingStep] = useState('')
  const [attachedDocuments, setAttachedDocuments] = useState([])
  const [conversationDocuments, setConversationDocuments] = useState([])
  const [attachmentUploading, setAttachmentUploading] = useState(false)
  const [isDraggingFiles, setIsDraggingFiles] = useState(false)
  const [preferences, setPreferences] = useState(null)
  const [runtimeStatus, setRuntimeStatus] = useState(null)
  const [savingPreferences, setSavingPreferences] = useState(false)
  const conversationRef = useRef(null)
  const scrollAnchorRef = useRef(null)
  const shouldStickRef = useRef(true)
  const streamAbortRef = useRef(null)
  const dragCounterRef = useRef(0)

  useEffect(() => {
    const onKeyDown = (event) => {
      if ((event.metaKey || event.ctrlKey) && event.key.toLowerCase() === 'k') {
        event.preventDefault()
        setAgentMode(false)
        createChat()
      }
    }
    window.addEventListener('keydown', onKeyDown)
    return () => window.removeEventListener('keydown', onKeyDown)
  })

  useEffect(() => {
    if (!agentMode && shouldStickRef.current) {
      scrollAnchorRef.current?.scrollIntoView({ behavior: busy ? 'auto' : 'smooth' })
    }
  }, [messages, busy, agentMode])

  useEffect(() => () => {
    window.speechSynthesis?.cancel()
  }, [])

  useEffect(() => {
    if (!agentTask || !['PENDING', 'RUNNING'].includes(agentTask.status)) return undefined
    let activePoll = true
    const poll = async () => {
      try {
        const { data } = await agentApi.getTask(agentTask.id)
        if (activePoll) {
          setAgentTask(data)
          setAgentTasks((current) => [data, ...current.filter((task) => task.id !== data.id)])
        }
      } catch (requestError) {
        if (activePoll) setError(requestError.response?.data?.message || requestError.message || 'Could not refresh agent task status.')
      }
    }
    const timer = window.setInterval(poll, 1200)
    return () => {
      activePoll = false
      window.clearInterval(timer)
    }
  }, [agentTask?.id, agentTask?.status])

  const refreshChats = async (project = activeProject) => {
    try {
      const { data } = project ? await projectApi.chats(project.id) : await chatApi.list()
      setChats(Array.isArray(data) ? data : (data.chats ?? []))
      setOnline(true)
    } catch { setOnline(false) }
  }

  const refreshProjects = async () => {
    try { const { data } = await projectApi.list(); setProjects(Array.isArray(data) ? data : []) }
    catch { setError('Could not load projects. Check the backend connection.') }
  }

  useEffect(() => {
    refreshChats(null)
    refreshProjects()
    authApi.me().then(({ data }) => {
      setPreferences(data)
      document.documentElement.dataset.theme = data.theme || 'dark'
      if (data.defaultModel) setSelectedModel(data.defaultModel)
    }).catch(() => {})
    modelApi.runtime().then(({ data }) => setRuntimeStatus(data)).catch(() => {})
    modelApi.list().then(({ data }) => {
      const available = Array.isArray(data.models) ? data.models : []
      setModels(available)
      setSelectedModel((current) => {
        if (current && available.includes(current)) return current
        return data.defaultModel && available.includes(data.defaultModel)
          ? data.defaultModel
          : (available[0] || data.defaultModel || '')
      })
    }).catch(() => setError('Could not retrieve installed Ollama models. Check that Ollama is running.'))
      .finally(() => setModelsLoading(false))
  }, [])

  const createChat = async () => {
    setError('')
    try {
      const { data } = activeProject ? await projectApi.createChat(activeProject.id) : await chatApi.create()
      let created = data
      if (selectedModel && selectedModel !== data.modelName) {
        const updated = await chatApi.setModel(data.id, selectedModel)
        created = updated.data
      }
      setActive(created)
      setMessages([])
      setAttachedDocuments([])
      setConversationDocuments([])
      setChats((current) => [created, ...current.filter((chat) => chat.id !== created.id)])
      setMobileOpen(false)
      setOnline(true)
      return created
    } catch (requestError) {
      setOnline(false)
      setError(requestError.message || 'Unable to create a chat. Check the backend connection.')
      return null
    }
  }

  const selectChat = async (chat) => {
    setError('')
    setActive(chat)
    if (chat.modelName) setSelectedModel(chat.modelName)
    setMessages([])
    setAttachedDocuments([])
    setConversationDocuments([])
    shouldStickRef.current = true
    setMobileOpen(false)
    try {
      const { data } = await chatApi.get(chat.id)
      setMessages(normalizeMessages(data))
      const documents = await documentApi.listForConversation(chat.id)
      setConversationDocuments(Array.isArray(documents.data) ? documents.data : [])
      setOnline(true)
    } catch (requestError) {
      setError(requestError.message || 'Could not load this conversation.')
      setOnline(false)
    }
  }

  const createProject = async () => {
    const name = window.prompt('Project name')
    if (!name?.trim()) return
    try { const { data } = await projectApi.create({ name: name.trim() }); setProjects((items) => [data, ...items]); await selectProject(data) }
    catch (e) { setError(e.response?.data?.message || e.message || 'Could not create project.') }
  }

  const selectProject = async (project) => {
    setActiveProject(project)
    setActive(null)
    setMessages([])
    setAttachedDocuments([])
    setConversationDocuments([])
    setError('')
    try {
      const { data } = project ? await projectApi.chats(project.id) : await chatApi.list()
      setChats(Array.isArray(data) ? data : [])
    } catch (e) { setError(e.message || 'Could not load project chats.') }
  }

  const renameProject = async (project) => {
    const name = window.prompt('Rename project', project.name)
    if (!name?.trim() || name.trim() === project.name) return
    try { const { data } = await projectApi.rename(project.id, { name: name.trim() }); setProjects((items) => items.map((item) => item.id === project.id ? data : item)); if (activeProject?.id === project.id) setActiveProject(data) }
    catch (e) { setError(e.response?.data?.message || e.message || 'Could not rename project.') }
  }

  const deleteProject = async (project) => {
    if (!window.confirm(`Delete project “${project.name}”? Its conversations will be kept in All chats.`)) return
    try { await projectApi.remove(project.id); setProjects((items) => items.filter((item) => item.id !== project.id)); if (activeProject?.id === project.id) await selectProject(null) }
    catch (e) { setError(e.response?.data?.message || e.message || 'Could not delete project.') }
  }

  const deleteChat = async (chat) => {
    if (!window.confirm(`Delete “${chat.title || 'New chat'}” and all its messages? This cannot be undone.`)) return
    try {
      await chatApi.remove(chat.id)
      setChats((items) => items.filter((item) => item.id !== chat.id))
      if (String(active?.id) === String(chat.id)) {
      setActive(null)
      setMessages([])
      setAttachedDocuments([])
      setConversationDocuments([])
    }
      setError('')
    } catch (e) { setError(e.response?.data?.message || e.message || 'Could not delete conversation.') }
  }

  const moveChat = async (chat, projectId) => {
    try {
      if (projectId) await chatApi.assignProject(chat.id, Number(projectId))
      else await chatApi.unassignProject(chat.id)
      if (activeProject) {
        const { data } = await projectApi.chats(activeProject.id)
        setChats(Array.isArray(data) ? data : [])
        if (String(active?.id) === String(chat.id) && !projectId) { setActive(null); setMessages([]) }
      } else {
        const { data } = await chatApi.list()
        setChats(Array.isArray(data) ? data : [])
      }
      if (String(active?.id) === String(chat.id)) {
        setActive((current) => current ? { ...current, projectId: projectId ? Number(projectId) : null } : current)
      }
    } catch (e) { setError(e.response?.data?.message || e.message || 'Could not move conversation.') }
  }

  const changeModel = async (modelName) => {
    setSelectedModel(modelName)
    if (!active) return
    try {
      const { data } = await chatApi.setModel(active.id, modelName)
      setActive(data)
      setChats((items) => items.map((item) => item.id === data.id ? data : item))
      setError('')
    } catch (e) {
      setSelectedModel(active.modelName || '')
      setError(e.response?.data?.message || e.message || 'Could not change the model.')
    }
  }

  const openAgentMode = async () => {
    setAgentMode(true)
    const [tasksResult, toolsResult] = await Promise.allSettled([
      agentApi.listTasks(),
      agentApi.listTools(),
    ])
    if (tasksResult.status === 'fulfilled') {
      const tasks = Array.isArray(tasksResult.value.data) ? tasksResult.value.data : []
      setAgentTasks(tasks)
      setAgentTask((current) => current || tasks[0] || null)
    } else {
      const requestError = tasksResult.reason
      setError(requestError.response?.data?.message || requestError.message || 'Could not load agent task history.')
    }
    if (toolsResult.status === 'fulfilled') {
      setAgentTools(Array.isArray(toolsResult.value.data) ? toolsResult.value.data : [])
    } else {
      const requestError = toolsResult.reason
      setError(requestError.response?.data?.message || requestError.message || 'Could not load agent tools.')
    }
  }

  const openSettings = async () => {
    setSettingsOpen(true)
    setSettingsLoading(true)
    setSettingsError('')
    try {
      const [toolsResult, preferencesResult, runtimeResult] = await Promise.allSettled([
        agentApi.listTools(),
        authApi.me(),
        modelApi.runtime(),
      ])
      if (toolsResult.status === 'fulfilled') {
        setAgentTools(Array.isArray(toolsResult.value.data) ? toolsResult.value.data : [])
      }
      if (preferencesResult.status === 'fulfilled') {
        setPreferences(preferencesResult.value.data)
        document.documentElement.dataset.theme = preferencesResult.value.data.theme || 'dark'
      }
      if (runtimeResult.status === 'fulfilled') {
        setRuntimeStatus(runtimeResult.value.data)
      }
    } catch (requestError) {
      setSettingsError(requestError.response?.data?.message || requestError.message || 'Could not load tool permissions.')
    } finally {
      setSettingsLoading(false)
    }
  }

  const changePreference = (key, value) => {
    setPreferences((current) => ({ ...(current || {}), [key]: value }))
    if (key === 'theme') document.documentElement.dataset.theme = value
  }

  const savePreferences = async () => {
    if (!preferences || savingPreferences) return
    setSavingPreferences(true)
    setSettingsError('')
    try {
      const { data } = await authApi.updatePreferences(preferences)
      setPreferences(data)
      document.documentElement.dataset.theme = data.theme || 'dark'
      if (data.defaultModel) setSelectedModel(data.defaultModel)
    } catch (requestError) {
      setSettingsError(requestError.response?.data?.message || requestError.message || 'Could not save preferences.')
    } finally {
      setSavingPreferences(false)
    }
  }

  const toggleAgentTool = async (tool) => {
    if (updatingTool) return
    setUpdatingTool(tool.name)
    try {
      const { data } = await agentApi.setToolEnabled(tool.name, !tool.enabled)
      setAgentTools((current) => current.map((item) => item.name === data.name ? data : item))
      setSettingsError('')
      setError('')
    } catch (requestError) {
      setSettingsError(requestError.response?.data?.message || requestError.message || 'Could not update tool permission.')
    } finally {
      setUpdatingTool('')
    }
  }

  const setAllAgentTools = async (enabled) => {
    if (updatingTool || !agentTools.length) return
    const toUpdate = agentTools.filter((tool) => tool.enabled !== enabled)
    if (!toUpdate.length) return
    setUpdatingTool('__all__')
    setSettingsError('')
    try {
      const results = await Promise.all(
        toUpdate.map((tool) => agentApi.setToolEnabled(tool.name, enabled).then(({ data }) => data))
      )
      const updatedMap = new Map(results.map((item) => [item.name, item]))
      setAgentTools((current) => current.map((item) => updatedMap.get(item.name) || item))
      setError('')
    } catch (requestError) {
      setSettingsError(requestError.response?.data?.message || requestError.message || 'Could not update all tool permissions.')
      try {
        const { data } = await agentApi.listTools()
        setAgentTools(Array.isArray(data) ? data : [])
      } catch {}
    } finally {
      setUpdatingTool('')
    }
  }

  const executeAgentStep = async (stepIndex) => {
    if (!agentTask || executingStep) return
    setExecutingStep(`${agentTask.id}-${stepIndex}`)
    setError('')
    try {
      const { data } = await agentApi.executeStep(agentTask.id, stepIndex)
      setAgentTask(data)
      setAgentTasks((current) => [data, ...current.filter((task) => task.id !== data.id)])
    } catch (requestError) {
      setError(requestError.response?.data?.message || requestError.message || 'Could not execute the approved step.')
      try {
        const { data } = await agentApi.getTask(agentTask.id)
        setAgentTask(data)
        setAgentTasks((current) => [data, ...current.filter((task) => task.id !== data.id)])
      } catch (refreshError) {
        setError(`${requestError.response?.data?.message || requestError.message || 'Step execution failed.'} ${refreshError.response?.data?.message || refreshError.message || 'Task status could not be refreshed.'}`)
      }
    } finally {
      setExecutingStep('')
    }
  }

  const send = async (content) => {
    if (busy) return
    setError('')

    let chat = active
    if (!chat) {
      chat = await createChat()
      if (!chat) return
    }

    const userMessage = {
      id: `local-${Date.now()}`,
      role: 'user',
      content,
    }
    const assistantId = `assistant-${Date.now()}`
    setMessages((current) => [
      ...current,
      userMessage,
      { id: assistantId, role: 'assistant', content: '' },
    ])
    setBusy(true)
    shouldStickRef.current = true
    if (!chat.title || chat.title.trim().toLowerCase() === 'new chat') {
      const cleaned = content.replace(/\s+/g, ' ').replace(/^[#>*_`"'\s-]+/, '').trim()
      if (cleaned) {
        const rough = cleaned.charAt(0).toUpperCase() + cleaned.slice(1)
        const nextTitle = rough.length > 56 ? `${rough.slice(0, 56).replace(/\s+\S*$/, '')}…` : rough
        setActive((current) => current && String(current.id) === String(chat.id) ? { ...current, title: nextTitle } : current)
        setChats((current) => current.map((item) => String(item.id) === String(chat.id) ? { ...item, title: nextTitle } : item))
      }
    }
    const pendingAttachmentIds = attachedDocuments.map((item) => item.id)
    if (attachedDocuments.length > 0) {
      setConversationDocuments((current) => {
        const existing = new Set(current.map((item) => item.id))
        return [...attachedDocuments.filter((item) => !existing.has(item.id)), ...current]
      })
      setAttachedDocuments([])
    }

    const controller = new AbortController()
    streamAbortRef.current = controller

    try {
      await chatApi.stream(
        chat.id,
        {
          content,
          attachmentIds: pendingAttachmentIds,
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
          onDone: (savedMessage) => {
            if (savedMessage) {
              const finalMessage = { ...savedMessage, role: String(savedMessage.role || 'ASSISTANT').toLowerCase() }
              setMessages((current) => current.map((message) =>
                message.id === assistantId ? finalMessage : message
              ))
            }
          },
        }
      )

      // Fetch the canonical persisted history after the stream finishes.
      const { data } = await chatApi.get(chat.id)
      setMessages(normalizeMessages(data))
      setOnline(true)
      refreshChats()
    } catch (requestError) {
      if (requestError.name === 'AbortError' || controller.signal.aborted) {
        // Keep any tokens already received; remove only an empty placeholder.
        setMessages((current) => current.filter((message) =>
          message.id !== assistantId || message.content
        ))
      } else {
        setError(requestError.message || 'The response could not be generated. Check that Ollama is running.')
        // Preserve any tokens already received; remove only an empty placeholder.
        setMessages((current) => current.filter((message) =>
          message.id !== assistantId || message.content
        ))
      }
    } finally {
      if (streamAbortRef.current === controller) streamAbortRef.current = null
      setBusy(false)
    }
  }

  const stopResponse = () => {
    window.speechSynthesis?.cancel()
    if (streamAbortRef.current) {
      streamAbortRef.current.abort()
      streamAbortRef.current = null
    }
  }

  const startAgentTask = async (objective) => {
    if (agentSubmitting || ['PENDING', 'RUNNING'].includes(agentTask?.status)) return
    setError('')
    setAgentSubmitting(true)
    try {
      const { data } = await agentApi.createTask({
        objective,
        ...(active ? { conversationId: active.id } : {}),
        attachmentIds: attachedDocuments.map((attachment) => attachment.id),
      })
      if (attachedDocuments.length > 0) {
        setConversationDocuments((current) => {
          const existing = new Set(current.map((item) => item.id))
          return [...attachedDocuments.filter((item) => !existing.has(item.id)), ...current]
        })
        setAttachedDocuments([])
      }
      setAgentTask(data)
      setAgentTasks((current) => [data, ...current.filter((task) => task.id !== data.id)])
    } catch (requestError) {
      setError(requestError.response?.data?.message || requestError.message || 'Could not start agent planning.')
    } finally {
      setAgentSubmitting(false)
    }
  }

  const cancelAgentTask = async () => {
    if (!agentTask || agentCancelling) return
    setAgentCancelling(true)
    try {
      const { data } = await agentApi.cancelTask(agentTask.id)
      setAgentTask(data)
      setAgentTasks((current) => [data, ...current.filter((task) => task.id !== data.id)])
    } catch (requestError) {
      setError(requestError.response?.data?.message || requestError.message || 'Could not cancel agent task.')
    } finally {
      setAgentCancelling(false)
    }
  }

  const ALLOWED_EXTENSIONS = [
    '.pdf', '.docx', '.zip', '.txt', '.md', '.markdown', '.csv', '.tsv',
    '.json', '.xml', '.html', '.htm', '.log', '.yaml', '.yml', '.ini', '.cfg',
    '.properties', '.toml', '.java', '.js', '.jsx', '.mjs', '.cjs', '.ts',
    '.tsx', '.py', '.css', '.scss', '.sql', '.sh', '.zsh', '.c', '.cpp',
    '.h', '.go', '.rs', '.kt', '.swift',
  ]
  const MAX_UPLOAD_BYTES = 50 * 1024 * 1024

  const uploadDocument = async (file) => {
    if (!file || attachmentUploading) return
    await uploadDocuments([file])
  }

  const uploadDocuments = async (fileList) => {
    const files = Array.from(fileList || []).filter(Boolean)
    if (!files.length || attachmentUploading) return
    setError('')

    const validFiles = []
    for (const file of files) {
      const lowerName = String(file?.name || '').toLowerCase()
      const supported = ALLOWED_EXTENSIONS.some((ext) => lowerName.endsWith(ext))
      if (!supported) {
        setError(`Unsupported file "${file.name}". Supported: PDF, DOCX, ZIP, TXT, MD, CSV, JSON, XML, HTML, YAML, and code files.`)
        continue
      }
      if (file.size > MAX_UPLOAD_BYTES) {
        setError(`"${file.name}" exceeds the 50 MB size limit.`)
        continue
      }
      if (file.size === 0) {
        setError(`"${file.name}" is empty.`)
        continue
      }
      validFiles.push(file)
    }
    if (!validFiles.length) return

    setAttachmentUploading(true)
    try {
      let chat = active
      if (!chat) {
        chat = await createChat()
        if (!chat) return
      }
      for (const file of validFiles) {
        const { data } = await documentApi.upload(chat.id, file)
        setAttachedDocuments((current) => [data, ...current.filter((item) => item.id !== data.id)])
      }
    } catch (requestError) {
      const status = requestError.response?.status
      setError(
        requestError.response?.data?.message
        || (status ? `Could not upload document (HTTP ${status}). Supported: PDF, DOCX, ZIP, TXT, MD, CSV, JSON, code files (max 50 MB).` : (requestError.message || 'Could not upload document.'))
      )
    } finally {
      setAttachmentUploading(false)
    }
  }

  const handleDragEnter = (event) => {
    if (!event.dataTransfer?.types?.includes('Files')) return
    event.preventDefault()
    event.stopPropagation()
    dragCounterRef.current += 1
    setIsDraggingFiles(true)
  }

  const handleDragOver = (event) => {
    if (!event.dataTransfer?.types?.includes('Files')) return
    event.preventDefault()
    event.stopPropagation()
    event.dataTransfer.dropEffect = 'copy'
  }

  const handleDragLeave = (event) => {
    if (!event.dataTransfer?.types?.includes('Files')) return
    event.preventDefault()
    event.stopPropagation()
    dragCounterRef.current = Math.max(0, dragCounterRef.current - 1)
    if (dragCounterRef.current === 0) setIsDraggingFiles(false)
  }

  const handleDrop = (event) => {
    event.preventDefault()
    event.stopPropagation()
    dragCounterRef.current = 0
    setIsDraggingFiles(false)
    if (event.dataTransfer?.files?.length) {
      uploadDocuments(event.dataTransfer.files)
    }
  }

  const removeDocument = async (attachment) => {
    try {
      await documentApi.remove(attachment.id)
      setAttachedDocuments((current) => current.filter((item) => item.id !== attachment.id))
      setConversationDocuments((current) => current.filter((item) => item.id !== attachment.id))
    } catch (requestError) {
      setError(requestError.response?.data?.message || requestError.message || 'Could not remove document.')
    }
  }

  const handleVoiceCommand = (spokenText) => {
    const command = spokenText.toLowerCase().trim().replace(/[.!?,;:]+$/, '')
    if (['switch to chat', 'chat mode', 'அரட்டை முறை', 'அரட்டை முறைக்கு மாறு'].includes(command)) {
      setAgentMode(false)
      return true
    }
    if (['switch to agent', 'agent mode', 'முகவர் முறை', 'முகவர் முறைக்கு மாறு'].includes(command)) {
      openAgentMode()
      return true
    }
    if (['new chat', 'start a new chat', 'create a new chat', 'புதிய அரட்டை', 'புதிய உரையாடல்'].includes(command)) {
      setAgentMode(false)
      createChat()
      return true
    }
    if (['stop listening', 'கேட்பதை நிறுத்து', 'கேட்காமல் இரு'].includes(command)) return true
    if (['cancel task', 'stop task', 'cancel agent', 'stop agent', 'stop', 'பணி ரத்து', 'நிறுத்து'].includes(command)) {
      if (busy) {
        stopResponse()
      } else if (['PENDING', 'RUNNING'].includes(agentTask?.status)) {
        cancelAgentTask()
      } else {
        setError('There is no active response or agent task to stop.')
      }
      return true
    }
    return false
  }

  const empty = !active

  return (
    <div className="app-shell">
      <div className={`mobile-scrim ${mobileOpen ? 'visible' : ''}`} onClick={() => setMobileOpen(false)} />
      <div className={`sidebar-holder ${collapsed ? 'sidebar-holder-collapsed' : ''} ${mobileOpen ? 'mobile-open' : ''}`}>
        <Sidebar
          chats={chats}
          projects={projects}
          activeProjectId={activeProject?.id ?? null}
          onNewProject={createProject}
          onRenameProject={renameProject}
          onDeleteProject={deleteProject}
          onSelectProject={selectProject}
          activeId={active?.id}
          onNewChat={createChat}
          onSelectChat={selectChat}
          onDeleteChat={deleteChat}
          onMoveChat={moveChat}
          onOpenSettings={openSettings}
          collapsed={collapsed}
          onToggle={() => setCollapsed((value) => !value)}
        />
      </div>
      <main
        className={`main-area ${isDraggingFiles ? 'main-area-dragging' : ''}`}
        onDragEnter={handleDragEnter}
        onDragOver={handleDragOver}
        onDragLeave={handleDragLeave}
        onDrop={handleDrop}
      >
        {isDraggingFiles && (
          <div className="drop-overlay" aria-hidden="true">
            <div className="drop-overlay-card">
              <strong>Drop files to attach</strong>
              <span>PDF, DOCX, ZIP, TXT, MD, CSV, JSON &amp; code files · up to 50 MB</span>
            </div>
          </div>
        )}
        <header className="topbar">
          <div className="topbar-left">
            <button className="icon-btn mobile-menu" onClick={() => setMobileOpen(true)} aria-label="Open menu">
              <Menu size={19} />
            </button>
            {collapsed && (
              <button className="brand compact-brand" onClick={() => setCollapsed(false)}>
                <span className="brand-mark">;)</span>
              </button>
            )}
            <span className="workspace-label">{activeProject?.name || 'Personal workspace'}</span>
            <span className={`connection-pill ${online ? '' : 'offline'}`}>
              {online ? <Wifi size={12} /> : <WifiOff size={12} />}
              {online ? 'Connected' : 'Offline'}
            </span>
          </div>
          <div className="topbar-actions">
            <div className="mode-toggle" role="group" aria-label="Interaction mode">
              <button type="button" className={!agentMode ? 'selected' : ''} aria-pressed={!agentMode} onClick={() => setAgentMode(false)}>Chat</button>
              <button type="button" className={agentMode ? 'selected' : ''} aria-pressed={agentMode} onClick={openAgentMode}><Bot size={13} />Agent</button>
            </div>
            <label className="top-model" title="Select an installed Ollama model">
              <span className="status-dot" />
              <select aria-label="Ollama model" value={selectedModel} onChange={(event) => changeModel(event.target.value)} disabled={modelsLoading || models.length === 0 || busy}>
                {models.length === 0 && <option value="">{modelsLoading ? 'Loading models…' : 'No models available'}</option>}
                {models.map((model) => <option key={model} value={model}>{model}</option>)}
              </select>
              <ChevronDown size={13} className="top-model-chevron" />
            </label>
          </div>
        </header>

        <section
          ref={conversationRef}
          className={`conversation ${empty ? 'conversation-empty' : ''}`}
          onScroll={(event) => {
            const el = event.currentTarget
            shouldStickRef.current = el.scrollHeight - el.scrollTop - el.clientHeight < 120
          }}
        >
          {agentMode ? (
            <div className="agent-panel">
              <div className="agent-heading">
                <div className="welcome-symbol"><Bot size={23} /></div>
                <div className="eyebrow">LOCAL AGENT · APPROVAL REQUIRED</div>
                <h1>Plan a task.<br /><span>Review before acting.</span></h1>
                <p className="welcome-copy">
                  FraudGPT uses your selected local Ollama model to plan tasks. {agentTools.some((tool) => tool.enabled)
                    ? `${agentTools.filter((tool) => tool.enabled).length} local tool(s) enabled. Every action waits for your approval.`
                    : 'No tools are enabled. Open Settings to choose which registered local tools the agent can use.'}
                </p>
              </div>
              {agentTasks.length > 0 && (
                <div className="agent-history">
                  <strong>Recent agent tasks</strong>
                  {agentTasks.slice(0, 5).map((task) => (
                    <button
                      type="button"
                      key={task.id}
                      className={agentTask?.id === task.id ? 'active' : ''}
                      onClick={async () => {
                        try {
                          const { data } = await agentApi.getTask(task.id)
                          setAgentTask(data)
                        } catch (requestError) {
                          setError(requestError.response?.data?.message || requestError.message || 'Could not load this agent task.')
                        }
                      }}
                    >
                      <span>{task.objective}</span><small>{task.status.toLowerCase()}</small>
                    </button>
                  ))}
                </div>
              )}
              {agentTask && (
                <article className="agent-task-card" aria-live="polite">
                  <div className="agent-task-status">
                    <strong>{agentTask.status === 'PENDING'
                      ? 'Planning task'
                      : agentTask.status === 'RUNNING'
                        ? (agentTask.plan ? 'Executing approved action' : 'Planning task')
                        : executingStep.startsWith(`${agentTask.id}-`)
                          ? 'Executing approved action'
                        : `Task ${agentTask.status.toLowerCase()}`}</strong>
                    {['PENDING', 'RUNNING'].includes(agentTask.status)
                      ? <LoaderCircle className="agent-spinner" size={16} />
                      : <span className={`agent-status-dot ${agentTask.status.toLowerCase()}`} />}
                  </div>
                  <p className="agent-objective">{agentTask.objective}</p>
                  {agentTask.plan && (
                    <>
                      <p className="agent-summary">{agentTask.plan.summary}</p>
                      <ol className="agent-steps">
                        {agentTask.plan.steps.map((step, index) => {
                          const earlierToolStepIncomplete = agentTask.plan.steps
                            .slice(0, index)
                            .some((previous) => previous.toolName && previous.status !== 'COMPLETED')
                          return (
                            <li key={`${agentTask.id}-${index}`}>
                              <strong>{step.title}</strong>
                              <span>{step.description}</span>
                              <small>{step.status.toLowerCase()} · {step.toolName ? `Tool: ${step.toolName}` : 'reasoning step'}</small>
                              {step.arguments && (
                                <pre className="agent-step-data">{JSON.stringify(step.arguments, null, 2)}</pre>
                              )}
                              {step.result && (
                                <pre className="agent-step-data">{JSON.stringify(step.result, null, 2)}</pre>
                              )}
                              {step.error && <p className="agent-task-error" role="alert">{step.error}</p>}
                              {step.toolName && step.status === 'PENDING' && agentTask.status === 'COMPLETED' && (
                                earlierToolStepIncomplete ? (
                                  <small>Waiting for the previous approved action.</small>
                                ) : agentTools.some((tool) => tool.name === step.toolName && tool.enabled) ? (
                                  <button
                                    type="button"
                                    className="agent-approve"
                                    disabled={Boolean(executingStep)}
                                    onClick={() => executeAgentStep(index)}
                                  >
                                    {executingStep === `${agentTask.id}-${index}`
                                      ? <><LoaderCircle className="agent-spinner" size={14} />Executing…</>
                                      : 'Approve & execute'}
                                  </button>
                                ) : (
                                  <button type="button" className="agent-enable-tool" onClick={openSettings}>
                                    Enable this tool in Settings
                                  </button>
                                )
                              )}
                            </li>
                          )
                        })}
                      </ol>
                    </>
                  )}
                  {agentTask.error && <p className="agent-task-error" role="alert">{agentTask.error}</p>}
                  {['PENDING', 'RUNNING'].includes(agentTask.status) && (
                    <button className="agent-cancel" type="button" onClick={cancelAgentTask} disabled={agentCancelling}>
                      <StopCircle size={15} />{agentCancelling ? 'Stopping…' : 'Stop task'}
                    </button>
                  )}
                </article>
              )}
            </div>
          ) : empty ? (
            <div className="welcome">
              <div className="welcome-symbol"><Sparkles size={23} /></div>
              <div className="eyebrow">YOUR PRIVATE AI WORKSPACE</div>
              <h1>Good to see you.<br /><span>What’s on your mind?</span></h1>
              <p className="welcome-copy">A little help can make a big difference. Start with a question, an idea, or something you want to create.</p>
              <div className="suggestion-grid">
                {suggestions.map(({ icon: Icon, title, text }) => (
                  <button className="suggestion-card" key={title} onClick={() => send(text)} disabled={busy}>
                    <Icon size={18} />
                    <strong>{title}</strong>
                    <span>{text}</span>
                  </button>
                ))}
              </div>
              <div className="local-note"><span className="local-pulse" /><span>Responses are generated by the model configured on your backend.</span></div>
            </div>
          ) : (
            <div className="message-list">
              {conversationDocuments.length > 0 && (
                <div className="chat-context-bar" aria-label="Files in this conversation">
                  <span className="chat-context-label">Context</span>
                  <div className="chat-context-chips">
                    {conversationDocuments.map((doc) => (
                      <div className="attachment-chip subtle-chip" key={doc.id} title={doc.preview || doc.name}>
                        <Paperclip size={11} />
                        <span>{doc.name}</span>
                        <button
                          type="button"
                          className="attachment-remove"
                          aria-label={`Remove ${doc.name} from conversation`}
                          onClick={() => removeDocument(doc)}
                        >×</button>
                      </div>
                    ))}
                  </div>
                </div>
              )}
              {messages.map((message, index) => (
                <MessageBubble
                  key={message.id ?? index}
                  message={message}
                  language={preferences?.language || 'ta-IN'}
                  voiceName={preferences?.voiceName || ''}
                  autoSpeak={Boolean(preferences?.autoSpeak)}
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
          onSend={agentMode ? startAgentTask : send}
          onStop={agentMode ? cancelAgentTask : stopResponse}
          onVoiceCommand={handleVoiceCommand}
          onUpload={uploadDocuments}
          onRemoveAttachment={removeDocument}
          attachments={attachedDocuments}
          attachmentUploading={attachmentUploading}
          busy={busy || agentSubmitting || ['PENDING', 'RUNNING'].includes(agentTask?.status)}
          model={selectedModel || 'No model selected'}
          agentMode={agentMode}
          enabledToolCount={agentTools.filter((tool) => tool.enabled).length}
          language={preferences?.language || 'ta-IN'}
          handsFree={Boolean(preferences?.handsFree)}
          voiceName={preferences?.voiceName || ''}
        />
      </main>
      {settingsOpen && (
        <AgentToolSettings
          tools={agentTools}
          loading={settingsLoading}
          error={settingsError}
          updatingTool={updatingTool}
          onToggleTool={toggleAgentTool}
          onSetAllTools={setAllAgentTools}
          preferences={preferences}
          onPreferencesChange={changePreference}
          onSavePreferences={savePreferences}
          savingPreferences={savingPreferences}
          models={models}
          runtime={runtimeStatus}
          onClose={() => setSettingsOpen(false)}
        />
      )}
    </div>
  )
}
