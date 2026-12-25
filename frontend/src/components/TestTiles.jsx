import Verdict from './Verdict.jsx'
import './TestTiles.css'

/** The verdict of every test. Hidden ones show nothing else. */
export default function TestTiles({ tests }) {
  return (
    <ol className="test-tiles" aria-label="All tests">
      {tests.map((test, index) => (
        <li key={index} className={test.passed ? 'test-tiles__passed' : undefined} style={{ '--turn': index }}>
          <span>
            Test {index + 1}
            {test.hidden && <small> hidden</small>}
          </span>{' '}
          {test.passed ? <Verdict of="PASSED" /> : <span className="verdict verdict--failed">Not passed</span>}
        </li>
      ))}
    </ol>
  )
}
