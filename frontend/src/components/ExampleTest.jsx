import './ExampleTest.css'

/** A public test: what your method gets and what it should return. After a run also what it did. */
export default function ExampleTest({ test, outcome = null }) {
  return (
    <dl className="example-test">
      {test.arguments.map((argument) => (
        <div key={argument.name}>
          <dt>{argument.name}</dt>
          <dd>{argument.value}</dd>
        </div>
      ))}
      <div className="example-test__answer">
        <dt>returns</dt>
        <dd>{test.expected}</dd>
      </div>
      {outcome && <OutcomeRows outcome={outcome} />}
    </dl>
  )
}

/** What a program did in one test. It belongs in a list with the class example-test. */
export function OutcomeRows({ outcome }) {
  return (
    <>
      {outcome.answer !== null && (
        <div className="example-test__answer">
          <dt>yours</dt>
          <dd>{outcome.answer}</dd>
        </div>
      )}
      {outcome.error && (
        <div className="example-test__error">
          <dt>error</dt>
          <dd>{outcome.error}</dd>
        </div>
      )}
      {outcome.printed && (
        <div className="example-test__printed">
          <dt>printed</dt>
          <dd>{outcome.printed}</dd>
        </div>
      )}
    </>
  )
}
