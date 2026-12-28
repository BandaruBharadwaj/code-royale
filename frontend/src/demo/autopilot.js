import { findChange } from './textChange.js'

const LINE_FEED = 1

/** The start page comes first. Then the editor, which is large, has until the first battle to arrive. */
const LOAD_EDITOR_AFTER_MS = 1000

const READ_ONLY = 'This is a recording. The code types itself.'

/** The buttons that small windows show above the battle, in this order. */
const VIEWS = ['question', 'code', 'tests']

/** Does what the player did: types the code, and on small windows opens the part where something happens. */
export function startAutopilot({ battle, playback }) {
  let view = null
  let editors = null

  function loadEditor() {
    // Our own file brings all parts of the editor. They have to be there before anybody uses it.
    editors ??= import('../components/monaco.js')
      .then(() => import('monaco-editor/editor.js'))
      .then(({ editor: monaco }) => {
        const take = (editor) => typeIn(editor, { battle, playback })
        monaco.getEditors().forEach(take)
        // At this moment, the editor is not on the page yet
        monaco.onDidCreateEditor((editor) => setTimeout(() => take(editor)))
      })
      .catch(() => (editors = null))
  }
  setTimeout(loadEditor, LOAD_EDITOR_AFTER_MS)

  playback.listen(() => {
    const { isRunning, time } = playback.get()
    const next = isRunning ? battle.viewAt(time) : null
    if (next === view) return
    view = next
    if (next) loadEditor()
    document.querySelectorAll('.room .solve__switch button')[VIEWS.indexOf(next)]?.click()
  })

  // The website shows this simple editor when the full one does not arrive
  playback.listen(() => {
    const field = document.querySelector('.room .code-editor > textarea')
    if (!field) return
    const { code } = battle.editorAt(playback.get().time)
    field.readOnly = true
    if (field.value !== code) field.value = code
    playback.editorIsReady()
  })
}

function typeIn(editor, { battle, playback }) {
  if (!editor.getContainerDomNode().closest('.room')) return
  const marks = editor.createDecorationsCollection()
  editor.updateOptions({ readOnly: true, readOnlyMessage: { value: READ_ONLY } })

  function show() {
    const model = editor.getModel()
    if (!model) return
    const before = model.getValue(LINE_FEED)
    const { code, caret } = battle.editorAt(playback.get().time)
    if (code === before) return
    const { offset, remove, insert } = findChange(before, code)
    model.applyEdits([{ range: rangeOf(before, offset, offset + remove), text: insert }])
    const range = rangeOf(code, caret ?? 0, caret ?? 0)
    marks.set(caret === null ? [] : [{ range, options: { afterContentClassName: 'demo-caret' } }])
    editor.revealLineInCenterIfOutsideViewport(range.startLineNumber)
  }
  const stop = playback.listen(show)
  editor.onDidDispose(stop)
  show()
  playback.editorIsReady()
}

/** The editor counts lines and columns from 1. */
function rangeOf(text, from, to) {
  const [startLineNumber, startColumn] = placeOf(text, from)
  const [endLineNumber, endColumn] = placeOf(text, to)
  return { startLineNumber, startColumn, endLineNumber, endColumn }
}

function placeOf(text, offset) {
  const lines = text.slice(0, offset).split('\n')
  return [lines.length, lines.at(-1).length + 1]
}
