import './PageState.css'

/** What a page shows while it has nothing else to show. */
export default function PageState({ error, title }) {
  return (
    <main className="page-state wrap">
      {error ? (
        <div role="alert">
          <h1>{title}</h1>
          <p>{error}</p>
        </div>
      ) : (
        <p role="status">Loading…</p>
      )}
    </main>
  )
}
