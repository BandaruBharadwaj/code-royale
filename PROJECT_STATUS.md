# Project status

**Current phase:** 6, running and judging code. Finished, waiting for approval.
**Last updated:** 25 December 2026

| Phase | Status |
|---|---|
| 1. Requirements, architecture, database, UI concept, roadmap | Approved on 25 December 2026 |
| 2. Project setup and Judge0 trial | Approved on 25 December 2026 |
| 3. PostgreSQL, entities, migrations | Approved on 25 December 2026 |
| 4. Authentication and profiles | Approved on 25 December 2026 |
| 5. Question bank and editor | Approved on 25 December 2026 |
| 6. Judge0 evaluation | **Done, waiting for approval** |
| 7. Matchmaking and lobby | Not started |
| 8. Live 1v1 battles | Not started |
| 9. Scoring and results (**MVP complete**) | Not started |
| 10. XP, ranks, achievements, leaderboards | Not started |
| 11. Learning missions and other modes | Not started |
| 12. Hints and explanations | Not started |
| 13. Security review and deployment | Not started |

## Phase 6

| Part | State |
|---|---|
| **Run:** tries code with the public tests and shows answers, printed text and errors | Done, tested |
| **Submit:** checks code with all tests and saves the verdict | Done, tested |
| Own runner inside the sandbox, which calls the player's method once per test | Done, tested |
| Waiting line and limits, so that nobody can keep the sandbox busy alone | Done, tested |
| Admin page runs our solution. Publishing is possible only after it has passed | Done, tested |
| The start script also starts the sandbox | Done, tested |

### Tested

- **In the real sandbox:** all 12 of our solutions were accepted, and all 28 typical wrong ones were
  refused. Correct, wrong, slow, crashing, memory-hungry and non-compiling code each got the right
  verdict.
- Backend: 442 automated tests. 10 of them send honest and hostile programs to the real sandbox.
- Website: 68 automated tests and the code check (oxlint).
- **Do the tests notice mistakes?** 18 faults were built into copies of the backend and 16 into copies
  of the website. The tests first missed 3 of them. Those tests were improved, and now all 34 are
  found.
- **Against the running server:** 28 checks as a dishonest player. The programs tried to print, throw,
  save and fake their way to the hidden tests, to spy on a program that ran at the same moment, to use
  the network, and to start thousands of processes. No hidden test came out, and the next program ran
  normally each time.
- **Failures:** with the sandbox stopped, Run explains the problem and Submit does not count. After the
  sandbox came back, both worked again without a restart of the backend.
- **Updating from Phase 5:** a database made by the Phase 5 version kept its accounts and passwords.
- In a real browser: Run, Submit, `Ctrl+Enter`, a crash, a compiler message, an accepted solution,
  the admin check with a wrong answer in it, and windows 375, 900 and 1366 pixels wide.

### Found and fixed while testing

- Judge0's sandbox shared two folders between programs. A program could have left hidden tests there
  for a later one. Both folders are now removed.
- A submission could be judged twice if it arrived in the moment when the sandbox became ready. Then
  a good verdict was replaced by "sandbox failed".

### Known limits

- **Speed:** on this computer, Run takes about 0.8 seconds and Submit about 1 second. In the first
  trial it was 2 to 4 seconds. When many players check code at once, they wait in a line: two programs
  run at the same time.
- **Someone with many accounts** could keep the sandbox busy, because the limits count per account.
- **Hidden tests can be guessed bit by bit.** A program can fail on purpose when an input starts with
  "a", and learn one fact per submission. Every platform of this kind has this gap.
- The website shows only the last result. There is no list of earlier submissions yet.
- The time of a single test is measured inside the program and could be faked. It is only shown to the
  player and must never decide a score.

### To handle later

- **Phase 8:** a question must not change while a battle uses it, even before the first submission.
  Add battles to `QuestionUsage`. If the sandbox fails during a battle, try again before the battle
  becomes `VOID`. Battles need their own limits: 10 seconds between submissions, 20 per battle.
- **Phase 9:** `reference_time_ms` is measured for all questions. Both times include about 0.1 seconds
  for the start of Java, so tune the efficiency bands with real numbers.

## Phase 5

| Part | State |
|---|---|
| 12 questions of our own: 4 easy, 5 medium, 3 hard. Each has 3 public and 7 hidden tests | Done, tested |
| Practice list with filters, and a page to solve a question | Done, tested |
| Code editor (Monaco). Unfinished code is kept in the browser, separately for each player | Done, tested |
| Admin pages to write, change, publish and archive questions | Done, tested |

### Tested

- Backend: 325 automated tests.
  - Our 12 solutions really run and pass all tests. 28 typical wrong solutions really run too,
    and hidden tests catch every one of them.
  - The right answers were calculated twice, by a slow and simple JavaScript program and by our
    Java solution. Both agree.
  - One test opens every address of the API as a player and searches the answers for hidden
    tests, our solutions and drafts. It will also check addresses that are added later.
  - 44 kinds of mistakes in a question, each reported at the right field.
- Website: 57 automated tests and the code check (oxlint).
- **Do the tests notice mistakes?** 17 faults were built into copies of the backend. The tests
  found all of them. Of 15 faults in copies of the website they first found 14. The missing
  check was added, and now they find all 15.
- Against the running server: 36 checks as a dishonest player, with odd addresses, forged
  headers, 12 equal questions at once, and editing and publishing at the same moment. No attack
  succeeded and no hidden value came out.
- In a real browser: writing code with suggestions, search and keyboard only, a reload, starting
  over, creating and publishing a question, and windows 375, 900 and 1366 pixels wide. The
  finished build works too and loads nothing from other companies' servers.

### Known limits

- Unfinished code stays in one browser. It does not follow the player to another device.
- If two admins change the same question at the same time, the last one to save wins.
- `npm audit` reports one weakness in the library DOMPurify, which came with the editor. It
  concerns an option that the editor does not use. Update `monaco-editor` when a fixed version
  appears.

## Phase 4

| Part | State |
|---|---|
| Sign up, log in, stay signed in, log out | Done, tested |
| Roles PLAYER and ADMIN, admin area closed for players | Done, tested |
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

- **Its answers are cached for a second.** Asking through `/submissions/batch` avoids that. Together
  with a prepared archive of Java's own classes, a check takes about 1 second instead of 2 to 4.
- **It keeps every program for ever.** Our backend deletes each one after reading the result, so no
  hidden test stays there.
- **It needs to know how long a request is.** Otherwise it reads the program as empty.
- **Text format:** always use `base64_encoded=true`. Otherwise it fails on letters like é.
- **CPU limit:** it covers the player's own program. A second program started by it is stopped only by
  the clock limit, after at most 20 seconds.
- **Memory limit:** 256 MB is set for Java itself. A second program started by a player is held back
  only by the 2 GB limit of the whole container. Trying to start 2,000 of them did not harm the next
  program.
