import { api, publicApi } from '../api/client.js'
import { startAutopilot } from './autopilot.js'
import { createDemoServer } from './demoServer.js'
import { DemoSocket } from './DemoSocket.js'
import { createPlayback } from './playback.js'
import { readBattle } from './recordedBattle.js'
import recording from './recording.json'

/** Puts the recording in the place of the server. */
export function startDemo({ isStartPage }) {
  const battle = readBattle(recording.battle)
  const playback = createPlayback(battle)
  const adapter = createDemoServer({ recording, battle, playback, isStartPage })
  api.defaults.adapter = adapter
  publicApi.defaults.adapter = adapter
  window.WebSocket = DemoSocket
  startAutopilot({ battle, playback })
  return { playback, recordedAt: recording.recordedAt }
}
