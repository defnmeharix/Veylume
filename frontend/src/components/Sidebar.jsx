import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { Plus, Search, PanelLeftClose, PanelLeftOpen, MessageSquare, Folder, Settings, LogOut, Pencil, Trash2, FolderPlus, FolderInput, Check } from 'lucide-react'
import { useAuth } from '../context/AuthContext'

export default function Sidebar({ chats = [], projects = [], activeProjectId = null, activeId, onNewChat, onNewProject, onRenameProject, onDeleteProject, onSelectProject, onSelectChat, onDeleteChat, onMoveChat, onOpenSettings, collapsed, onToggle }) {
  const [query, setQuery] = useState('')
  const [moveMenuChatId, setMoveMenuChatId] = useState(null)
  const { user, logout } = useAuth()
  const navigate = useNavigate()
  const filtered = chats.filter((chat) => (chat.title || 'New chat').toLowerCase().includes(query.toLowerCase()))

  useEffect(() => {
    if (moveMenuChatId === null) return undefined
    const close = () => setMoveMenuChatId(null)
    window.addEventListener('click', close)
    return () => window.removeEventListener('click', close)
  }, [moveMenuChatId])

  return (
    <aside className={`sidebar ${collapsed ? 'sidebar-collapsed' : ''}`}>
      <div className="side-top">
        {!collapsed && (
          <button className="brand" onClick={() => navigate('/')}><span className="brand-mark">;)</span><span className="brand-text"><span>Veylume</span><small className="brand-by">by Meharish</small></span></button>
        )}
        <button
          className="icon-btn subtle"
          onClick={onToggle}
          aria-label={collapsed ? 'Expand sidebar' : 'Collapse sidebar'}
          title={collapsed ? 'Expand sidebar' : 'Collapse sidebar'}
        >
          {collapsed ? <PanelLeftOpen size={18} /> : <PanelLeftClose size={18} />}
        </button>
      </div>

      <button className="new-chat-btn" onClick={onNewChat} title="New chat (⌘K)">
        <Plus size={17} />
        {!collapsed && <><span>New chat</span><kbd>⌘K</kbd></>}
      </button>

      {!collapsed && (
        <label className="search-box">
          <Search size={15} />
          <input
            value={query}
            onChange={(event) => setQuery(event.target.value)}
            placeholder="Search chats"
            aria-label="Search chats"
          />
          {query && (
            <button type="button" className="search-clear" onClick={() => setQuery('')} aria-label="Clear search">×</button>
          )}
        </label>
      )}

      {!collapsed && (
        <div className="side-scroll">
          <div className="section-heading">
            <span className="section-label">PROJECTS</span>
            <button className="mini-add" onClick={onNewProject} title="Create project" aria-label="Create project"><FolderPlus size={15} /></button>
          </div>
          <button className={`project-row ${activeProjectId === null ? 'project-active' : ''}`} onClick={() => onSelectProject(null)}>
            <Folder size={14} /><span>All chats</span>
          </button>
          {projects.map((project) => (
            <div className={`project-item ${String(activeProjectId) === String(project.id) ? 'project-active' : ''}`} key={project.id}>
              <button className="project-row" onClick={() => onSelectProject(project)} title={project.name}>
                <Folder size={14} /><span>{project.name}</span>
              </button>
              <div className="project-actions">
                <button title="Rename project" aria-label={`Rename ${project.name}`} onClick={() => onRenameProject(project)}><Pencil size={12} /></button>
                <button title="Delete project" aria-label={`Delete ${project.name}`} onClick={() => onDeleteProject(project)}><Trash2 size={12} /></button>
              </div>
            </div>
          ))}
          {!projects.length && <div className="empty-side">Create a project to organise conversations.</div>}

          <div className="section-heading">
            <span className="section-label">{activeProjectId === null ? 'RECENTS' : 'PROJECT CHATS'}</span>
            <span className="section-count">{filtered.length}</span>
          </div>
          {filtered.map((chat) => {
            const isActive = String(activeId) === String(chat.id)
            const menuOpen = String(moveMenuChatId) === String(chat.id)
            return (
              <div key={chat.id} className={`chat-item ${isActive ? 'active' : ''} ${menuOpen ? 'menu-open' : ''}`}>
                <button
                  className="chat-row"
                  onClick={() => onSelectChat(chat)}
                  title={chat.title || 'New chat'}
                >
                  <MessageSquare size={14} />
                  <span>{chat.title || 'New chat'}</span>
                </button>
                <div className="chat-actions" onClick={(event) => event.stopPropagation()}>
                  {projects.length > 0 && (
                    <button
                      type="button"
                      title="Move to project"
                      aria-label={`Move ${chat.title || 'chat'} to project`}
                      aria-expanded={menuOpen}
                      onClick={() => setMoveMenuChatId(menuOpen ? null : chat.id)}
                    >
                      <FolderInput size={13} />
                    </button>
                  )}
                  <button
                    type="button"
                    className="delete-btn"
                    title="Delete chat"
                    aria-label={`Delete ${chat.title || 'chat'}`}
                    onClick={() => onDeleteChat(chat)}
                  >
                    <Trash2 size={13} />
                  </button>
                </div>
                {menuOpen && (
                  <div className="chat-move-menu" role="menu" onClick={(event) => event.stopPropagation()}>
                    <div className="chat-move-heading">Move to project</div>
                    <button
                      type="button"
                      role="menuitem"
                      onClick={() => { onMoveChat(chat, null); setMoveMenuChatId(null) }}
                    >
                      <span>All chats</span>
                      {chat.projectId == null && <Check size={12} />}
                    </button>
                    {projects.map((project) => (
                      <button
                        type="button"
                        role="menuitem"
                        key={project.id}
                        onClick={() => { onMoveChat(chat, String(project.id)); setMoveMenuChatId(null) }}
                      >
                        <span>{project.name}</span>
                        {String(chat.projectId) === String(project.id) && <Check size={12} />}
                      </button>
                    ))}
                  </div>
                )}
              </div>
            )
          })}
          {!filtered.length && <div className="empty-side">{query ? 'No matching chats.' : 'No conversations here yet.'}</div>}
        </div>
      )}

      {collapsed && <div className="side-scroll" />}

      <div className="side-bottom">
        <button type="button" className="nav-row" onClick={onOpenSettings} title="Settings">
          <Settings size={16} />
          {!collapsed && <span>Settings</span>}
        </button>
        <div className="profile-row">
          <div className="avatar" title={user?.name || user?.email || 'Veylume user'}>
            {(user?.name || user?.email || 'F').slice(0, 1).toUpperCase()}
          </div>
          {!collapsed && (
            <>
              <div className="profile-meta">
                <strong>{user?.name || 'Veylume user'}</strong>
                <small>{user?.email || 'Personal workspace'}</small>
              </div>
              <button
                className="icon-btn subtle"
                onClick={async () => {
                  try { await logout(); navigate('/login') }
                  catch { window.alert('Could not confirm sign-out. Please try again.') }
                }}
                title="Sign out"
                aria-label="Sign out"
              >
                <LogOut size={16} />
              </button>
            </>
          )}
        </div>
      </div>
    </aside>
  )
}
