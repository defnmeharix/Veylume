import axios from 'axios'

let csrfToken = null
let onUnauthorized = null

export const setUnauthorizedHandler = (handler) => {
  onUnauthorized = handler
}

const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api',
  headers: { 'Content-Type': 'application/json' },
  withCredentials: true,
  withXSRFToken: false,
})

api.interceptors.request.use((config) => {
  if (csrfToken && !['get', 'head', 'options'].includes(config.method?.toLowerCase())) {
    config.headers['X-XSRF-TOKEN'] = csrfToken
  }
  return config
})

api.interceptors.response.use(
  (response) => response,
  async (error) => {
    const config = error.config
    const url = config?.url || ''
    const status = error.response?.status
    if (status === 401 && !url.startsWith('/auth/')) {
      onUnauthorized?.()
    }
    if (
      status === 403 &&
      config &&
      !config._csrfRetried &&
      url !== '/auth/csrf' &&
      !['get', 'head', 'options'].includes(config.method?.toLowerCase())
    ) {
      config._csrfRetried = true
      await authApi.csrf()
      config.headers['X-XSRF-TOKEN'] = csrfToken
      return api(config)
    }
    return Promise.reject(error)
  }
)

export const authApi = {
  csrf: async () => {
    const { data } = await api.get('/auth/csrf')
    csrfToken = data.token
    return data
  },
  me: () => api.get('/users/me'),
  login: (payload) => api.post('/auth/login', payload),
  register: (payload) => api.post('/auth/register', payload),
  logout: () => api.post('/auth/logout', {}),
  updatePreferences: (payload) => api.put('/users/me/preferences', payload),
}

export const projectApi = {
  list: () => api.get('/projects'),
  create: (payload) => api.post('/projects', payload),
  rename: (id, payload) => api.put(`/projects/${id}`, payload),
  remove: (id) => api.delete(`/projects/${id}`),
  chats: (id) => api.get(`/projects/${id}/chats`),
  createChat: (id) => api.post(`/projects/${id}/chats`),
}

export const modelApi = {
  list: () => api.get('/models'),
  runtime: () => api.get('/models/runtime'),
}

export const documentApi = {
  upload: async (conversationId, file) => {
    await authApi.csrf()
    const form = new FormData()
    form.append('file', file)
    if (conversationId) form.append('conversationId', String(conversationId))
    return api.post('/documents', form, {
      headers: { 'Content-Type': undefined },
    })
  },
  list: () => api.get('/documents'),
  listForConversation: (conversationId) => api.get(`/documents/conversation/${conversationId}`),
  download: (id) => api.get(`/documents/${id}/download`, { responseType: 'blob' }),
  remove: (id) => api.delete(`/documents/${id}`),
}

export const agentApi = {
  createTask: (payload) => api.post('/agent/tasks', payload),
  listTasks: () => api.get('/agent/tasks'),
  getTask: (id) => api.get(`/agent/tasks/${id}`),
  cancelTask: (id) => api.post(`/agent/tasks/${id}/cancel`),
  executeStep: (taskId, stepIndex) => api.post(`/agent/tasks/${taskId}/steps/${stepIndex}/execute`),
  listTools: () => api.get('/agent/tools'),
  setToolEnabled: (toolName, enabled) => api.put(`/agent/tools/${encodeURIComponent(toolName)}/permission`, { enabled }),
}

async function streamSsePost(path, payload, { onToken, onDone, signal } = {}) {
  await authApi.csrf()
  const response = await fetch(`${api.defaults.baseURL}${path}`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Accept: 'text/event-stream',
      'X-XSRF-TOKEN': csrfToken,
    },
    credentials: 'include',
    body: JSON.stringify(payload),
    signal,
  })

  if (!response.ok) {
    const body = await response.text()
    try {
      const parsed = JSON.parse(body)
      throw new Error(parsed.message || parsed.error || `Request failed (${response.status}).`)
    } catch (parseErr) {
      if (parseErr instanceof SyntaxError) {
        throw new Error(body || `Chat request failed (${response.status}).`)
      }
      throw parseErr
    }
  }
  if (!response.body) throw new Error('The browser did not provide a response stream.')

  const reader = response.body.getReader()
  const decoder = new TextDecoder()
  let buffer = ''
  let currentEvent = 'message'
  let dataLines = []
  let completedMessage = null

  const dispatch = () => {
    if (!dataLines.length) {
      currentEvent = 'message'
      return
    }
    const data = dataLines.join('\n')
    if (currentEvent === 'token') {
      onToken?.(data)
    } else if (currentEvent === 'done') {
      try {
        completedMessage = JSON.parse(data)
      } catch {
        completedMessage = null
      }
      onDone?.(completedMessage)
    } else if (currentEvent === 'error') {
      throw new Error(data)
    }
    currentEvent = 'message'
    dataLines = []
  }

  try {
    while (true) {
      const { value, done } = await reader.read()
      if (done) break
      buffer += decoder.decode(value, { stream: true }).replace(/\r\n/g, '\n')

      let boundary
      while ((boundary = buffer.indexOf('\n\n')) !== -1) {
        const block = buffer.slice(0, boundary)
        buffer = buffer.slice(boundary + 2)
        for (const line of block.split('\n')) {
          if (!line || line.startsWith(':')) continue
          if (line.startsWith('event:')) currentEvent = line.slice(6).trim()
          else if (line.startsWith('data:')) dataLines.push(line.slice(5).replace(/^ /, ''))
        }
        dispatch()
      }
    }

    buffer += decoder.decode()
    if (buffer.trim()) {
      for (const line of buffer.split(/\r?\n/)) {
        if (line.startsWith('event:')) currentEvent = line.slice(6).trim()
        else if (line.startsWith('data:')) dataLines.push(line.slice(5).replace(/^ /, ''))
      }
      dispatch()
    }
  } catch (error) {
    await reader.cancel().catch(() => {})
    throw error
  }

  return completedMessage
}

export const guestApi = {
  models: () => api.get('/guest/models'),
  stream: (payload, callbacks) => streamSsePost('/guest/chat/stream', payload, callbacks),
}

export const chatApi = {
  // GET /api/chats returns ConversationResponse[] directly.
  list: () => api.get('/chats'),
  // GET /api/chats/{id}/messages returns MessageResponse[] directly.
  get: (id) => api.get(`/chats/${id}/messages`),
  // POST /api/chats returns one ConversationResponse.
  create: () => api.post('/chats'),
  remove: (id) => api.delete(`/chats/${id}`),
  // POST /api/chats/{id}/messages returns MessageResponse[].
  send: (id, payload) => api.post(`/chats/${id}/messages`, payload),
  assignProject: (id, projectId) => api.put(`/chats/${id}/project`, { projectId }),
  unassignProject: (id) => api.delete(`/chats/${id}/project`),
  setModel: (id, modelName) => api.put(`/chats/${id}/model`, { modelName }),

  // POST streaming endpoint: fetch is used because EventSource cannot send
  // both a POST body and the CSRF header required by this backend.
  stream: (id, payload, callbacks) => streamSsePost(`/chats/${id}/messages/stream`, payload, callbacks),
}

export default api
