# Contributing

How the project is built, and the rules that keep it fair and safe. For the reasons behind them, see
[Architecture](docs/01-architecture.md). What works and what is still open is in
[PROJECT_STATUS.md](PROJECT_STATUS.md).

## Commands

- Docker Desktop must run for both backend commands. Starting the backend needs `infra/.env`, the tests do not.
- Backend: `scripts\backend.cmd` starts it, `scripts\backend.cmd test` tests it. The script looks for Java 21
  by itself, also when `JAVA_HOME` points to another version.
- Website: `scripts\frontend.cmd` starts it, `scripts\frontend.cmd test` tests it, and
  `scripts\frontend.cmd run lint` checks the code.
- Databases: the backend script starts PostgreSQL and Redis. Only them:
  `docker compose -f infra/compose.yaml up -d --wait`.
- Judge0: the backend script starts it too. After a change in `infra/judge0`, raise the image number in its
  `compose.yaml`, then run `docker compose -f infra/judge0/compose.yaml --env-file infra/.env up -d --build` and
  `node --env-file=infra/.env infra/judge0/trial.mjs`.
- GitHub runs all tests except those with Judge0 for every push, see
  [.github/workflows/tests.yml](.github/workflows/tests.yml).

## Every change

- Comes with tests, and with the documents that describe it.
- Is called working only after it was tried on the running application, not only in tests.
- Never prints or commits the values in `infra/.env`.

## Rules for the code

- Backend: one package per feature under `com.coderoyale`. A feature may use another
  feature's service, never its repository.
- Scores, timers and winners are decided on the server only.
- Hidden test cases and reference solutions never appear in a player-facing response. Player code
  uses `QuestionService`, which cannot load them. `QuestionAdminService` is only for admins.
- `resources/questions/*.yaml` only fills an empty database. Each question there needs our solution
  and at least two wrong ones in `src/test/resources/wrong-solutions`.
- A new value type for questions belongs into `ValueType`, `questionLabels.js` and the `Runner`.
- Code from players never runs in the backend. `LocalSandbox` in the tests is only for harmless code
  of our own. Hostile programs belong into `Judge0Test`, which is skipped while Judge0 is stopped.
- The runner's output is written by a program that nobody trusts. Only `Evaluator` reads it.
- After Submit, never show, save or log what a program printed or returned: it can contain hidden
  tests. Run gets only public tests, so there it is fine.
- A question can only be published after its check. Every change makes a new check necessary.
- Tables change only through a new Flyway file. Never edit one that was already pushed.
- Name every constraint, and add an attempt to break it to `DatabaseRulesTest`.
- Entities of other modules are referenced by id, not as an object.
- Only `BattleService` (until both are ready) and `BattleRoom` (from then on) change battles, always after
  `findForChange`, which locks the row. When a battle ends, call `release` for all its players. Never name
  the question before the battle has started.
- After every verdict, `BattleRoom` asks `BattleReferee` when the battle ends, and at the end who has won. The
  referee saves winner, points, rating and XP in the same transaction. `scoring` only calculates: no database,
  no clock. If the formula changes, `docs/04-scoring.md` and `ScoreRules.lastChanceAgainst` must change too.
- Rewards are only given by `RewardService`, in the same transaction as the verdict or the result. Lock the player
  first with `StatisticsService.keepForRewards`. For battles, `BattleReferee` locks both players at once.
- Every reward is one line in `xp_transactions`, and `XpService` is the only one that writes there. A new kind needs a
  new `XpSource` and a Flyway file that allows it. Never write `xp_total` without a line.
- Achievements are the enum `Achievement`. The names are saved, so never rename one. New ones need no Flyway file, but
  a row in `AchievementTest` and in `docs/04-scoring.md`. The same is true for `Avatar`, which also needs a drawing in
  `avatars.js` and a colour in `tokens.css`.
- Days, streaks and months follow `GameDay` (UTC). The website only translates times for the reader.
- A notification is one per event (`type` and `source_id`). A new type needs a Flyway file, a row in
  `API_DOCUMENTATION.md` and a text in `Notification.jsx`.
- A submission is changed only after `findForChange`, and never again once it is finished.
- CPU time in a score comes from Judge0, never from inside the program, and only in the wide bands of
  `Efficiency`. The same code can take several times as long on a busy computer.
- Every change that a player can see raises the battle's `revision` and publishes `BattleChangedEvent`.
- What a player may see of a battle is decided only in `BattleViews`. Of the opponent, that is the time of
  each submission and how many tests it passed, never the code, the kind of mistake or a compiler message.
- Only `BattleArchive` shows the code of the opponent, and only for battles with a result. It must refuse every
  battle that could still be played.
- An account is a `PLAYER`, a `GUEST` without email and password, or the `COMPUTER` (`AccountKind`). Nobody can sign
  in as the computer, and there is only one.
- The computer is a normal opponent: `ComputerPlayer` decides when it sends which program, and `BattleRoom` sends it
  the same way as code from players. It only knows its own programs in `resources/computer`, one that fails and one
  that solves the question. A new question there needs both, and `FirstQuestionsTest` runs them.
- Battles against the computer bring practice XP, never rating, wins or battle XP.
- Code of other players is shown as text only (`JavaCode.jsx`), never as HTML.
- The live connection only brings news. Players act through REST endpoints. A new channel must be added to
  `LiveAccess`.
- While the sandbox runs or a message is sent, nothing in the database may be locked.
- Only `redis/waiting-line.lua` changes the line for random matches. Redis may lose everything at any
  time, so nothing that must last belongs there.
- Every endpoint needs a sign-in. A public one must be added to `SecurityConfiguration` and to the
  list in `AccessRulesTest`. The user id always comes from the token, never from the request.
- Tests that need the whole application use `@ApplicationTest` and `Browser`, and delete their battles and
  then their users. `BattleTimer` does not run by itself there: move `TestClock` and call `check()`.
  `Player` is a signed-in player for tests, `LiveBrowser` a real WebSocket.
- In website tests, `fakeSocket.js` takes the place of the live connection. Nothing connects unless the test
  calls `connectLive()`. `fakeServer.js` answers progress and notifications by itself.
- The whole website shares one live connection (`api/live.js`). XP, coins and notifications come from `useProgress()`.
- The demo (`src/demo`) replaces only the network and never changes the website. If a page asks for something new or an
  answer changes, record again with `scripts/record-demo.mjs`, see [Running the project](docs/07-running.md).
- Take the time from the injected `Clock`, never from `Instant.now()`. Tests use another clock than the
  server, so try new features on the running server too.
- `TestSandbox` can report chosen times (`setTimes`), hold certain programs back (`hold`) and break
  (`setBroken`, `failAfter`). It remembers identical programs, so tests may send the same code often.
- Website: colours and fonts come from `src/styles/tokens.css`. Blue is always the player,
  violet is always the opponent, and gold is only for rewards.
- Add a library only together with the first code that uses it.
