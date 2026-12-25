import { useEffect, useRef, useState } from 'react'

import './CodeEditor.css'

/**
 * An editor for Java. It keeps its text itself and only reports changes. To replace the
 * text, give the component a new key.
 */
export default function CodeEditor({ label, initialValue, readOnly = false, onChange }) {
  const box = useRef(null)
  const start = useRef({ label, value: initialValue, readOnly })
  const report = useRef(onChange)
  const [state, setState] = useState('loading')

  useEffect(() => {
    report.current = onChange
  }, [onChange])

  useEffect(() => {
    let editor = null
    let closed = false
    // Loaded only when someone needs it, because it is larger than the rest of the website
    import('./monaco.js')
      .then(({ createEditor }) => {
        if (closed) return
        editor = createEditor(box.current, { ...start.current, onChange: (value) => report.current(value) })
        setState('ready')
      })
      .catch(() => {
        if (!closed) setState('failed')
      })
    return () => {
      closed = true
      editor?.dispose()
    }
  }, [])

  return (
    <div className="code-editor">
      {state === 'loading' && (
        <p className="code-editor__note" role="status">
          Loading the editor…
        </p>
      )}
      {state === 'failed' ? (
        <>
          <p className="code-editor__note" role="alert">
            The full editor could not be loaded. This simple one keeps your code too.
          </p>
          <textarea
            aria-label={label}
            defaultValue={initialValue}
            readOnly={readOnly}
            spellCheck={false}
            onChange={(event) => onChange(event.target.value)}
          />
        </>
      ) : (
        <div className="code-editor__box" ref={box} />
      )}
    </div>
  )
}
