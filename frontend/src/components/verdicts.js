/** What we call the verdicts of the server, for a whole program and for one test. */
export const VERDICTS = {
  ACCEPTED: 'Accepted',
  PASSED: 'Passed',
  WRONG_ANSWER: 'Wrong answer',
  TIME_LIMIT: 'Too slow',
  MEMORY_LIMIT: 'Too much memory',
  RUNTIME_ERROR: 'Crashed',
  COMPILE_ERROR: 'Does not compile',
  NOT_RUN: 'Not run',
}

const countPassed = (tests) => tests.filter((test) => test.passed ?? test.verdict === 'PASSED').length

/** One sentence about a run on the public tests. */
export function describeRun({ verdict, tests }) {
  if (verdict === 'ACCEPTED') return 'All public tests passed. Submit your code to try the hidden ones too.'
  if (verdict === 'COMPILE_ERROR') return 'Your code does not compile.'
  return `${VERDICTS[verdict]}: ${countPassed(tests)} of ${tests.length} public tests passed.`
}

/** One or two sentences about a submission. */
export function describeSubmission({ status, tests }) {
  if (status === 'SYSTEM_ERROR') {
    return 'The sandbox failed, so your code was not checked. It is not your fault. Submit it again in a minute.'
  }
  if (status === 'ACCEPTED') return `Accepted! Your code passed all ${tests.length} tests.`
  if (status === 'COMPILE_ERROR') return 'Your code does not compile.'
  const next = tests.every((test) => test.hidden || test.passed)
    ? 'It works for the public tests, so think of unusual inputs.'
    : 'Run your code to see what happens in the public tests.'
  return `${VERDICTS[status]}: ${countPassed(tests)} of ${tests.length} tests passed. ${next}`
}

/** A code in a replay, in a few words. */
export function describeCode({ status, testsPassed, testsTotal }) {
  if (status === 'SYSTEM_ERROR') return 'could not be checked'
  const verdict = VERDICTS[status].toLowerCase()
  return status === 'COMPILE_ERROR' ? verdict : `${verdict}, ${testsPassed} of ${testsTotal} tests`
}

export function describeEffort({ runtimeMs, memoryKb }) {
  return `It used ${(runtimeMs / 1000).toFixed(2)} seconds and ${Math.round(memoryKb / 1024)} MB, including the start of Java.`
}
