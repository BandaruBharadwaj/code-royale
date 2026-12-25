import './ExampleTest.css'

/** A public test: what your method gets and what it should return. */
export default function ExampleTest({ test }) {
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
    </dl>
  )
}
