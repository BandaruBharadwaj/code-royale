const TICK_MS = 100

/** After a computer has slept, the recording goes on where it was. */
const LONGEST_STEP_MS = 1000

/** A slow connection may need a while for the editor. After that, the recording goes on without it. */
const WAIT_FOR_EDITOR_MS = 15_000

/**
 * Plays the recorded battle. `battle` comes from recordedBattle.js. Every listener is called after each
 * step. While nobody looks at the tab, the recording waits.
 */
export function createPlayback(battle) {
  const listeners = new Set()
  let timer = null
  let last = 0
  let waited = 0
  let isEditorReady = false
  let now = { id: null, time: 0, isRunning: false, speed: 1 }

  function show(changes) {
    now = { ...now, ...changes }
    listeners.forEach((listener) => listener())
  }

  function stop() {
    clearInterval(timer)
    timer = null
  }

  function step() {
    const passed = Math.min(LONGEST_STEP_MS, Date.now() - last)
    last = Date.now()
    if (document.hidden) return
    const speed = battle.speedAt(now.time)
    let time = now.time + passed * speed
    if (!isEditorReady && now.time <= battle.firstLetterAt && time > battle.firstLetterAt) {
      waited += passed
      if (waited < WAIT_FOR_EDITOR_MS) time = battle.firstLetterAt
    }
    if (time >= battle.end) finish()
    else show({ time, speed })
  }

  function finish() {
    if (!now.isRunning) return
    stop()
    show({ time: battle.end, isRunning: false, speed: 1 })
  }

  return {
    /** { id, time, isRunning, speed }. It is a new object after every change. */
    get: () => now,

    listen(listener) {
      listeners.add(listener)
      return () => listeners.delete(listener)
    },

    /** Starts from the beginning. The recording gets the id under which visitors see it. */
    start(id) {
      stop()
      last = Date.now()
      waited = 0
      isEditorReady = false
      timer = setInterval(step, TICK_MS)
      show({ id, time: 0, isRunning: true, speed: 1 })
    },

    editorIsReady() {
      isEditorReady = true
    },

    /** Jumps to the end. */
    finish,
  }
}
