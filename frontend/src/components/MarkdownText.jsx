import { useState } from 'react'
import { Check, Copy } from 'lucide-react'

function CodeBlock({ language, code }) {
  const [copied, setCopied] = useState(false)

  const handleCopy = () => {
    navigator.clipboard?.writeText(code)
    setCopied(true)
    window.setTimeout(() => setCopied(false), 1500)
  }

  return (
    <div className="md-code-block">
      <div className="md-code-header">
        <span>{language || 'code'}</span>
        <button type="button" className="md-code-copy" onClick={handleCopy} aria-label="Copy code">
          {copied ? <><Check size={12} />Copied</> : <><Copy size={12} />Copy</>}
        </button>
      </div>
      <pre><code>{code}</code></pre>
    </div>
  )
}

function isSafeUrl(url) {
  try {
    const parsed = new URL(url)
    return parsed.protocol === 'https:' || parsed.protocol === 'http:'
  } catch {
    return false
  }
}

function renderInline(text, keyPrefix = 'in') {
  const nodes = []
  let remaining = text
  let index = 0

  const pattern = /(`[^`]+`|\*\*[^*\n]+?\*\*|__[^_\n]+?__|~~[^~\n]+?~~|\*[^*\n]+?\*|_[^_\n]+?_|\[([^\]]+)\]\((https?:\/\/[^\s)]+)\))/

  while (remaining.length > 0) {
    const match = pattern.exec(remaining)
    if (!match) {
      nodes.push(remaining)
      break
    }
    if (match.index > 0) {
      nodes.push(remaining.slice(0, match.index))
    }
    const token = match[0]
    const key = `${keyPrefix}-${index++}`
    if (token.startsWith('`')) {
      nodes.push(<code className="md-inline-code" key={key}>{token.slice(1, -1)}</code>)
    } else if (token.startsWith('**') || token.startsWith('__')) {
      nodes.push(<strong key={key}>{renderInline(token.slice(2, -2), `${key}-b`)}</strong>)
    } else if (token.startsWith('~~')) {
      nodes.push(<del key={key}>{renderInline(token.slice(2, -2), `${key}-s`)}</del>)
    } else if (token.startsWith('*') || token.startsWith('_')) {
      nodes.push(<em key={key}>{renderInline(token.slice(1, -1), `${key}-i`)}</em>)
    } else if (match[2] && match[3] && isSafeUrl(match[3])) {
      nodes.push(
        <a key={key} href={match[3]} target="_blank" rel="noopener noreferrer">
          {match[2]}
        </a>
      )
    } else {
      nodes.push(token)
    }
    remaining = remaining.slice(match.index + token.length)
  }
  return nodes
}

export default function MarkdownText({ content }) {
  const text = String(content ?? '').replace(/\r\n/g, '\n')
  if (!text) return null

  const lines = text.split('\n')
  const blocks = []
  let i = 0
  let keyCounter = 0

  while (i < lines.length) {
    const line = lines[i]

    // Fenced code block
    const fenceMatch = line.match(/^```([A-Za-z0-9_+-]*)\s*$/)
    if (fenceMatch) {
      const language = fenceMatch[1]
      const codeLines = []
      i += 1
      while (i < lines.length && !lines[i].match(/^```\s*$/)) {
        codeLines.push(lines[i])
        i += 1
      }
      if (i < lines.length) i += 1
      blocks.push(<CodeBlock key={`code-${keyCounter++}`} language={language} code={codeLines.join('\n')} />)
      continue
    }

    // Blank line
    if (!line.trim()) {
      i += 1
      continue
    }

    // Horizontal rule
    if (/^\s*(?:---+|___+|\*\*\*+)\s*$/.test(line)) {
      blocks.push(<hr className="md-hr" key={`hr-${keyCounter++}`} />)
      i += 1
      continue
    }

    // Heading
    const headingMatch = line.match(/^(#{1,4})\s+(.+)$/)
    if (headingMatch) {
      const level = headingMatch[1].length
      const Tag = `h${Math.min(level + 1, 5)}`
      blocks.push(
        <Tag className={`md-heading md-h${level}`} key={`h-${keyCounter++}`}>
          {renderInline(headingMatch[2], `h-${keyCounter}`)}
        </Tag>
      )
      i += 1
      continue
    }

    // Blockquote
    if (/^\s*>\s?/.test(line)) {
      const quoteLines = []
      while (i < lines.length && /^\s*>\s?/.test(lines[i])) {
        quoteLines.push(lines[i].replace(/^\s*>\s?/, ''))
        i += 1
      }
      blocks.push(
        <blockquote className="md-quote" key={`q-${keyCounter++}`}>
          {quoteLines.map((qLine, qi) => (
            <p key={qi}>{renderInline(qLine, `q-${keyCounter}-${qi}`)}</p>
          ))}
        </blockquote>
      )
      continue
    }

    // Ordered or unordered list (supports nested indented sub-items inside an item)
    const listMatch = line.match(/^(\s*)([-*+]|\d+\.)\s+(.*)$/)
    if (listMatch) {
      const isOrdered = /\d+\./.test(listMatch[2])
      const baseIndent = listMatch[1].length
      const items = []
      while (i < lines.length) {
        const currentMatch = lines[i].match(/^(\s*)([-*+]|\d+\.)\s+(.*)$/)
        if (!currentMatch) {
          if (!lines[i].trim()) {
            // Look ahead: continue list only if next non-empty line is another list item at same indent
            let peek = i + 1
            while (peek < lines.length && !lines[peek].trim()) peek += 1
            const nextMatch = peek < lines.length && lines[peek].match(/^(\s*)([-*+]|\d+\.)\s+(.*)$/)
            if (nextMatch && nextMatch[1].length >= baseIndent) {
              i = peek
              continue
            }
          }
          break
        }
        const indent = currentMatch[1].length
        const itemText = currentMatch[3]
        if (indent === baseIndent && /\d+\./.test(currentMatch[2]) === isOrdered) {
          items.push({ text: itemText, children: [] })
          i += 1
        } else if (indent > baseIndent && items.length > 0) {
          items[items.length - 1].children.push({
            ordered: /\d+\./.test(currentMatch[2]),
            text: itemText,
          })
          i += 1
        } else {
          break
        }
      }
      const ListTag = isOrdered ? 'ol' : 'ul'
      blocks.push(
        <ListTag className="md-list" key={`list-${keyCounter++}`}>
          {items.map((item, idx) => (
            <li key={idx}>
              <span>{renderInline(item.text, `li-${keyCounter}-${idx}`)}</span>
              {item.children.length > 0 && (
                <ul className="md-list md-sublist">
                  {item.children.map((child, ci) => (
                    <li key={ci}>{renderInline(child.text, `sli-${keyCounter}-${idx}-${ci}`)}</li>
                  ))}
                </ul>
              )}
            </li>
          ))}
        </ListTag>
      )
      continue
    }

    // Paragraph (coalesce consecutive plain lines)
    const paraLines = []
    while (
      i < lines.length &&
      lines[i].trim() &&
      !lines[i].match(/^```/) &&
      !lines[i].match(/^(#{1,4})\s+/) &&
      !lines[i].match(/^\s*>\s?/) &&
      !lines[i].match(/^\s*(?:---+|___+|\*\*\*+)\s*$/) &&
      !lines[i].match(/^(\s*)([-*+]|\d+\.)\s+/)
    ) {
      paraLines.push(lines[i])
      i += 1
    }
    blocks.push(
      <p className="md-p" key={`p-${keyCounter++}`}>
        {paraLines.map((pLine, pi) => (
          <span key={pi}>
            {pi > 0 && <br />}
            {renderInline(pLine, `p-${keyCounter}-${pi}`)}
          </span>
        ))}
      </p>
    )
  }

  return <div className="md-body">{blocks}</div>
}
