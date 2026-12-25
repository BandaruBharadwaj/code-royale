import { VERDICTS } from './verdicts.js'
import './Verdict.css'

export default function Verdict({ of: verdict }) {
  const look = { PASSED: 'passed', NOT_RUN: 'open' }[verdict] ?? 'failed'
  return <span className={`verdict verdict--${look}`}>{VERDICTS[verdict]}</span>
}
