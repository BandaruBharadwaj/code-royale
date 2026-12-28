# 1. Architecture

## The short version

One Spring Boot application (the **modular monolith**), one React application, one
PostgreSQL database, one Redis, and a separate sandbox (Judge0) that runs student code.

A *modular monolith* is a single program whose code is split into strict sections. You
get tidy boundaries without the cost of microservices: one thing to start, one thing to
debug, and one database transaction can cover "finish the battle and pay the XP".

```mermaid
flowchart TD
    subgraph Browser
        UI["React + Vite<br/>Monaco editor"]
    end

    subgraph Server["Spring Boot application"]
        REST["REST controllers"]
        WS["WebSocket (STOMP)"]
        MOD["Feature modules"]
        WORK["Evaluation worker"]
    end

    subgraph Services["Services the modules use"]
        PG[("PostgreSQL<br/>permanent data")]
        RD[("Redis<br/>waiting line for matches")]
    end

    J0["Judge0 sandbox<br/>runs student code"]

    UI -- "HTTPS, JWT" --> REST
    UI <-- "live events" --> WS
    REST --> MOD
    WS --> MOD
    MOD --> WORK
    MOD --> Services
    WORK -- "code + inputs" --> J0
    J0 -- "outputs, time, memory" --> WORK
```

## Who is trusted with what

| Part | Trusted with | Never trusted with |
|---|---|---|
| Browser | Showing state, sending code | Scores, timers, winners, hidden tests |
| Spring Boot | Every rule and every score | Running student code |
| Judge0 | Running code in isolation | Expected answers (it only receives inputs) |

Judge0 never receives the expected answers. It returns what the program answered and our
backend compares it. Code that breaks into the sandbox still cannot find the answers.

## Backend modules

Package root: `com.coderoyale`. Each module has the same inside shape:
`api` (controllers, DTOs), `domain` (entities), `service`, `repository`.

| Module | Owns | Phase |
|---|---|---|
| `auth` | Login, registration, guests, JWT, refresh tokens | 4, 11 |
| `user` | Accounts, roles, profiles, statistics, levels, ranks, coins and avatars | 4, 10 |
| `question` | Questions, test cases, starter code | 5 |
| `evaluation` | Judge0 client, waiting line, comparing answers, checking our own solutions | 6 |
| `submission` | Run and Submit, saving submissions, rate limits, results | 6 |
| `matchmaking` | Line for random matches, limits for friend challenges | 7 |
| `battle` | Lobby, ready check, timers, choosing the question, the battle itself, the computer opponent, last battles and replays | 7, 8, 11 |
| `live` | WebSocket connections: who may connect, listen and for how long | 8 |
| `scoring` | Score formula, early end, Elo rating. Only calculates and knows no database | 9 |
| `gamification` | Who gets which reward: XP, daily bonus, achievements | 9, 10 |
| `leaderboard` | Rankings of the month, by rating and of all time. Has no tables of its own | 10 |
| `learning` | Worlds, missions, quizzes | 12 |
| `hints` | Hints and explanations | 13 |
| `notification` | The list behind the bell, and sending it to open pages | 10 |
| `admin` | Moderation of players. Questions are managed inside `question` | Later |

**Boundary rule:** a module may call another module's *service*, never its *repository*.
An automated test (`ModuleBoundariesTest`) fails the build if this rule is broken.

**Events between modules:** a module can announce that something has happened without knowing who is
interested. The first event of this kind is `ReadyCheckFailedEvent`: `battle` reports who was ready, and
`matchmaking` puts them back into the line. In the same way, `submission` reports with `PracticeSolvedEvent` that
a question is solved, and `gamification` gives the rewards. It listens inside the same transaction, so the
verdict and its rewards are saved together or not at all.
Rating and rewards of a battle are different: the result page shows them at once, and the achievements need
the new rating. So `BattleReferee` calls `user` and `gamification` directly.

## Key decisions

| # | Decision | Why |
|---|---|---|
| 1 | **Spring Boot 4.2.x**, not 3.x | 3.5 was the last 3.x version and its free support ended on 30 June 2026. 4.2 is supported until December 2027. |
| 2 | **Java 21 for the backend and for student code** | One version everywhere, with records, streams, text blocks and pattern matching. The Judge0 we host ourselves contains only JDK 13, so our image adds JDK 21. |
| 3 | **Students write a `Solution` method**, not a full program | No time is lost on `Scanner` and `main`. Our own runner code calls the method. |
| 4 | **One sandbox run per submission**, covering all its tests | Judge0 recompiles on every run. Ten tests in ten runs would mean ten compilations. |
| 5 | **STOMP over WebSocket** | STOMP adds named channels and per-user messages. Our own `LiveAccess` checks every message that arrives. |
| 6 | **PostgreSQL is the truth, Redis is disposable** | If Redis is wiped, players re-join the queue and nothing permanent is lost. |
| 7 | **`CodeExecutor` interface** in front of Judge0 | Most tests use a simple local one for our own code, and Judge0 can be replaced without touching battle code. |
| 8 | **Short access token + refresh cookie** | A 15-minute JWT is held in memory. The refresh token sits in an `HttpOnly` cookie that JavaScript cannot read, and is stored hashed. |
| 9 | **The refresh token stays the same until it ends** | Replacing it on every use would detect some thefts, but two open tabs that renew at the same moment would log the player out. It ends after 14 days or at logout. |
| 10 | **Limits and the waiting line of the sandbox are kept in memory** | Enough for one server. They start at zero after a restart, and move to Redis if there are ever several servers. |
| 11 | **Run and Submit differ in what the program gets** | Run sends only the public tests, so everything the program prints can be shown. Submit sends the hidden inputs too, so nothing it prints or returns is shown or saved, only passed or failed. |
| 12 | **A question needs a passed check of our solution before publishing** | It proves that the right answers are right, and measures a fair time on the same sandbox. |
| 13 | **"Nobody is in two battles" is guarded twice** | Redis takes both players out of the line in one step. If Redis or our code were ever wrong, a unique index in PostgreSQL refuses the second battle. |
| 14 | **While searching, the website asks every second** | It is simple, and the same question shows that the page is still open. From the lobby on, changes arrive over the live connection. |
| 15 | **Every live message contains the whole battle** | A browser that missed something is right again with the next message, and reconnecting needs no special code. See [Live channels](03-battle-lifecycle.md#live-channels). |
| 16 | **Players act through normal requests, not through the WebSocket** | Requests already have sign-in, limits, error messages and a safe way to repeat them. The live connection only brings news. |
| 17 | **Every request lets the battle start or end if it is time** | Nobody has to wait for the timer that runs once a second. Code that arrives a moment too late is refused even if the timer is late too. |
| 18 | **The winner, the ratings and the XP are saved in one transaction** | Either all of it is saved or nothing. Unique constraints in the database refuse a second result and a second reward, even if our code were wrong. |
| 19 | **The end of a battle is calculated, not searched** | After every verdict, the server knows the exact moment from which nobody can catch up. So both players can see it on the clock. |
| 20 | **The result is part of the battle**, without an address of its own | It arrives over the live connection like every other change, and the page needs no extra request. |
| 21 | **One ledger for all rewards** | Battles, practice, daily bonus and achievements are lines in `xp_transactions`. One unique constraint protects all of them against being given twice, and the line of an achievement also says that it is unlocked. |
| 22 | **Coins are calculated: XP ÷ 10 minus what was spent** | A second ledger could disagree with the first one. This way, no coin can appear or get lost. |
| 23 | **The ranking of a month is calculated from the ledger** | No monthly job that could fail, no copies that could be wrong, and old months stay as they were. |
| 24 | **Achievements are written in Java, not in a table** | Each one is a rule, and rules need tests. A new one needs one line of code and no migration. |
| 25 | **The website never asks for a reward** | There is no such request, so nobody can repeat or forge one. |
| 26 | **A guest is a normal account** without an email and a password | No second kind of player anywhere in the code, and signing up later keeps everything because it is still the same account. |
| 27 | **The computer sends real programs** | Its code goes through the same sandbox, the same limits and the same scoring as the code of a player. Nothing about its points is invented. |
| 28 | **The plan of the computer comes from the id of the battle** | The moments look random but can be calculated again at any time. So nothing has to be saved, and after a restart it carries on. |
| 29 | **A replay is not recorded** | It is built from the submissions, which are kept anyway. The points at every moment come from the same formula as the result, so the two cannot disagree. |

## How signing in works

1. The player sends email and password once. The backend compares the password with its BCrypt
   hash and answers with an **access token** and a **refresh cookie**.
2. The website sends the access token with every request. The backend checks its signature and
   expiry without asking the database.
3. After 15 minutes the backend answers 401. The website then gets a new access token with the
   cookie and repeats the request. The player notices nothing.
4. Logging out cancels the refresh token in the database, so a copied cookie is useless.

**What follows from this:** changed roles and blocked accounts take effect at the next renewal,
so after at most 15 minutes. Anything that must work at once, such as removing a cheater from a
running battle, has to check the database as well.

## How two players find each other

```mermaid
sequenceDiagram
    participant A as Asha
    participant S as Backend
    participant R as Redis
    participant D as PostgreSQL
    participant B as Ben

    A->>S: Find a match
    S->>R: Join the line
    loop every second
        A->>S: How is it going?
        S->>R: Look for an opponent
    end
    B->>S: Find a match
    S->>R: Join and look for an opponent
    R-->>S: Asha. Both are out of the line now
    S->>D: Create the battle with both players
    S-->>B: You are in a battle
    A->>S: How is it going?
    S-->>A: You are in a battle
```

- **One script does everything in the line**
  ([waiting-line.lua](../backend/src/main/resources/redis/waiting-line.lua)). Redis runs a script from
  start to end without doing anything else in between. So two searches at the same moment can never
  take the same player.
- **Without Redis** only random matches stop. Friends meet through PostgreSQL alone.
- **All end times are in PostgreSQL.** `BattleTimer` looks every second which lobby, ready check,
  countdown or battle is over. A restart of the backend forgets nothing.

## How the computer plays

The computer has one account, `Royale-Bot`, that nobody can sign in to. For every one of the 12 questions it has
two programs of its own: a first try with a typical mistake, and a correct solution.

1. After between 8 and 15 percent of the time, it sends the first try.
2. After between 45 and 75 percent of the time, it sends the solution.

`BattleTimer` looks every second whether it is the computer's turn, and `BattleRoom` sends the program exactly
like code from a player. So the opponent sees the same news as in every battle, and the result comes from the same
rules. Automated tests run all 24 programs: each first try fails, and each solution passes.

## How a submission is evaluated

```mermaid
sequenceDiagram
    participant P as Player
    participant B as Backend
    participant DB as PostgreSQL
    participant J as Judge0

    P->>B: POST submission (code, idempotency key)
    B->>B: Rate limit, place in the waiting line
    B->>DB: Save as QUEUED with received_at
    B-->>P: 202 Accepted
    B->>J: Solution + all inputs
    loop until finished
        B->>J: Ask for status
    end
    J-->>B: Answers, CPU time, memory
    B->>J: Delete the program
    B->>B: Compare with the right answers
    B->>DB: Save per-test results
    P->>B: Ask for the verdict
```

In practice, the website asks twice a second until the verdict is there. In a battle, the backend also
checks the participant, the deadline and the limits, and sends the verdict over the live connection.

Two programs run at the same time. **Code from battles goes first**, then practice, then checks in the
background. Practice can be told that the line is full. A battle never is.

`received_at` is the time that counts for scoring. A slow sandbox queue never costs a
player points.

If a test exceeds its own time limit, the runner reports it and stops. Later tests count
as failed, so tests are ordered from small inputs to large ones.

### The runner

[Runner.java](../infra/judge0/runner/Runner.java) is our own small program inside the Judge0 image.
It reads the tests, calls the player's method once per test and prints one line per answer.

- Every test loads the class again, so `static` fields start fresh.
- It measures each test, catches exceptions with their line, and collects what the code prints.
- It shares one program with the player's code, so **its output could be faked and is never
  trusted**. A faked line does not help: it would have to contain the right answer, and the sandbox
  does not know it. The CPU time that counts is measured from outside, by Judge0.

### Limits

| Limit | Value |
|---|---|
| CPU time per test | The question's limit, 0.5 to 5 seconds. Waiting without working: three times as long |
| CPU time of the whole program | 2 seconds + 3 × the limit per test, at most 15 seconds |
| Memory for Java | 256 MB |
| Programs at the same time | 2. The others wait, at most 50 from practice |
| Programs per player in practice | 1 at a time and 20 per minute, Run and Submit together |
| In a battle | 20 runs per minute, 20 submissions per battle, 10 seconds apart |
| Text shown to the player | Answer 1,000, printed text 2,000, compiler message 4,000 characters |

### When the sandbox fails

- **Run** answers 503 and says that the code is not the problem.
- **Submit** in practice ends with the status `SYSTEM_ERROR`. It does not count, and the same code can be
  sent again.
- **Submit in a battle** is tried again until 3 minutes after the end. See
  [When things go wrong](03-battle-lifecycle.md#when-things-go-wrong).
- **The backend stops** while code is waiting: it is judged after the next start.

## Repository layout

```text
code-royale/
├── backend/            Spring Boot
├── frontend/           React + Vite
├── infra/              Docker Compose files
├── scripts/            Start and test commands for Windows
├── docs/               Design documents
├── .github/workflows/  Automated tests on GitHub
├── README.md
├── PROJECT_STATUS.md
└── API_DOCUMENTATION.md
```
