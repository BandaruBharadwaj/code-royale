import { useEffect, useRef, useState } from 'react'

import './CodeEditor.css'

/** A download can also stop without an error. Nobody should wait for it during a battle. */
const LONGEST_LOADING_MS = 10_000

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
    let isWaiting = true
    function giveUp() {
      if (isWaiting) setState('failed')
      isWaiting = false
    }
    const timer = setTimeout(giveUp, LONGEST_LOADING_MS)
    // Loaded only when someone needs it, because it is larger than the rest of the website
    import('./monaco.js')
      .then(({ createEditor }) => {
        // Too late: the page is closed, or somebody already types into the simple editor
        if (!isWaiting) return
        editor = createEditor(box.current, { ...start.current, onChange: (value) => report.current(value) })
        isWaiting = false
        setState('ready')
      })
      .catch(giveUp)
      .finally(() => clearTimeout(timer))
    return () => {
      isWaiting = false
      clearTimeout(timer)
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
