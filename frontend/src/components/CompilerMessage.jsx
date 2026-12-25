import './CompilerMessage.css'

export default function CompilerMessage({ children }) {
  return (
    // It can be wider than its box, and only something with focus can be scrolled by keyboard
    <pre className="compiler-message" role="region" aria-label="What the compiler says" tabIndex={0}>
      {children}
    </pre>
  )
}
