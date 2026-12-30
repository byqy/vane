// @vitest-environment jsdom
import { describe, expect, it } from 'vitest'
import { sanitizeHtml, sanitizeUrl } from './sanitize'

describe('sanitizeHtml', () => {
  it('removes script, svg, iframe, and inline event handlers', () => {
    const dirty = '<p onclick="alert(1)">ok</p><script>alert(2)</script><svg><script>x</script></svg><iframe src="https://evil.com">y</iframe><img src="https://example.com/a.png" onerror="alert(3)">'
    const clean = sanitizeHtml(dirty)
    expect(clean).not.toContain('script')
    expect(clean).not.toContain('onclick')
    expect(clean).not.toContain('onerror')
    expect(clean).not.toContain('iframe')
    expect(clean).not.toContain('svg')
    expect(clean).toContain('<p>ok</p>')
  })

  it('blocks javascript:, data:, and protocol-relative urls', () => {
    expect(sanitizeUrl('javascript:alert(1)')).toBeNull()
    expect(sanitizeUrl('data:text/html,<script>alert(1)</script>')).toBeNull()
    expect(sanitizeUrl('//evil.com/x')).toBeNull()
    expect(sanitizeUrl('https://example.com/path')).toBe('https://example.com/path')
    expect(sanitizeUrl('/about')).toBe('/about')
  })

  it('adds rel=noopener noreferrer for target=_blank', () => {
    const clean = sanitizeHtml('<a href="https://example.com" target="_blank">go</a>')
    expect(clean).toContain('rel="noopener noreferrer"')
  })
})
