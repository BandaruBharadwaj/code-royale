import { useEffect, useRef, useState } from 'react'

import { runInBattle, submitInBattle } from '../api/battles.js'
import { describeError } from '../api/errors.js'
import { useSecondsUntil } from './time.js'

const UNFINISHED = ['QUEUED', 'RUNNING']

const LOST = 'No connection. We keep trying to send your code.'

/**
 * Runs and sends code in a battle. `attempt` is like the one of useAttempt.js. The verdict comes
 * with the battle, so it is still there after a reload. Whoever `hasSolved` it is finished. `update`
 * shows a newer battle.
 */
export function useBattleCode(battle, hasSolved, update) {
  const { lastSubmission, nextSubmissionAt } = battle.work
  const secondsToWait = useSecondsUntil(nextSubmissionAt, battle.clockAhead)
  const isChecking = lastSubmission !== null && UNFINISHED.includes(lastSubmission.status)
  const verdict = lastSubmission !== null && !isChecking ? lastSubmission.id : null
  // What this page knows and the battle does not: a run, a refusal, or code on its way
  const [own, setOwn] = useState(null)
  const [sentCode, setSentCode] = useState(undefined)
  const abort = useRef(null)
  const latestVerdict = useRef(verdict)

  useEffect(() => {
    latestVerdict.current = verdict
  }, [verdict])

  useEffect(() => () => abort.current?.abort(), [])

  const canRun = !own?.isWaiting && !(isChecking && secondsToWait > 0)
  // Seconds count, so submitting neither waits for a run nor for a slow sandbox
  const canSubmit = !hasSolved && !(own?.isWaiting && own.kind === 'submit') && secondsToWait === 0

  async function start(kind, code) {
    if (!(kind === 'run' ? canRun : canSubmit)) return
    abort.current?.abort()
    abort.current = new AbortController()
    const { signal } = abort.current
    setOwn({ kind, code, isWaiting: true })
    try {
      if (kind === 'run') {
        const result = await runInBattle(battle.id, code, signal)
        setOwn({ kind, code, result, verdict: latestVerdict.current })
      } else {
        const onProblem = () => setOwn({ kind, code, isWaiting: true, note: LOST })
        update(await submitInBattle(battle.id, code, { signal, onProblem }))
        setSentCode(code)
        setOwn(null)
      }
    } catch (error) {
      if (signal.aborted) return
      const { message, fields } = describeError(error)
      setOwn({ kind, code, error: message ?? Object.values(fields)[0], verdict: latestVerdict.current })
    }
  }

  // A verdict that arrives later is more important than an earlier run
  const isOwnNewer = own && (own.isWaiting || own.verdict === verdict)
  const submitted = lastSubmission && {
    kind: 'submit',
    code: sentCode,
    isWaiting: isChecking,
    result: isChecking ? undefined : lastSubmission,
    note: secondsToWait > 0 ? undefined : 'This takes longer than usual. The time when you sent your code counts.',
  }
  return { attempt: isOwnNewer ? own : submitted, canRun, canSubmit, isChecking, secondsToWait, start }
}
