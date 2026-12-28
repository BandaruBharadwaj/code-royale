/**
 * Records what the demo on GitHub Pages shows. It needs a running server with an empty database:
 *
 *   node scripts/record-demo.mjs http://127.0.0.1:8080
 *
 * The script creates eight players who practise and battle, and a guest who plays the computer. Everything
 * goes through the public API, so every score and verdict comes from the real server and the real sandbox.
 * Then it saves the answers for all pages, and every state of the guest's battle with its time.
 */
import { randomBytes, randomUUID } from 'node:crypto'
import { readdirSync, readFileSync, writeFileSync } from 'node:fs'

import { findChange } from '../src/demo/textChange.js'

const SERVER = `${process.argv[2] ?? 'http://127.0.0.1:8080'}/api/v1`
const RECORDING = new URL('../src/demo/recording.json', import.meta.url)
const RESOURCES = new URL('../../backend/src/main/resources/', import.meta.url)

const PLAYERS = [
  { username: 'Asha', displayName: 'Asha R.', avatarKey: 'bolt', practice: 10, bio: 'One battle at a time.' },
  { username: 'Chen', displayName: 'Chen W.', avatarKey: 'shield', practice: 8, bio: 'I read the question twice.' },
  { username: 'Diego', displayName: 'Diego', avatarKey: 'flame', practice: 6, bio: 'Always up for a rematch.' },
  { username: 'Emma', displayName: 'Emma K.', avatarKey: 'star', practice: 5, bio: 'Second-year student.' },
  { username: 'Farid', displayName: 'Farid', avatarKey: 'crown', practice: 4, bio: null },
  { username: 'Grace', displayName: 'Grace O.', avatarKey: 'bolt', practice: 3, bio: 'Tests first, coffee second.' },
  { username: 'Hiro', displayName: 'Hiro', avatarKey: 'shield', practice: 2, bio: null },
  { username: 'Ivy', displayName: 'Ivy L.', avatarKey: 'flame', practice: 1, bio: 'New here!' },
]

/** Who plays whom. The first one of each pair wins. */
const ROUNDS = [
  ['Asha-Ivy', 'Chen-Hiro', 'Diego-Grace', 'Emma-Farid'],
  ['Asha-Hiro', 'Chen-Ivy', 'Farid-Diego', 'Emma-Grace'],
  ['Asha-Grace', 'Chen-Farid', 'Diego-Ivy', 'Hiro-Emma'],
  ['Chen-Asha', 'Diego-Hiro', 'Emma-Ivy', 'Grace-Farid'],
  ['Asha-Diego', 'Emma-Chen', 'Farid-Hiro', 'Ivy-Grace'],
]

/** The battle that visitors see. The times are seconds after the start of the battle. */
const QUESTION = 'energy-refills'
const SOLUTION = `import java.util.*;

class Solution {

    int countDrinks(int full, int exchange) {
        int drinks = full;
        int empty = full;
        while (empty >= exchange) {
            int fresh = empty / exchange;
            drinks += fresh;
            empty = empty % exchange + fresh;
        }
        return drinks;
    }
}
`
/** Passes all public tests, but it forgets the empty cans that are left over. */
const MISTAKE = SOLUTION.replace('empty % exchange + fresh', 'fresh')
const FIRST_LETTER = 4
const FIRST_SUBMISSION = 36
const SECOND_SUBMISSION = 100

const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms))
const slugs = readdirSync(new URL('questions/', RESOURCES)).map((file) => file.replace('.yaml', ''))
const solutions = Object.fromEntries(slugs.map((slug) => [slug, readSolution(slug)]))
const firstTry = (slug) => readFileSync(new URL(`computer/${slug}/first-try.java`, RESOURCES), 'utf8')

/** The program below "referenceSolution: |" in the file of a question. */
function readSolution(slug) {
  const lines = readFileSync(new URL(`questions/${slug}.yaml`, RESOURCES), 'utf8').split(/\r?\n/)
  const rest = lines.slice(lines.indexOf('referenceSolution: |') + 1)
  const end = rest.findIndex((line) => /^\S/.test(line))
  return rest.slice(0, end).map((line) => line.slice(2)).join('\n')
}

async function call(token, method, path, body, headers = {}) {
  const answer = await fetch(SERVER + path, {
    method,
    headers: { 'Content-Type': 'application/json', ...(token && { Authorization: `Bearer ${token}` }), ...headers },
    body: body && JSON.stringify(body),
  })
  const text = await answer.text()
  if (!answer.ok) throw new Error(`${method} ${path}: ${answer.status} ${text}`)
  return text ? JSON.parse(text) : null
}

const send = (token, path, sourceCode) => call(token, 'POST', path, { sourceCode }, { 'Idempotency-Key': randomUUID() })

/** Asks again until the answer fits. On a busy computer, the sandbox can need a long time. */
async function until(ask, fits, seconds = 180) {
  const end = Date.now() + seconds * 1000
  for (;;) {
    const answer = await ask()
    if (fits(answer)) return answer
    if (Date.now() > end) throw new Error(`No fitting answer in ${seconds} seconds: ${JSON.stringify(answer)}`)
    await sleep(100)
  }
}

async function practise(token, slug) {
  const { id } = await send(token, `/questions/${slug}/submissions`, solutions[slug])
  const { status } = await until(
    () => call(token, 'GET', `/submissions/${id}`),
    (answer) => !['QUEUED', 'RUNNING'].includes(answer.status),
  )
  if (status !== 'ACCEPTED') throw new Error(`Our solution of ${slug} got ${status}`)
}

async function battle(winner, loser, difficulty) {
  const { id, inviteCode } = await call(winner, 'POST', '/battles/challenges', { difficulty })
  await call(loser, 'POST', `/battles/challenges/${inviteCode}/join`)
  await Promise.all([winner, loser].map((token) => call(token, 'POST', `/battles/${id}/ready`)))
  const ask = () => call(winner, 'GET', `/battles/${id}`)
  const { question } = await until(ask, ({ status }) => status === 'IN_PROGRESS')
  await send(loser, `/battles/${id}/submissions`, firstTry(question.slug))
  await send(winner, `/battles/${id}/submissions`, solutions[question.slug])
  await until(ask, ({ you, status }) => status !== 'IN_PROGRESS' || you.attempts.at(-1)?.checked)
  if ((await ask()).status === 'IN_PROGRESS') await call(loser, 'POST', `/battles/${id}/surrender`)
  const { result } = await until(ask, ({ status }) => status === 'COMPLETED')
  if (result.outcome !== 'WIN') throw new Error(`Unexpected result: ${result.outcome}`)
}

/** Eight players with different experience, so that profiles and leaderboards have something to show. */
async function fillServer() {
  const tokens = {}
  await Promise.all(
    PLAYERS.map(async ({ username, displayName, avatarKey, practice, bio }) => {
      const email = `${username.toLowerCase()}@example.com`
      const password = randomBytes(16).toString('hex')
      const { accessToken } = await call(null, 'POST', '/auth/register', { username, email, password })
      tokens[username] = accessToken
      await call(accessToken, 'PATCH', '/users/me', { displayName, avatarKey, bio })
      for (const slug of slugs.slice(0, practice)) await practise(accessToken, slug)
    }),
  )
  console.log('The players have practised')
  for (const [round, pairs] of ROUNDS.entries()) {
    const difficulty = ['EASY', 'MEDIUM', 'EASY', 'HARD', 'MEDIUM'][round]
    await Promise.all(
      pairs.map((pair) => {
        const [winner, loser] = pair.split('-')
        return battle(tokens[winner], tokens[loser], difficulty)
      }),
    )
    console.log(`Round ${round + 1} of ${ROUNDS.length} is over`)
  }
}

/** The answers for every page that this guest can open, by their address. */
async function recordPages(token, { username }) {
  const pages = {}
  const record = async (path) => (pages[path] = await call(token, 'GET', path))
  const { month } = (await record('/leaderboards?board=MONTH')).season
  await Promise.all([
    ...[`/leaderboards?board=MONTH&month=${month}`, '/leaderboards?board=RATING', '/leaderboards?board=XP'].map(record),
    ...['/users/me/progress', '/users/me/avatars', '/notifications', '/achievements', '/battles'].map(record),
    ...['/questions', '/practice/solved', '/matchmaking/queue'].map(record),
    ...slugs.map((slug) => record(`/questions/${slug}`)),
    ...[username, ...PLAYERS.map((player) => player.username)].flatMap((name) => [
      record(`/players/${name}`),
      record(`/players/${name}/achievements`),
    ]),
  ])
  return pages
}

/** A new guest and a battle with our question. Which question comes is up to the server. */
async function startGuestBattle() {
  for (;;) {
    const { accessToken: token, user } = await call(null, 'POST', '/auth/guest')
    const before = await recordPages(token, user)
    const first = await call(token, 'POST', '/battles/computer', { difficulty: 'EASY' })
    const { question } = await until(
      () => call(token, 'GET', `/battles/${first.id}`),
      ({ status }) => status === 'IN_PROGRESS',
    )
    if (question.slug === QUESTION) return { token, user, before, first }
    await call(token, 'POST', `/battles/${first.id}/surrender`)
    console.log(`The question was ${question.slug}, trying again`)
  }
}

const withoutTime = (answer) => JSON.stringify({ ...answer, serverTime: undefined })

/** Plays the battle and saves every change of it with its time. */
async function playGuestBattle({ token, user, before, first }) {
  const zero = Date.parse(first.serverTime)
  const states = [{ at: 0, battle: first }]
  const news = []
  const ask = () => call(token, 'GET', `/battles/${first.id}`)
  const timeOf = (answer) => Date.parse(answer.serverTime) - zero
  const secondsIn = (answer) => (Date.parse(answer.serverTime) - Date.parse(first.startsAt)) / 1000
  const plan = [
    { second: FIRST_SUBMISSION, code: MISTAKE },
    { second: SECOND_SUBMISSION, code: SOLUTION },
  ]
  let notifications = before['/notifications']
  for (;;) {
    const answer = await ask()
    const last = states.at(-1).battle
    if (withoutTime(answer) !== withoutTime(last)) states.push({ at: timeOf(answer), battle: answer })
    const list = await call(token, 'GET', '/notifications')
    if (withoutTime(list) !== withoutTime(notifications)) news.push({ at: timeOf(list), list })
    notifications = list
    if (answer.status === 'COMPLETED' && news.length > 0) break
    if (plan.length > 0 && secondsIn(answer) >= plan[0].second) {
      await send(token, `/battles/${first.id}/submissions`, plan.shift().code)
    }
    await sleep(60)
  }
  const start = Date.parse(first.startsAt) - zero
  const periodOf = (from, to) => ({ from: start + from * 1000, to: start + to * 1000 })
  const after = await recordPages(token, user)
  return {
    recordedAt: first.serverTime,
    user,
    battle: {
      id: first.id,
      states,
      news,
      replay: await call(token, 'GET', `/battles/${first.id}/replay`),
      // What appears in the editor, and when
      typing: [
        { ...periodOf(FIRST_LETTER, FIRST_SUBMISSION - 2), ...typedFromStart(states, MISTAKE) },
        { ...periodOf(SECOND_SUBMISSION - 8, SECOND_SUBMISSION - 2), ...findChange(MISTAKE, SOLUTION) },
      ],
    },
    pages: before,
    // Only what is different after the battle
    pagesAfter: Object.fromEntries(
      Object.entries(after).filter(([path, page]) => withoutTime({ page }) !== withoutTime({ page: before[path] })),
    ),
  }
}

/** Where the first line of the method begins, and where the last one ends. */
const findBody = (code) => [code.indexOf(') {\n') + 12, code.lastIndexOf('\n    }\n}')]

/** The first program is typed as a whole. Only the brackets were there before. */
function typedFromStart(states, code) {
  const { starterCode } = states.find(({ battle }) => battle.question).battle.question
  const [[offset, end], body] = [findBody(starterCode), findBody(code)]
  return { offset, remove: end - offset, insert: code.slice(...body) }
}

await fillServer()
console.log('Now the guest plays the computer. This takes about three minutes.')
const recording = await playGuestBattle(await startGuestBattle())
writeFileSync(RECORDING, `${JSON.stringify(recording, null, 1)}\n`)
const { states, news } = recording.battle
const seconds = Math.round(states.at(-1).at / 1000)
console.log(`Saved ${states.length} states of the battle and ${news.length} notifications, ${seconds} seconds long`)
