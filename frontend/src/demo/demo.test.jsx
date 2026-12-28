import { act, configure, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { BrowserRouter } from 'react-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import { createEditor } from '../test/fakeEditor.js'
import Demo from './Demo.jsx'
import { readBattle } from './recordedBattle.js'
import recording from './recording.json'
import { startDemo } from './startDemo.js'

/** Has the functions of the real editor that the autopilot uses, with a simple text behind them. */
const editors = vi.hoisted(() => ({ onCreate: null }))
vi.mock('monaco-editor/editor.js', () => {
  return { editor: { getEditors: () => [], onDidCreateEditor: (listener) => (editors.onCreate = listener) } }
})

// Every test opens the whole website, which takes its time on a busy computer
vi.setConfig({ testTimeout: 30_000 })
configure({ asyncUtilTimeout: 5000 })

const { battle, user } = recording
const { question } = battle.states.at(-1).battle
const read = readBattle(battle)

let demo

/** Like opening an address in a new tab. What the tab remembers stays there. */
function visit(path) {
  window.history.pushState(null, '', path)
  demo = startDemo({ isStartPage: () => location.pathname === '/' })
  return render(
    <BrowserRouter>
      <Demo {...demo} />
    </BrowserRouter>,
  )
}

const press = (name) => userEvent.click(screen.getByRole('button', { name }))
const follow = (name) => userEvent.click(screen.getByRole('link', { name }))
const bar = () => screen.getByRole('complementary', { name: 'About this demo' })
const title = (name) => screen.findByRole('heading', { level: 1, name })

/** The countdown lasts only five seconds, so a test must not depend on seeing it. */
async function skip() {
  await userEvent.click(await screen.findByRole('button', { name: 'Skip to the result' }))
  await title('Victory')
}

/** Until the website knows whether somebody is signed in, the button does nothing. */
async function pressPlay() {
  const button = screen.getByRole('button', { name: 'Play now' })
  await waitFor(() => expect(button).toHaveAttribute('aria-disabled', 'false'))
  await userEvent.click(button)
}

async function playToTheEnd() {
  await pressPlay()
  await skip()
}

beforeEach(() => sessionStorage.clear())

afterEach(() => {
  // Otherwise the battle would go on in the next test
  act(() => demo.playback.finish())
  window.history.pushState(null, '', '/')
})

describe('the start page', () => {
  it('says that this is a recording and invites to watch it', async () => {
    visit('/')
    expect(bar()).toHaveTextContent('Recorded demo. Watch a real battle in less than a minute, without an account.')
    expect(within(bar()).getByRole('link', { name: 'Code on GitHub' })).toHaveAttribute(
      'href',
      'https://github.com/BandaruBharadwaj/code-royale',
    )
    expect(await screen.findByRole('button', { name: 'Play now' })).toBeInTheDocument()
  })

  it.each(['Log in', 'Create your account'])('has no form behind %j', async (link) => {
    visit('/')
    await follow(link)
    expect(await title('No account needed')).toBeInTheDocument()
    expect(screen.queryByRole('textbox')).not.toBeInTheDocument()
    await follow('Look around')
    expect(await title(`Ready, ${user.displayName}?`)).toBeInTheDocument()
  })
})

describe('the battle', () => {
  it('starts with one click, and one more leads to the result', async () => {
    visit('/')
    await playToTheEnd()
    expect(screen.getByText('10 of 10 tests passed')).toBeInTheDocument()
    expect(location.pathname).toBe(`/battle/${battle.id}`)
    expect(within(bar()).queryByRole('button')).not.toBeInTheDocument()
  })

  it('shows every state of the recording with the right clock', async () => {
    vi.useFakeTimers({ shouldAdvanceTime: true })
    try {
      visit('/')
      const user = userEvent.setup({ advanceTimers: vi.advanceTimersByTime })
      await user.click(await screen.findByRole('button', { name: 'Play now' }))
      await title('Get ready')
      const seen = new Set()
      for (let step = 0; step < 700 && demo.playback.get().isRunning; step++) {
        await act(() => vi.advanceTimersByTimeAsync(100))
        const { time, isRunning } = demo.playback.get()
        if (!isRunning) break
        const { deadlineAt, clinchedAt, status } = read.stateAt(time)
        if (status !== 'IN_PROGRESS') continue
        seen.add(within(screen.getByRole('region', { name: 'Feed' })).queryAllByRole('listitem').length)
        const left = Math.ceil((Date.parse(clinchedAt ?? deadlineAt) - Date.parse(recording.recordedAt) - time) / 1000)
        const [minutes, seconds] = screen.getByRole('timer').textContent.split(':').map(Number)
        expect(Math.abs(minutes * 60 + seconds - left)).toBeLessThanOrEqual(2)
      }
      expect(demo.playback.get().isRunning).toBe(false)
      expect([...seen]).toEqual([0, 1, 2, 3])
      expect(await title('Victory')).toBeInTheDocument()
    } finally {
      vi.useRealTimers()
    }
  }, 60_000)

  it('can be watched again, with a new address', async () => {
    visit('/')
    await playToTheEnd()
    await press('Rematch')
    await waitFor(() => expect(location.pathname).not.toBe(`/battle/${battle.id}`))
    await skip()
    await follow('Watch the replay')
    expect(await title(question.title)).toBeInTheDocument()
  })

  it('keeps its result after a reload', async () => {
    const page = visit('/')
    await playToTheEnd()
    page.unmount()
    visit(location.pathname)
    expect(await title('Victory')).toBeInTheDocument()
  })

  it('starts for somebody who was sent its address', async () => {
    visit(`/battle/${battle.id}`)
    expect(await title('Get ready')).toBeInTheDocument()
    expect(bar()).toHaveTextContent('Playing at real speed')
  })

  it('goes on while the visitor looks at other pages', async () => {
    visit('/arena')
    await userEvent.click(await screen.findByRole('button', { name: 'Play the computer' }))
    const arena = { level: 1, name: `Ready, ${user.displayName}?` }
    await waitFor(() => expect(screen.queryByRole('heading', arena)).not.toBeInTheDocument())
    expect(location.pathname).toBe(`/battle/${battle.id}`)
    act(() => window.history.back())
    await screen.findByRole('heading', arena)
    expect(await screen.findByText(/^Your battle against Royale Bot is running!/)).toBeInTheDocument()
    await follow('Go there')
    expect(location.pathname).toBe(`/battle/${battle.id}`)
    expect(demo.playback.get()).toMatchObject({ id: battle.id, isRunning: true })
  })
})

describe('the other pages', () => {
  it.each([
    ['/leaderboard', 'Leaderboard'],
    ['/leaderboard?board=RATING', 'Leaderboard'],
    ['/achievements', 'Achievements'],
    ['/practice', 'Practice arena'],
    ['/players/Asha', 'Asha R.'],
    [`/players/${user.username}`, user.displayName],
    [`/battle/${battle.id}/replay`, question.title],
    ['/battle/find', /./],
  ])('opens %s directly', async (path, heading) => {
    visit(path)
    expect(await title(heading)).toBeInTheDocument()
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
    expect(bar()).toHaveTextContent(/Real answers of the real server from \w+ \d+, \d{4}\./)
  })

  it('changes after the battle, as the real ones did', async () => {
    visit('/')
    await playToTheEnd()
    await follow('Back to the arena')
    expect(await screen.findByRole('link', { name: new RegExp(question.title) })).toBeInTheDocument()
    expect(await screen.findByRole('button', { name: 'Notifications, 1 new' })).toBeInTheDocument()
  })

  it.each([
    ['Find a match', 'nobody is waiting here'],
    ['Challenge a friend', 'nobody is waiting here'],
  ])('explains why %j does nothing', async (button, reason) => {
    visit('/arena')
    await userEvent.click(await screen.findByRole('button', { name: button }))
    expect(await screen.findByRole('alert')).toHaveTextContent(reason)
  })

  it.each(['Run', 'Submit'])('explains why %j does nothing in practice', async (button) => {
    visit(`/practice/${question.slug}`)
    await userEvent.click(await screen.findByRole('button', { name: button }))
    expect(await screen.findByText(/without a server, so it cannot run your code/)).toBeInTheDocument()
  })

  it('says it when something was not recorded', async () => {
    visit('/players/Nobody')
    expect(await screen.findByText('This page is not part of the recording.')).toBeInTheDocument()
  })
})

describe('the typing', () => {
  /** An editor on a page that belongs to a battle, or not. */
  function editorOn({ isBattle, onDispose = () => {} }) {
    let text = question.starterCode
    const room = document.createElement('div')
    room.className = isBattle ? 'room' : 'solve'
    const offsetOf = (line, column) => {
      const above = text.split('\n').slice(0, line - 1)
      return above.reduce((sum, { length }) => sum + length + 1, 0) + column - 1
    }
    return {
      getText: () => text,
      options: null,
      getContainerDomNode: () => room,
      createDecorationsCollection: () => ({ set() {} }),
      updateOptions(options) {
        this.options = options
      },
      getModel: () => ({
        getValue: () => text,
        applyEdits([{ range, text: insert }]) {
          const from = offsetOf(range.startLineNumber, range.startColumn)
          text = text.slice(0, from) + insert + text.slice(offsetOf(range.endLineNumber, range.endColumn))
        },
      }),
      revealLineInCenterIfOutsideViewport() {},
      onDidDispose: onDispose,
    }
  }

  async function startBattle() {
    visit('/')
    await pressPlay()
    await waitFor(() => expect(editors.onCreate).not.toBeNull())
  }

  it('shows the code of the recording in the editor of the battle, which is read-only', async () => {
    await startBattle()
    const editor = editorOn({ isBattle: true })
    editors.onCreate(editor)
    await waitFor(() => expect(editor.options?.readOnly).toBe(true))
    expect(editor.getText()).toBe(question.starterCode)
    act(() => demo.playback.finish())
    expect(editor.getText()).toBe(battle.replay.you.codes.at(-1).sourceCode)
  })

  it('goes on in the simple editor when the full one cannot be loaded', async () => {
    createEditor.mockImplementationOnce(() => {
      throw new Error('No editor')
    })
    visit('/')
    await pressPlay()
    const field = await screen.findByRole('textbox', undefined, { timeout: 10_000 })
    expect(screen.getByText(/The full editor could not be loaded/)).toBeInTheDocument()
    await waitFor(() => expect(field).toHaveAttribute('readonly'))
    expect(field).toHaveValue(question.starterCode)
    // Nobody waits for the full editor any longer, so the typing goes on after the first letter
    const { firstLetterAt } = read
    await waitFor(() => expect(demo.playback.get().time).toBeGreaterThan(firstLetterAt + 500), { timeout: 10_000 })
    expect(field.value).not.toBe(question.starterCode)
    expect(field).toHaveValue(read.editorAt(demo.playback.get().time).code)
  })

  it('leaves the editor of the practice page alone', async () => {
    await startBattle()
    const editor = editorOn({ isBattle: false })
    editors.onCreate(editor)
    await new Promise((resolve) => setTimeout(resolve, 50))
    act(() => demo.playback.finish())
    expect(editor.options).toBeNull()
    expect(editor.getText()).toBe(question.starterCode)
  })
})
