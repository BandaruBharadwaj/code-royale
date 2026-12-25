import './Statement.css'

/**
 * The text of a question. An empty line starts a new paragraph, "- " makes a list and
 * `code` is shown as code. Everything else stays plain text, so HTML has no effect.
 */
export default function Statement({ text }) {
  return (
    <div className="statement">
      {text.split(/\n{2,}/).map((block, index) => {
        const lines = block.split('\n')
        if (!lines.every((line) => line.startsWith('- '))) return <p key={index}>{withCode(block)}</p>
        return (
          <ul key={index}>
            {lines.map((line, item) => (
              <li key={item}>{withCode(line.slice(2))}</li>
            ))}
          </ul>
        )
      })}
    </div>
  )
}

/** Every second part stood between two backticks. */
function withCode(text) {
  return text.split(/`([^`]+)`/).map((part, index) => (index % 2 ? <code key={index}>{part}</code> : part))
}
