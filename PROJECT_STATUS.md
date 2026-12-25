# Project status

**Current phase:** 2, project setup. The two apps are done, the Docker part is open.
**Last updated:** 25 December 2026

| Phase | Status |
|---|---|
| 1. Requirements, architecture, database, UI concept, roadmap | Approved on 25 December 2026 |
| 2. Project setup and Judge0 trial | **In progress** |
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
| PostgreSQL and Redis in Docker | Setup written, **not tested** |
| One Java program running in Judge0 | **Not started** |

### Tested

- Backend: 9 automated tests.
- Website: 15 automated tests, code check (oxlint) and production build.
- By hand: online and offline status, the example battle, unknown addresses, and screen
  widths from 320 to 1920 pixels.

### Still to do

1. Restart Windows, which the Docker installation requires.
2. Start Docker Desktop, then PostgreSQL and Redis.
3. Run one Java program in Judge0.

## Decided

- Spring Boot 4.2.x instead of 3.x, because free support for 3.5 ended on 30 June 2026.
- The GitHub repository is private.
- The project is called Code Royale (first named Interview Battle Arena). Other projects use
  this name too, so check it again before a public launch.
- The Phase 1 design, including the scoring formula, the clinch rule, and friend challenges
  before random matchmaking.
- The project lives in `C:\Users\banda\dev\code-royale`, outside OneDrive.

## Found out about Judge0

- **It does not run on WSL 2 with its default settings.** Its sandbox needs a Linux feature
  that WSL 2 no longer has (cgroup v1). Judge0's own issue 603 describes this.
- **There may be a way around it.** In Judge0's code, two settings switch that feature off
  (`ENABLE_PER_PROCESS_AND_THREAD_TIME_LIMIT` and `..._MEMORY_LIMIT`). This still has to be
  tried, especially with Java, which reserves a lot of memory.
- **The version you host yourself contains only Java 13.** Java 17 exists on Judge0's public
  server. For Java 17 or newer, we have to add it to our own Judge0 image.
