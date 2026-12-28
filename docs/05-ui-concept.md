# 5. Pages and UI concept

## Direction

An esports broadcast, not a homework site. The screen always answers three questions: who
am I facing, how much time is left, and who is ahead.

## Visual language

| Token | Value | Use |
|---|---|---|
| `--bg-0` | `#070B1A` | Page background |
| `--bg-1` | `#0E1530` | Panels |
| `--bg-2` | `#18214A` | Raised cards, inputs |
| `--line` | `#2A3566` | Borders |
| `--text` | `#E8ECFF` | Main text |
| `--muted` | `#9AA5D1` | Secondary text |
| `--you` | `#2E9BFF` | Electric blue: always you |
| `--rival` | `#9B5CFF` | Violet: always the opponent |
| `--win` | `#2EE6A6` | Passed, victory |
| `--danger` | `#FF4D6D` | Failed, last 60 seconds |
| `--danger-text` | `#FF8EA2` | Small error texts |
| `--gold` | `#FFC24B` | Rewards only |

- **Blue is you and violet is the opponent on every screen.** Nobody has to read a label in
  the middle of a battle.
- Avatars and Java code have colours of their own (`--avatar-...`, `--code-...`), so they never
  look like a meaning. Difficulty is shown by one to three bars, not by a colour.
- Headings: Chakra Petch. Text: Inter. Code, timers and scores: JetBrains Mono, whose
  digits all have the same width, so the timer does not wobble.
- Panels have one cut corner. That single shape is the signature of the arena.
- Glow is kept for live things: the timer, the active player, a new unlock.

## Pages

| # | Page | Route | Access | Phase |
|---|---|---|---|---|
| 1 | Landing | `/` | Everyone | 2 |
| 2 | Login, registration | `/login`, `/register` | Everyone | 4 |
| 3 | Dashboard | `/arena` | Player | 4 |
| 4 | Matchmaking | `/battle/find` | Player | 7 |
| 5 | Friend lobby | `/battle/lobby/:code` | Player | 7 |
| 6 | Live battle | `/battle/:id` | Participants | 8 |
| 7 | Battle result | `/battle/:id`, after the end | Participants | 9 |
| 8 | Practice arena | `/practice`, `/practice/:slug` | Player | 5 |
| 9 | Learning worlds | `/learn`, `/learn/:world` | Player | 12 |
| 10 | Leaderboard | `/leaderboard` | Player | 10 |
| 11 | Player profile | `/players/:username` | Player | 4 |
| 12 | Achievements | `/achievements` | Player | 10 |
| 13 | Tournaments | `/tournaments` | Player | 12 |
| 14 | Replay | `/battle/:id/replay` | Participants | 11 |
| 15 | Keep the progress of a guest | `/account` | Guests | 11 |
| 16 | Admin | `/admin`, `/admin/questions/new`, `/admin/questions/:id` | Admin | 5 onwards |

```mermaid
flowchart LR
    L["Landing"] --> R["Register / Login"]
    L -- "Play now, as a guest" --> B
    R --> D["Dashboard"]
    D --> F["Find match"]
    D --> C["Friend lobby"]
    D --> P["Practice"]
    D --> W["Learning worlds"]
    D --> LB["Leaderboard"]
    D --> PR["Profile and achievements"]
    F --> B["Live battle"]
    C --> B
    B --> RS["Result"]
    RS --> RP["Replay"]
    D --> RP
    RS -- "Rematch" --> C
    RS -- "Next match" --> F
    RS -- "Study this topic" --> W
```

## Dashboard

One large action, and everything else is smaller.

```text
┌──────────────────────────────────────────────────────────────────┐
│ CODE ROYALE   Practice   Learn   Leaderboard  1,240 XP  (avatar) │
├──────────────────────────────────────────────────────────────────┤
│                                                                  │
│   READY, ASHA?                             ┌── APPRENTICE ─────┐ │
│                                            │ Rating 1084       │ │
│   [ FIND MATCH ]   [ Challenge a friend ]  │ ████░░░  to Hacker│ │
│   Easy  ( Medium )  Hard                   │ 12 W  7 L  1 D    │ │
│                                            └───────────────────┘ │
├──────────────────────────────┬───────────────────────────────────┤
│ Recent battles               │ Continue learning                 │
│ WIN   vs Ben       942 : 916 │ Collections framework    6 of 9   │
│ LOSS  vs Chen      617 : 871 │ Daily streak             4 days   │
└──────────────────────────────┴───────────────────────────────────┘
```

## Live battle

```text
┌──────────────────────────────────────────────────────────────────┐
│ (A) ASHA  1084          12:41           CHEN  1102 (C)           │
│ ██████████████░░░░ 7/10                 4/10 ░░░░░░░░░░████████  │
├───────────────────────────┬──────────────────────────────────────┤
│ TWO SUM         [EASY]    │ Solution.java                        │
│                           │                                      │
│ Given an array of whole   │  class Solution {                    │
│ numbers and a target...   │    int[] twoSum(int[] a, int t) {    │
│                           │      |                               │
│ Example                   │    }                                 │
│ a = [2,7,11], t = 9       │  }                                   │
│ gives [0,1]               │                                      │
├───────────────────────────┼──────────────────────────────────────┤
│ Feed                      │ Tests                                │
│ 07:12 Chen submitted      │ Public  [ok][ok][ok]                 │
│ 07:15 Chen passed 4/10    │ Hidden  [ok][ok][ok][ok][x][x][x]    │
├───────────────────────────┴──────────────────────────────────────┤
│ Surrender                              [ Run ]   [ SUBMIT ]      │
└──────────────────────────────────────────────────────────────────┘
```

- The two progress bars grow towards the timer from both sides, like a fighting game. They show the best
  code of each player, because that is what counts.
- The page has no menu, so the whole window belongs to the battle.
- **Run** checks public tests only and does not count. It shows the answer, the printed text and the
  error of every test. **Submit** runs all tests and shows only passed or not passed.
- The practice page works the same way. On phones, Run and Submit stay at the bottom of the screen
  and open the tests.
- In the last 60 seconds the timer turns red and pulses once per second. It does not pulse for people who
  have reduced motion in their system settings. The title of the browser tab shows the time too.
- Opponent events never cover the editor or take the keyboard focus.
- If the connection is lost, a line below the timer says so. The editor keeps working.
- As soon as one player has solved the question, a line below the timer tells both what that means, and the
  timer runs to the moment from which nobody can catch up.
- The code of a battle is kept in the browser separately from practice. After the battle, **Practise this
  question** continues with it, unless there is already code from practice.

## Result

```text
┌──────────────────────────────────────────────────────────────────┐
│                            VICTORY                               │
│              ASHA  942              916  BEN                     │
│                                                                  │
│   Correctness   800  ████████████████   ████████████████  800    │
│   Time           62  ████████           █████████          66    │
│   Efficiency     80  ████████████████   ██████████         50    │
│                                                                  │
│   + 100 XP     Rating 1084 → 1101 (+17)                          │
│                                                                  │
│   [ Rematch ]                                                    │
│   [ Next match ]   [ Practise this question ]   [ Arena ]        │
└──────────────────────────────────────────────────────────────────┘
```

The breakdown shows exactly why someone won, and a sentence below the headline says it in words, for example
"Both of you solved it, and you have more points." A defeat uses the same layout and still shows what was
earned.

- The result has no address of its own. The battle page changes when the battle is over, so a link to a
  battle always shows its current state.
- If the opponent wants to play again, the button **Rematch** changes to **Accept the rematch**.
- A battle that did not count says why, instead of showing a rating that has not changed.
- Below the XP, a list explains where they come from: battle, daily bonus, achievements, a new level or rank. It is
  left out if the battle is the only source.
- Guests see a short note that their progress exists only in this browser, with a button to sign up.
- The topic to study (Phase 12) will follow here.

## Replay

```text
┌──────────────────────────────────────────────────────────────────┐
│  Energy refills          Victory against Royale Bot, 970 : 380   │
│                                                                  │
│  1000 │                                              ●───        │
│       │           ●──────────────────────────◆───────┤           │
│     0 │───────────┘──────────────────────────┘                   │
│       ├──────────────────────○───────────────────────┤           │
│  [ Play ] [ Previous step ] [ Next step ]            00:52       │
│                                                                  │
│  ASHA   Code 1 of 2   380     │  ROYALE BOT   no code yet   0    │
│  class Solution { ...         │                                  │
└──────────────────────────────────────────────────────────────────┘
```

- The chart shows the points of both players over time. The two differ by colour **and** by the shape of their
  marks, because blue and violet look alike to some people.
- Playing always takes 20 seconds, however long the battle was. The slider, the buttons, the arrow keys and a click
  on a mark all move the same clock.
- Lines that are new in a code are marked, so it is easy to see what solved the problem.

## Rewards

- **The bell** in the header counts unread notifications. A click shows them and marks them as read.
- **New rewards and rematch offers appear at the lower left** for 9 seconds, or longer under the mouse. There they never
  cover the editor or the buttons. On phones they appear at the top.
- **During a battle there are no messages at all.** The result page shows everything afterwards.
- XP, coins, ranks and achievements are gold. Your own line in a ranking is blue, like everything that is you.
- Ranks are stripes on a shield: one for a Rookie Coder, five for a Legend.

## Motion

| Moment | Effect |
|---|---|
| Match found | The two player cards slide in. The title of the browser tab changes too, for players who are looking at another tab |
| Countdown | 3, 2, 1, then the question panel opens |
| Tests judged | Test tiles turn over one after another |
| Result | The bars of both players grow outwards to their length |
| Rank reached | Full-screen badge that can be skipped. After a battle it waits for the result page |
| Leaderboard | The lines appear one after another |

Everything ends within a second or can be skipped. If the device asks for reduced motion,
effects become simple fades.

## Responsive and accessible

- **1024 px and wider:** the full battle layout above.
- **Tablet and phone:** tabs for Question, Code and Tests. Every other page works fully. Monaco
  does not officially support phone browsers, so the editor shows a notice there.
- Pass and fail always have an icon and text, never colour alone.
- Everything can be reached by keyboard. `Ctrl+Enter` submits.
