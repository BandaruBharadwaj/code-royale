import { useMemo } from 'react'

import { findNewLines, readJava } from './javaCode.js'
import './JavaCode.css'

/** Java to read, much lighter than the editor. Lines that are not in `before` get a mark. */
export default function JavaCode({ code, before = null, label }) {
  const lines = useMemo(() => readJava(code), [code])
  const fresh = useMemo(() => (before === null ? new Set() : findNewLines(before, code)), [before, code])

  return (
    // It can be wider than its place, and the keyboard has to be able to scroll it
    <pre className="java" aria-label={label} tabIndex={0} role="region">
      <code>
        {lines.map((parts, index) => (
          <span key={index} className={`java__line ${fresh.has(index) ? 'java__line--new' : ''}`}>
            {parts.map(({ text, kind }, part) =>
              kind ? (
                <span key={part} className={`java__${kind}`}>
                  {text}
                </span>
              ) : (
                text
              ),
            )}
            {'\n'}
          </span>
        ))}
      </code>
    </pre>
  )
}
