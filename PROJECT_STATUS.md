# Project status

**Current phase:** 2, project setup. Finished, waiting for approval.
**Last updated:** 25 December 2026

| Phase | Status |
|---|---|
| 1. Requirements, architecture, database, UI concept, roadmap | Approved on 25 December 2026 |
| 2. Project setup and Judge0 trial | **Done, waiting for approval** |
| 3. PostgreSQL, entities, migrations | Not started |
| 4. Authentication and profiles | Not started |
| 5. Question bank and editor | Not started |
| 6. Judge0 evaluation | Not started |
| 7. Matchmaking and lobby | Not started |
| 8. Live 1v1 battles | Not started |
| 9. Scoring and results (**MVP complete**) | Not started |
| 10. XP, ranks, achievements, leaderboards | Not started |
| 11. Learning missions and other modes | Not started |
| 12. Hints and explanations | Not started |
| 13. Security review and deployment | Not started |

## Phase 2

| Part | State |
|---|---|
| Spring Boot backend with status endpoint, health check and Swagger | Done, tested |
| React website with start page, not-found page and server status | Done, tested |
| Website and backend working together | Done, tested in a browser |
| PostgreSQL and Redis in Docker | Done, tested |
| Judge0 in Docker, running Java 21 | Done, tested |

### Tested

- Backend: 9 automated tests.
- Website: 15 automated tests, code check (oxlint) and production build.
- By hand: online and offline status, the example battle, unknown addresses, and screen
  widths from 320 to 1920 pixels.
- PostgreSQL 18.7 and Redis 8.12: reading and writing, refusing a wrong password, and
  PostgreSQL keeping its data after a stop and start. Both are reachable from this computer only.
- Judge0: 11 Java programs with `infra/judge0/trial.mjs`, plus a request without our token.

| Program | Result |
|---|---|
| Correct, using Java 21 features | Accepted, right output |
| Wrong answer | Accepted, output returned as printed. Comparing it is our backend's job |
| Letters outside English | Returned unchanged |
| Does not compile | Compilation Error with the compiler's message |
| Crashes | Runtime Error with the exception |
| Endless loop | Stopped after 3 seconds of CPU time |
| Uses too much memory | Stopped at the 256 MB limit |
| Connects to the internet | Blocked |
| Reads our passwords or Judge0's files | Nothing visible |
| Starts 5,000 threads | Stopped below 100 |

## Decided

- Spring Boot 4.2.x instead of 3.x, because free support for 3.5 ended on 30 June 2026.
- The GitHub repository is private.
- The project is called Code Royale (first named Interview Battle Arena). Other projects use
  this name too, so check it again before a public launch.
- The Phase 1 design, including the scoring formula, the clinch rule, and friend challenges
  before random matchmaking.
- The project lives in `C:\Users\banda\dev\code-royale`, outside OneDrive.

## Waiting for a decision

- **Student code on Java 21 instead of Java 17.** The trial shows that 21 works. Backend and
  students would then use the same version.

## Found out about Judge0

- **It runs on WSL 2 with two settings changed.** By default its sandbox needs a Linux feature
  that WSL 2 no longer has (cgroup v1, Judge0 issue 603).
  `ENABLE_PER_PROCESS_AND_THREAD_TIME_LIMIT` and `..._MEMORY_LIMIT` switch that off.
- **The official image contains only Java 13.** Our own image adds Java 21.
- **It needs about 15 GB of disk space** and a few hundred MB of memory while idle.

### To handle in Phase 6

- **Speed:** a submission takes about 2 to 4 seconds on this computer, nearly all of it
  compiling. `received_at` decides the score, so this costs no points, but look for a faster way.
- **CPU limit:** it covers the student's own program. A second program started by it is stopped
  only by the clock limit. Judge0 then reports the real CPU time, so the backend must check it.
- **Memory limit:** 256 MB is set for Java itself. A second program started by student code is
  held back only by the 2 GB limit of the whole container. This was not tested.
- **Text format:** always use `base64_encoded=true`. Otherwise Judge0 fails on letters like é.
