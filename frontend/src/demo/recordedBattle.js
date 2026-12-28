import { applyChange } from './textChange.js'

/** Around everything that happens, the recording runs at its real speed, so that nobody misses it. */
const BEFORE_MS = 500
const AFTER_MS = 2500

const TYPING_SPEED = 3
const WAITING_SPEED = 12

/** One step for every letter. An editor adds the spaces of a new line by itself. */
const KEYS = /\n[^\S\n]*|[^\n]/g

/**
 * Tells what the recorded battle looked like at any moment. All times are milliseconds after its
 * beginning. The file recording.json is written by scripts/record-demo.mjs.
 */
export function readBattle({ states, news, typing }) {
  const start = states.find(({ battle }) => battle.question)
  const lengthOf = (code) => code?.length ?? 0

  /** The last one that had happened by then. */
  const latest = (events, time) => events.findLast(({ at }) => at <= time)

  /** How many programs the player had sent by then. */
  const countSent = (time) => lengthOf(latest(states, time)?.battle.you.attempts)

  return {
    end: Math.max(states.at(-1).at, news.at(-1)?.at ?? 0),
    /** The first letter appears here, so the editor has to be there. */
    firstLetterAt: typing[0].from,

    stateAt: (time) => latest(states, time).battle,

    /** The list of notifications after the last change, or undefined if nothing is new. */
    newsAt: (time) => latest(news, time)?.list,

    /** What stands in the editor, as { code, caret }. The caret is null until the first letter. */
    editorAt(time) {
      const untouched = { code: start.battle.question.starterCode, caret: null }
      return typing.reduce((editor, { from, to, offset, remove, insert }) => {
        if (time < from) return editor
        const keys = insert.match(KEYS) ?? []
        const share = Math.min(1, (time - from) / (to - from))
        const typed = keys.slice(0, Math.round(keys.length * share)).join('')
        return { code: applyChange(editor.code, { offset, remove, insert: typed }), caret: offset + typed.length }
      }, untouched)
    },

    /** The part of the page where something is happening. Small windows show only one at a time. */
    viewAt(time) {
      const hasBegun = typing.filter(({ from }) => from <= time).length
      if (hasBegun === 0) return 'question'
      return countSent(time) >= hasBegun ? 'tests' : 'code'
    },

    speedAt(time) {
      if (states.some(({ at }) => time >= at - BEFORE_MS && time < at + AFTER_MS)) return 1
      return typing.some(({ from, to }) => time >= from && time < to) ? TYPING_SPEED : WAITING_SPEED
    },
  }
}
