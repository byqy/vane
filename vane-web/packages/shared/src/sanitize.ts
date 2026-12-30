const DROP_CONTENT_TAGS = new Set([
  'script', 'style', 'iframe', 'object', 'embed', 'svg', 'math', 'form',
  'noscript', 'template', 'applet', 'textarea', 'select', 'option', 'title'
])

const ALLOWED_TAGS = new Set([
  'p', 'br', 'hr', 'strong', 'b', 'em', 'i', 'u', 's', 'del', 'ins',
  'sub', 'sup', 'h1', 'h2', 'h3', 'h4', 'h5', 'h6',
  'ul', 'ol', 'li', 'blockquote', 'pre', 'code', 'span', 'div',
  'figure', 'figcaption', 'table', 'thead', 'tbody', 'tfoot', 'tr', 'th', 'td',
  'a', 'img'
])

const ALLOWED_ATTRS: Record<string, Set<string>> = {
  a: new Set(['href', 'title', 'target', 'rel']),
  img: new Set(['src', 'alt', 'title', 'width', 'height']),
  th: new Set(['colspan', 'rowspan']),
  td: new Set(['colspan', 'rowspan']),
  code: new Set(['class'])
}

const SAFE_URL = /^(https?:|mailto:|tel:|\/(?!\/)|#)/i
const CONTROL_CHARS = /[\u0000-\u0020\u007F]+/g
const SAFE_CLASS = /^(?:language-[a-zA-Z0-9_+-]+\s*)+$/

export function sanitizeUrl(raw: string | null | undefined): string | null {
  if (!raw) return null
  const compact = raw.replace(CONTROL_CHARS, '').trim()
  if (!compact) return null
  return SAFE_URL.test(compact) ? compact : null
}

function cleanNode(node: Node, targetDoc: Document): Node | null {
  if (node.nodeType === Node.TEXT_NODE) {
    return targetDoc.createTextNode(node.textContent ?? '')
  }
  if (node.nodeType !== Node.ELEMENT_NODE) {
    return null
  }
  const el = node as Element
  const tag = el.tagName.toLowerCase()
  if (DROP_CONTENT_TAGS.has(tag)) {
    return null
  }
  if (!ALLOWED_TAGS.has(tag)) {
    const frag = targetDoc.createDocumentFragment()
    for (const child of Array.from(el.childNodes)) {
      const cleaned = cleanNode(child, targetDoc)
      if (cleaned) frag.appendChild(cleaned)
    }
    return frag
  }

  const out = targetDoc.createElement(tag)
  const allowed = ALLOWED_ATTRS[tag]
  let blankTarget = false
  if (allowed) {
    for (const attr of Array.from(el.attributes)) {
      const name = attr.name.toLowerCase()
      if (!allowed.has(name)) continue
      const val = attr.value
      if (name === 'href' || name === 'src') {
        const safe = sanitizeUrl(val)
        if (safe) out.setAttribute(name, safe)
      } else if (name === 'target') {
        if (val.trim().toLowerCase() === '_blank') {
          blankTarget = true
          out.setAttribute('target', '_blank')
        }
      } else if (name === 'rel') {
        out.setAttribute('rel', 'noopener noreferrer')
      } else if (name === 'class') {
        if (SAFE_CLASS.test(val.trim())) {
          out.setAttribute('class', val.trim())
        }
      } else if (name === 'width' || name === 'height' || name === 'colspan' || name === 'rowspan') {
        if (/^\d{1,5}$/.test(val.trim())) {
          out.setAttribute(name, val.trim())
        }
      } else {
        out.setAttribute(name, val)
      }
    }
  }
  if (tag === 'a' && blankTarget) {
    out.setAttribute('rel', 'noopener noreferrer')
  }
  for (const child of Array.from(el.childNodes)) {
    const cleaned = cleanNode(child, targetDoc)
    if (cleaned) out.appendChild(cleaned)
  }
  return out
}

/** 零依赖浏览器端富文本 HTML 白名单净化器（与后端 HtmlSanitizer 对齐）。 */
export function sanitizeHtml(html: string | null | undefined): string {
  if (!html) return ''
  if (typeof DOMParser === 'undefined') {
    return html.replace(/</g, '&lt;').replace(/>/g, '&gt;')
  }
  const parser = new DOMParser()
  const doc = parser.parseFromString(html, 'text/html')
  const container = document.createElement('div')
  for (const child of Array.from(doc.body.childNodes)) {
    const cleaned = cleanNode(child, document)
    if (cleaned) container.appendChild(cleaned)
  }
  return container.innerHTML
}
