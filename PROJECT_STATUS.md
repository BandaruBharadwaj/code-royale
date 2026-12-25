# Project status

**Current phase:** 4, accounts. Finished, waiting for approval.
**Last updated:** 25 December 2026

| Phase | Status |
|---|---|
| 1. Requirements, architecture, database, UI concept, roadmap | Approved on 25 December 2026 |
| 2. Project setup and Judge0 trial | Approved on 25 December 2026 |
| 3. PostgreSQL, entities, migrations | Approved on 25 December 2026 |
| 4. Authentication and profiles | **Done, waiting for approval** |
| 5. Question bank and editor | Not started |
| 6. Judge0 evaluation | Not started |
| 7. Matchmaking and lobby | Not started |
| 8. Live 1v1 battles | Not started |
| 9. Scoring and results (**MVP complete**) | Not started |
| 10. XP, ranks, achievements, leaderboards | Not started |
| 11. Learning missions and other modes | Not started |
| 12. Hints and explanations | Not started |
| 13. Security review and deployment | Not started |

## Phase 4

| Part | State |
|---|---|
| Sign up, log in, stay signed in, log out | Done, tested |
| Roles PLAYER and ADMIN, admin area closed for players | Done, tested. Admin pages follow in Phase 5 |
| Own profile with display name, bio and one of 6 avatars | Done, tested |
| Public profile of other players, without their email | Done, tested |
| Limits against password guessing | Done, tested |
| Website pages for all of this, also for phones and keyboard only | Done, tested |

### Tested

- Backend: 154 automated tests. New ones cover forged, changed and expired tokens, 10 wrong
  passwords, 4 sign-ups with one name at the same moment, blocked accounts, and that neither
  passwords nor email addresses reach the log.
- Website: 42 automated tests and the code check (oxlint).
- **Do the tests notice mistakes?** 12 faults were built into a copy of the backend and 7 into a
  copy of the website. The tests found all of them.
- Against the running server: about 50 checks, such as odd addresses, broken input, 20 guesses
  at once and a comparison of answer times for known and unknown emails. No attack succeeded.
- In a real browser: the whole path from signing up to logging out, a reload, a wrong password,
  the renewal of an expired token, and a screen 360 pixels wide.

### Known limits

- **No email check and no password reset yet.** Nobody proves that an email is theirs, and a
  forgotten password can only be changed in the database. Both need a service that sends
  email. Decide before the public launch, at the latest in Phase 13.
- Signing up reveals whether an email already has an account.
- After blocking an account or changing its role, it takes up to 15 minutes until it counts.
- Logging out in one tab leaves other open tabs usable for up to 15 minutes.
- The limits count per internet address. For Phase 13: read the real address behind a proxy,
  limit successful logins and the request size, and switch off the Swagger page.

## Phase 3

| Part | State |
|---|---|
| Backend connected to PostgreSQL, started by one script | Done, tested |
| 4 migrations that create 11 tables and the roles PLAYER and ADMIN | Done, tested |
| 11 matching Java entities | Done, tested |
| Rules inside the database, for example one result per battle | Done, tested |

### Tested

- Backend: 66 automated tests, against a new and empty PostgreSQL 18 each time.
  - 35 attempts to store bad data, such as a second result or a winner who did not play.
    PostgreSQL refuses every one.
  - 8 requests that decide the same battle at the same moment. Exactly one succeeds.
  - Every kind of object is saved, read back and compared.
  - Java and the database know the same status values.
- Website: unchanged. 15 automated tests and the code check (oxlint) pass.
- By hand: first start on an empty database, a second start without repeating the migrations,
  the messages when Docker or `infra/.env` is missing, and losing and regaining the database
  while the server runs.

### Not part of this phase

There are no new API endpoints. Nothing writes to the tables yet except the migrations.

## Phase 2: what Judge0 did with 11 test programs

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
- Student code runs on Java 21, the same version as the backend.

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
