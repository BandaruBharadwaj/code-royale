# Code Royale

A competitive multiplayer coding platform. Two players get the same Java question at the
same moment, write a solution against the clock, and the server decides the winner fairly.
Around the battles there are XP, ranks, practice and structured Java and DSA learning.

> **Current state: Phase 2, project setup.** The backend and the website start and talk to
> each other. There are no accounts, questions or battles yet. See
> [PROJECT_STATUS.md](PROJECT_STATUS.md).

## Run it on Windows

You need [Java 21](https://adoptium.net) and [Node.js](https://nodejs.org) 22.22 or newer.
Maven is not needed: the project downloads the right version itself.

Open two terminals in the project folder.

**Terminal 1, the backend:**

```powershell
.\scripts\backend.cmd
```

**Terminal 2, the website:**

```powershell
.\scripts\frontend.cmd
```

Then open http://localhost:5173. The top right corner should say **Server online**. Stop
either one with `Ctrl+C`.

| Address | What it shows |
|---|---|
| http://localhost:5173 | The website |
| http://localhost:8080/swagger-ui.html | The API, with buttons to try it |
| http://localhost:8080/actuator/health | Whether the backend is healthy |

## Test it

```powershell
.\scripts\backend.cmd test
```

```powershell
.\scripts\frontend.cmd test
```

## Databases (needed from Phase 3)

PostgreSQL and Redis run in Docker. The two apps do not use them yet.

1. Install and open [Docker Desktop](https://docs.docker.com/desktop/setup/install/windows-install/).
2. Copy `infra/.env.example` to `infra/.env` and replace every `change-me` with your own long,
   random value. Do this once. Git ignores this file.
3. Start both:

```powershell
docker compose -f infra/compose.yaml up -d --wait
```

Stop them with this command. The PostgreSQL data is kept:

```powershell
docker compose -f infra/compose.yaml down
```

## Judge0, the sandbox for student code (needed from Phase 6)

It uses the same `infra/.env`. The first start downloads about 3.4 GB and needs about 15 GB of
disk space.

```powershell
docker compose -f infra/judge0/compose.yaml --env-file infra/.env up -d --build
```

Then send 11 test programs through it. The script waits until Judge0 is ready, and the last
line should say `all passed`:

```powershell
node --env-file=infra/.env infra/judge0/trial.mjs
```

Stop it to free memory:

```powershell
docker compose -f infra/judge0/compose.yaml --env-file infra/.env stop
```

## Folders

| Folder | Contents |
|---|---|
| `backend/` | Spring Boot application, Java 21 |
| `frontend/` | React website |
| `infra/` | Docker setup for the databases and Judge0 |
| `scripts/` | Start and test commands for Windows |
| `docs/` | Design documents |

## Design documents

| Document | Answers |
|---|---|
| [Project brief](docs/00-project-brief.md) | What was asked for |
| [Architecture](docs/01-architecture.md) | How the parts fit together, and why |
| [Database](docs/02-database.md) | Tables, relationships and safety rules |
| [Battle lifecycle](docs/03-battle-lifecycle.md) | Matchmaking, timer, live events, failures |
| [Scoring](docs/04-scoring.md) | The formula, the winner rules, cheating |
| [UI concept](docs/05-ui-concept.md) | Pages, colours, wireframes |
| [Roadmap](docs/06-roadmap.md) | MVP, phases, software, risks |
| [API](API_DOCUMENTATION.md) | Working and planned endpoints |

## Technology

| Area | Choice |
|---|---|
| Backend | Java 21, Spring Boot 4.2, Spring Security, Spring Data JPA, WebSocket, Maven |
| Frontend | React, Vite, JavaScript, Monaco Editor, React Router, Axios, Recharts |
| Data | PostgreSQL, Flyway, Redis |
| Code execution | Judge0, isolated from the application |
| Tests | JUnit 5, Mockito, Spring Boot Test, Vitest, React Testing Library |
| Delivery | Docker Compose, GitHub |

Each library is added in the phase that first uses it.

## Ground rules

1. A correct solution always beats an incorrect one, however fast.
2. The server decides time, score and winner. The browser only displays them.
3. Student code never runs on the application server.
4. Hidden tests stay hidden.
