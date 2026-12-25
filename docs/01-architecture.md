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
        RD[("Redis<br/>queue, rate limits")]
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

Judge0 never receives the expected answers. It returns what the program printed and our
backend compares it. Code that breaks into the sandbox still cannot find the answers.

## Backend modules

Package root: `com.coderoyale`. Each module has the same inside shape:
`api` (controllers, DTOs), `domain` (entities), `service`, `repository`.

| Module | Owns | Phase |
|---|---|---|
| `auth` | Login, registration, JWT, refresh tokens, roles | 4 |
| `user` | Profiles, avatars, statistics | 4 |
| `question` | Questions, test cases, starter code | 5 |
| `evaluation` | Judge0 client, output comparison | 6 |
| `submission` | Saving submissions, rate limits, results | 6 |
| `matchmaking` | Random queue, friend challenges | 7 |
| `battle` | Battle state, timers, live events | 8 |
| `scoring` | Score formula, winner decision | 9 |
| `gamification` | XP, coins, ranks, achievements, streaks | 10 |
| `leaderboard` | Rankings and seasons | 10 |
| `learning` | Worlds, missions, quizzes | 11 |
| `hints` | Hints and explanations | 12 |
| `notification` | In-app notifications | 10 |
| `admin` | Question management, moderation | 5 onwards |

**Boundary rule:** a module may call another module's *service*, never its *repository*.
An automated test will fail the build if this rule is broken.

**Events between modules:** when a battle finishes, `battle` publishes a
`BattleCompleted` event. `gamification` and `leaderboard` listen to it. The battle code
does not need to know that XP exists.

## Key decisions

| # | Decision | Why |
|---|---|---|
| 1 | **Spring Boot 4.2.x**, not 3.x | 3.5 was the last 3.x version and its free support ended on 30 June 2026. 4.2 is supported until December 2027. |
| 2 | **Backend on Java 21, student code on Java 17** | Judge0's public server offers JDK 17: records, `var`, streams, text blocks and switch expressions. The version we host ourselves contains only JDK 13, so our image adds a newer one. The trial ran with JDK 21, so **21 is now proposed for student code too** and waits for approval. |
| 3 | **Students write a `Solution` method**, not a full program | No time is lost on `Scanner` and `main`. Our own runner code calls the method. |
| 4 | **One sandbox run per submission**, covering all its tests | Judge0 recompiles on every run. Ten tests in ten runs would mean ten compilations. |
| 5 | **STOMP over WebSocket** | STOMP adds named channels and per-user messages, and Spring Security can check each subscription. |
| 6 | **PostgreSQL is the truth, Redis is disposable** | If Redis is wiped, players re-join the queue and nothing permanent is lost. |
| 7 | **`CodeExecutor` interface** in front of Judge0 | Tests use a fake one, and Judge0 can be replaced without touching battle code. |
| 8 | **Short access token + refresh cookie** | A 15-minute JWT is held in memory. The refresh token sits in an `HttpOnly` cookie that JavaScript cannot read, and is stored hashed. |

## How a submission is evaluated

```mermaid
sequenceDiagram
    participant P as Player
    participant B as Backend
    participant DB as PostgreSQL
    participant J as Judge0

    P->>B: POST submission (code, idempotency key)
    B->>B: Check participant, deadline, rate limit
    B->>DB: Save as QUEUED with received_at
    B-->>P: 202 Accepted
    B->>J: Solution + runner + all inputs
    loop until finished
        B->>J: Ask for status
    end
    J-->>B: Outputs, CPU time, memory
    B->>B: Compare with expected outputs
    B->>DB: Save per-test results
    B-->>P: Live event with the verdict
```

`received_at` is the time that counts for scoring. A slow sandbox queue never costs a
player points.

If a test exceeds its own time limit, the runner reports it and stops. Later tests count
as failed, so tests are ordered from small inputs to large ones.

## Repository layout

```text
code-royale/
├── backend/            Spring Boot
├── frontend/           React + Vite
├── infra/              Docker Compose files
├── scripts/            Start and test commands for Windows
├── docs/               Design documents
├── README.md
├── PROJECT_STATUS.md
└── API_DOCUMENTATION.md
```
