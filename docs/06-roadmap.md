# 6. Roadmap, MVP, software and risks

## What to build first: the MVP

The smallest version that proves the idea:

> Two people register, one sends a challenge link, both get the same Java question at the
> same moment, both submit code, and the server fairly announces a winner.

| In the MVP | Not in the MVP |
|---|---|
| Register, log in, simple profile | Avatar shop, seasons |
| 10 checked questions | Large question bank |
| Friend challenge, then random match | Battle Royale, tournaments, boss battles |
| Live 1v1 with timer and reconnect | Spectators, chat |
| Judge0 evaluation, public and hidden tests | Hints and explanations |
| Score, winner, result page | Learning worlds |
| XP recorded once per battle | Achievements, leaderboards |

The MVP is complete at the end of **Phase 9**, with a basic XP entry brought forward from
Phase 10.

## Phases

Each phase ends with tests, updated documents, a push to GitHub, and **your approval**.

| Phase | Result | Finished when |
|---|---|---|
| 1. Design | These documents | You approve them |
| 2. Setup | Backend, frontend, Docker Compose, **Judge0 trial** | Both apps start, the page shows the backend's health, and one Java program has run in Judge0 |
| 3. Database | PostgreSQL, Flyway, first entities | Migrations run on an empty database and the constraints are tested |
| 4. Accounts | Register, login, refresh, roles, profile | A player cannot open admin pages, and tokens expire correctly |
| 5. Questions | Question bank, Monaco editor, practice page | No hidden test appears in any player-facing response |
| 6. Evaluation | Real judging of submissions | Correct, wrong, slow, crashing and non-compiling code each get the right verdict |
| 7. Matching | Friend lobby, random queue | Many players joining at once never produces a double match |
| 8. Live battle | WebSocket battle room | Two browsers finish a battle, including a dropped connection |
| 9. Scoring | Score, winner, result page | The rules in the scoring document pass as automated tests |
| 10. Progress | XP, ranks, achievements, leaderboards | Repeating an event never pays twice |
| 11. Learning and modes | Missions, quizzes, Boss Battle, Battle Royale, tournaments | Each mode is delivered and approved separately |
| 12. Hints and explanations | Hints for every question | Limits work, and hints are unavailable during a live battle |
| 13. Release | Security review, load test, deployment | A stranger can play on the public address |

### Two changes to your original plan

1. **Judge0 is tried out in Phase 2, not first met in Phase 6.** It is the riskiest part.
   If it does not run on this computer, it is better to know before building on it.
2. **Phase 11 is split.** Learning missions and three game modes are too much for one
   approval.

## Software

Checked on this computer on 25 December 2026.

| Software | Status | Needed for |
|---|---|---|
| JDK 21 (Temurin 21.0.5) | Installed | Backend. `JAVA_HOME` currently points to JDK 23, so the project will select 21 itself |
| Node.js 22.23.5, npm 10.9.9 | Installed | Frontend. New enough for Vite 8 and React Router 8 |
| VS Code | Installed | Editing |
| Git, GitHub CLI | Installed in Phase 1 | Version control |
| WSL 2 (3.0.5) | Installed in Phase 2 | Docker Desktop needs it |
| Docker Desktop (engine 29.10.2) | Installed in Phase 2 | PostgreSQL, Redis, Judge0 |
| Maven | Not needed | The Maven Wrapper in the project downloads the right version |

The computer has 15.7 GB of memory and 132 GB of free disk space, which is enough.

## External services

| Service | Phase | Cost |
|---|---|---|
| GitHub | 1 | Free |
| Judge0 | 2 | Free if self-hosted. The hosted plan's free tier was listed at 50 submissions a day; check the current price before relying on it |
| Hosting | 13 | Judge0 needs a Linux server that allows privileged containers, which many simple hosting services do not |

## Risks

| Risk | Impact | Plan |
|---|---|---|
| **Judge0 does not run on WSL 2 with its default settings.** Its sandbox needs an older Linux feature (cgroup v1) that WSL 2 no longer has (Judge0 issue 603) | Solved in Phase 2 | Two settings switch this feature off, and the trial passed. If it ever fails again, in order: hosted Judge0, Judge0 on a small Linux server, another sandbox behind the same `CodeExecutor` interface |
| The self-hosted Judge0 contains only Java 13 | Solved in Phase 2 | Our own image adds JDK 21 |
| Docker fills the memory of a 16 GB computer | Low | Judge0 used about 700 MB in Phase 6 and is limited to a few GB. Stop it when it is not needed |
| Judge0's last release is from April 2024 | Medium | Keep it off the public internet, reachable only by the backend. Review alternatives in Phase 13 |
| Many players make the leaderboards slow | Low | Calculated from the ledger with an index. The measured times are in `PROJECT_STATUS.md` |
| **One player with many accounts keeps the sandbox busy** | Medium | Each account has one place in the line and 20 programs per minute. More needs proof that an email is real, see Phase 13 |
| Hidden tests can be guessed bit by bit, because a program can decide to fail when an input starts with "a" | Low | Every platform of this kind has this gap. In battles, 20 submissions are the limit. Exchange questions now and then |
| Timing and double-finish bugs in live battles | High | One place changes battle state, with row locks, database constraints and tests that run many requests at once |
| The backend needs time to notice a lost database | Low | Done in Phase 8: a request now waits at most 5 seconds for a connection instead of 30 |
| CPU time varies between runs | Medium | Measured in Phase 9: up to 8 times for the same program on a busy computer. Wide score bands, the middle of 5 measurements for our solution, and up to 3 measurements for code that looks slow |
| Empty matchmaking queue at launch | High | Friend challenge first, and practice while waiting |
| Good questions take a lot of work | High | Start with 10. Each needs a reference solution, which the admin page checks, and known wrong solutions that must fail |
| Copied questions | Medium | Write our own statements and tests, never copy from other sites |
| Cheating with a second device | Medium | Flag suspicious patterns. It cannot be fully prevented |
| The scope is large for one beginner | High | One phase at a time, and a playable game after Phase 9 |
