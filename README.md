# Interview Battle Arena

A competitive multiplayer coding platform. Two players get the same Java question at the
same moment, write a solution against the clock, and the server decides the winner fairly.
Around the battles there are XP, ranks, practice and structured Java and DSA learning.

> **Current state: Phase 1, design.** There is no application code yet, so there is
> nothing to run. See [PROJECT_STATUS.md](PROJECT_STATUS.md).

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
| [API](API_DOCUMENTATION.md) | Planned endpoints |

## Technology

| Area | Choice |
|---|---|
| Backend | Java 21, Spring Boot 4.2, Spring Security, Spring Data JPA, WebSocket, Maven |
| Frontend | React, Vite, JavaScript, Monaco Editor, React Router, Axios, Recharts |
| Data | PostgreSQL, Flyway, Redis |
| Code execution | Judge0, isolated from the application. Student code runs on Java 17 |
| Tests | JUnit 5, Mockito, Spring Boot Test, frontend tests |
| Delivery | Docker Compose, GitHub |

## Ground rules

1. A correct solution always beats an incorrect one, however fast.
2. The server decides time, score and winner. The browser only displays them.
3. Student code never runs on the application server.
4. Hidden tests stay hidden.
