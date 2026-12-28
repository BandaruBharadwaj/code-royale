import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import { createPlayback } from './playback.js'

const battle = { end: 10_000, firstLetterAt: 2000, speedAt: (time) => (time >= 5000 ? 10 : 1) }

let playback

beforeEach(() => {
  vi.useFakeTimers()
  playback = createPlayback(battle)
})

afterEach(() => {
  playback.finish()
  vi.useRealTimers()
})

const passes = (ms) => vi.advanceTimersByTime(ms)

describe('the playback', () => {
  it('runs in real time, and faster where nothing happens', () => {
    playback.start('one')
    playback.editorIsReady()
    passes(5000)
    expect(playback.get()).toMatchObject({ id: 'one', time: 5000, isRunning: true, speed: 1 })
    passes(300)
    expect(playback.get()).toMatchObject({ time: 8000, speed: 10 })
    passes(300)
    expect(playback.get()).toMatchObject({ time: 10_000, isRunning: false, speed: 1 })
  })

  it('waits for the editor before the first letter, but not for ever', () => {
    playback.start('one')
    passes(10_000)
    expect(playback.get().time).toBe(2000)
    playback.editorIsReady()
    passes(1000)
    expect(playback.get().time).toBe(3000)

    playback.start('two')
    passes(16_000)
    expect(playback.get().time).toBe(2000)
    passes(2000)
    expect(playback.get().time).toBeGreaterThan(2000)
  })

  it('waits while nobody looks at the tab', () => {
    const hidden = vi.spyOn(document, 'hidden', 'get').mockReturnValue(true)
    playback.start('one')
    passes(5000)
    expect(playback.get().time).toBe(0)
    hidden.mockReturnValue(false)
    passes(1000)
    expect(playback.get().time).toBe(1000)
  })

  it('goes on where it was after the computer has slept', () => {
    playback.start('one')
    playback.editorIsReady()
    vi.setSystemTime(Date.now() + 3_600_000)
    passes(100)
    expect(playback.get().time).toBe(1000)
  })

  it('jumps to the end only once, and starts again from the beginning', () => {
    const listener = vi.fn()
    playback.start('one')
    playback.listen(listener)
    playback.finish()
    playback.finish()
    expect(listener).toHaveBeenCalledTimes(1)
    expect(playback.get()).toMatchObject({ id: 'one', time: 10_000, isRunning: false })
    playback.start('two')
    expect(playback.get()).toMatchObject({ id: 'two', time: 0, isRunning: true })
  })

  it('tells nobody who has stopped listening', () => {
    const listener = vi.fn()
    playback.listen(listener)()
    playback.start('one')
    expect(listener).not.toHaveBeenCalled()
  })
})
