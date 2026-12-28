# Code Royale

[![Tests](https://github.com/BandaruBharadwaj/code-royale/actions/workflows/tests.yml/badge.svg?branch=main)](https://github.com/BandaruBharadwaj/code-royale/actions/workflows/tests.yml)

**Real-time 1v1 coding battles in Java.** Two players get the same question at the same moment and write a
solution against the clock. The server runs their code in an isolated sandbox, both see live how many tests the
other one has passed, and the winner is decided by rules that nobody can argue with.

### [▶ Open the demo](https://bandarubharadwaj.github.io/code-royale/)

Watch a real battle in less than a minute, in the browser and without an account. The demo is the real website with a
recording in place of the server, see [how it works](docs/07-running.md#the-demo-on-github-pages).

[![One click on Play now, a battle against the computer, the result and the replay](docs/images/demo.gif)](https://bandarubharadwaj.github.io/code-royale/)

*Recorded on the running application. Only waiting times are cut.*

**No opponent at hand?** One click on **Play now** starts a battle against the computer, without an account.

## What it can do

| | |
|---|---|
| **Live battles** | Challenge a friend with a link, meet a random opponent with a similar rating, or play the computer |
| **Safe code execution** | Code runs in Judge0 with limits for time, memory, processes and network. The application never runs it |
| **Fair scoring** | Correctness first, then time and efficiency. The battle ends as soon as nobody can catch up |
| **Replays** | Watch a finished battle again: both codes, every submission, and the points over time |
| **Progress** | Elo rating, XP, five ranks, 16 achievements, daily streak, coins and leaderboards |
| **Practice** | The same questions without a clock, with a code editor in the browser |
| **Admin area** | Write questions, check them in the sandbox, publish them |

![A running battle: question, editor, clock and the progress of both players](docs/images/battle.png)

![The replay with the points of both players over time and their code side by side](docs/images/replay.png)

## How it is built

```mermaid
flowchart LR
    UI["React website<br/>Monaco editor"]
    API["Spring Boot<br/>modular monolith"]
    J0["Judge0 sandbox<br/>runs players' code,<br/>never knows the answers"]
    PG[("PostgreSQL<br/>permanent data")]
    RD[("Redis<br/>waiting line")]

    UI -- "REST, JWT" --> API
    API -- "WebSocket" --> UI
    API --> J0
    API --> PG
    API --> RD
```

| Area | Technology |
|---|---|
| Backend | Java 21, Spring Boot 4.2, Spring Security with JWT, Spring Data JPA, WebSocket, Flyway |
| Website | React 19, Vite, Monaco Editor, React Router, plain CSS with design tokens |
| Data | PostgreSQL 18, Redis 8 with an atomic Lua script |
| Sandbox | Self-hosted Judge0 with an image of its own for Java 21 |
| Tests | JUnit 5, Testcontainers, Awaitility, Vitest, React Testing Library, GitHub Actions |

## The hard parts

**Nobody is ever in two battles.** Random opponents leave the waiting line together in
[one atomic Redis script](backend/src/main/resources/redis/waiting-line.lua). If that were ever wrong, a partial
unique index in PostgreSQL refuses the second battle. 100 players who clicked at the same moment became exactly
50 battles.

**Code from strangers is hostile code.** It runs only in the sandbox, which never learns the right answers. Test
programs that opened connections, started thousands of processes, filled the memory or tried to print hidden
tests got nothing, and the next program ran normally.

**Time must be fair.** The server's clock decides, and a slow sandbox never costs points, because the moment of
arrival counts. Measuring efficiency was harder: the same program can take up to 8 times as long on a busy
computer. After 22 programs were measured 16 times each, a new rule brought unfair point losses from about 15
in 100 battles to fewer than 1.

**A reward is never paid twice.** All XP are lines in a ledger with a unique source, saved in the same transaction
as the result. 30 solutions and 30 rematches in the same moment changed nothing about that.

**The connection will drop.** Every live message contains the whole battle and a revision number, so a browser
that missed something is right again with the next one. The backend was stopped in the middle of a real battle
and started 43 seconds later: both players kept their code and played on.

**A demo without a server.** Only the network is replaced: a recording answers every request and speaks the protocol of
the live connection, so visitors see the same code that players use. A script plays the battle on the real server and
saves every change with its time.

**The computer opponent does not cheat.** It sends real programs through the same sandbox and the same rules. Its
plan is calculated from the id of the battle, so nothing has to be saved, and a restart changes nothing.

The reasons behind these decisions are in [Architecture](docs/01-architecture.md) and [Scoring](docs/04-scoring.md).

## Tested like it matters

- **976 backend tests** with a real PostgreSQL and Redis, and **269 website tests**.
- **Do the tests notice mistakes?** 485 faults were built into copies of the code on purpose. The few that
  went unnoticed led to better tests.
- **Attacks:** scripts played the dishonest player against the running server, with forged scores, stolen ids,
  30 requests in the same moment and programs that try to escape.
- [PROJECT_STATUS.md](PROJECT_STATUS.md) lists for every phase what was tested, what went wrong, and the known
  limits.

## Run it

You need Java 21, Node.js 22 and Docker Desktop. Copy `infra/.env.example` to `infra/.env` and set your own
values. Then, in two terminals:

```powershell
.\scripts\backend.cmd
```

```powershell
.\scripts\frontend.cmd
```

Open http://localhost:5173 and click **Play now**. The first start downloads about 3.4 GB for the sandbox.
[Running the project](docs/07-running.md) explains every step, playing with two people, tests and administration.

## Documents

| Document | Answers |
|---|---|
| [Running the project](docs/07-running.md) | How to start, try, test and manage it |
| [Architecture](docs/01-architecture.md) | How the parts fit together, and why |
| [Database](docs/02-database.md) | Tables, relationships and the rules the database enforces |
| [Battle lifecycle](docs/03-battle-lifecycle.md) | Matchmaking, timer, live connection, failures |
| [Scoring](docs/04-scoring.md) | The formula, the winner rules, cheating |
| [Pages](docs/05-ui-concept.md) | Colours, wireframes, accessibility |
| [Roadmap](docs/06-roadmap.md) | Phases and risks |
| [API](API_DOCUMENTATION.md) | Every endpoint with examples |
| [Contributing](CONTRIBUTING.md) | Rules for the code |
| [Project brief](docs/00-project-brief.md) | The goals at the beginning |

## What comes next

Learning missions, Battle Royale and tournaments, hints, and a public server. See the
[roadmap](docs/06-roadmap.md).
