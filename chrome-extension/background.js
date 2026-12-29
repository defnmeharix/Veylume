chrome.sidePanel
  .setPanelBehavior({ openPanelOnActionClick: true })
  .catch(() => {})

chrome.runtime.onInstalled.addListener(() => {
  chrome.contextMenus.removeAll(() => {
    chrome.contextMenus.create({
      id: 'fraudgpt-explain',
      title: 'Ask FraudGPT: Explain "%s"',
      contexts: ['selection'],
    })
    chrome.contextMenus.create({
      id: 'fraudgpt-tamil',
      title: 'Ask FraudGPT: Explain in Tamil',
      contexts: ['selection'],
    })
  })
})

chrome.contextMenus.onClicked.addListener(async (info, tab) => {
  const selectedText = String(info.selectionText || '').trim().slice(0, 3000)
  if (!selectedText) return
  const mode = info.menuItemId === 'fraudgpt-tamil' ? 'tamil' : 'explain'
  await chrome.storage.session.set({
    pendingSelection: {
      mode,
      text: selectedText,
      pageUrl: tab?.url || '',
      timestamp: Date.now(),
    },
  })
  if (tab?.id && chrome.sidePanel?.open) {
    chrome.sidePanel.open({ tabId: tab.id }).catch(() => {})
  }
})
