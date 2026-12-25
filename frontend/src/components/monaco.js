/**
 * The Monaco editor, known from VS Code, with only the parts that we use. It comes from our
 * own server, so no other company learns who practises here.
 */
import { editor as monaco } from 'monaco-editor/editor.js'
import EditorWorker from 'monaco-editor/editor/editor.worker.js?worker'

import 'monaco-editor/features/codicon/register.js'
import 'monaco-editor/features/bracketMatching/register.js'
import 'monaco-editor/features/clipboard/register.js'
import 'monaco-editor/features/codeEditor/register.js'
import 'monaco-editor/features/comment/register.js'
import 'monaco-editor/features/cursorUndo/register.js'
import 'monaco-editor/features/find/register.js'
import 'monaco-editor/features/folding/register.js'
import 'monaco-editor/features/indentation/register.js'
import 'monaco-editor/features/lineSelection/register.js'
import 'monaco-editor/features/linesOperations/register.js'
import 'monaco-editor/features/multicursor/register.js'
import 'monaco-editor/features/readOnlyMessage/register.js'
import 'monaco-editor/features/smartSelect/register.js'
import 'monaco-editor/editor/contrib/suggest/browser/suggestController.js'
import 'monaco-editor/features/toggleTabFocusMode/register.js'
import 'monaco-editor/features/unicodeHighlighter/register.js'
import 'monaco-editor/features/wordHighlighter/register.js'
import 'monaco-editor/features/wordOperations/register.js'
import 'monaco-editor/languages/definitions/java/register.js'

const LINE_FEED = 1

self.MonacoEnvironment = { getWorker: () => new EditorWorker() }

const styles = getComputedStyle(document.documentElement)
const token = (name) => styles.getPropertyValue(name).trim()

monaco.defineTheme('code-royale', {
  base: 'vs-dark',
  inherit: true,
  rules: Object.entries({
    '': '--text',
    comment: '--code-comment',
    keyword: '--code-keyword',
    string: '--code-string',
    number: '--code-number',
    annotation: '--code-number',
    delimiter: '--text',
  }).map(([part, name]) => ({ token: part, foreground: token(name).slice(1) })),
  colors: {
    'editor.background': token('--bg-1'),
    'editor.foreground': token('--text'),
    'editorLineNumber.foreground': token('--muted'),
    'editorLineNumber.activeForeground': token('--text'),
    'editorCursor.foreground': token('--you'),
    'editor.selectionBackground': token('--line'),
    'editor.lineHighlightBackground': token('--bg-2'),
    'editorWidget.background': token('--bg-2'),
    'editorWidget.border': token('--line'),
    'editorSuggestWidget.background': token('--bg-2'),
    'editorSuggestWidget.selectedBackground': token('--line'),
    'input.background': token('--bg-1'),
    focusBorder: token('--you'),
    // Monaco would use gold, violet and blue, which have a meaning here
    ...Object.fromEntries([1, 2, 3, 4, 5, 6].map((depth) => [`editorBracketHighlight.foreground${depth}`, token('--text')])),
    'editorBracketHighlight.unexpectedBracket.foreground': token('--danger-text'),
  },
})

// The editor measures its letters once, so the font has to be there first
await document.fonts.load(`14px ${token('--font-mono')}`).catch(() => {})

export function createEditor(element, { label, value, readOnly, onChange }) {
  const editor = monaco.create(element, {
    value,
    language: 'java',
    theme: 'code-royale',
    ariaLabel: `${label}. Press Control M, then Tab, to leave the editor.`,
    readOnly,
    automaticLayout: true,
    detectIndentation: false,
    fixedOverflowWidgets: true,
    fontFamily: token('--font-mono'),
    fontSize: 14,
    lineHeight: 22,
    minimap: { enabled: false },
    padding: { top: 12, bottom: 12 },
    scrollBeyondLastLine: false,
    tabSize: 4,
  })
  editor.onDidChangeModelContent(() => onChange(editor.getModel().getValue(LINE_FEED)))
  return {
    dispose() {
      editor.getModel()?.dispose()
      editor.dispose()
    },
  }
}
