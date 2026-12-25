# API documentation

> **Only the status endpoint works so far. Everything else is planned.**
> Each phase changes its endpoints from "Planned" to "Working" after they are tested. While
> the backend runs, http://localhost:8080/swagger-ui.html shows the working endpoints.

## Conventions

- Base path: `/api/v1`
- Format: JSON. Times are UTC in ISO 8601 format.
- Sign-in: `Authorization: Bearer <access token>`
- Errors use the standard "problem details" format:

```json
{
  "title": "Not Found",
  "status": 404,
  "detail": "No static resource api/v1/nope."
}
```

| Status | Meaning |
|---|---|
| 400 | The input is invalid |
| 401 | Not signed in, or the token has expired |
| 403 | Signed in, but not allowed |
| 404 | Not found, or not visible to you |
| 409 | Conflicts with the current state, for example the battle has ended |
| 429 | Too many requests |

## Endpoints

### Server (Phase 2)

| Method | Path | Purpose | Status |
|---|---|---|---|
| GET | `/status` | Tells the website that the server is running, and its time | **Working** |

```json
{
  "name": "code-royale",
  "status": "UP",
  "serverTime": "2026-12-25T10:23:12.527479200Z"
}
```

Outside `/api/v1` there is also `GET /actuator/health` for monitoring. It answers 200 with
`UP`, or 503 with `DOWN` when the database cannot be reached. Phase 3 added no endpoints.

### Accounts (Phase 4)

| Method | Path | Purpose | Status |
|---|---|---|---|
| POST | `/auth/register` | Create an account | Planned |
| POST | `/auth/login` | Get an access token and refresh cookie | Planned |
| POST | `/auth/refresh` | Get a new access token | Planned |
| POST | `/auth/logout` | Cancel the refresh token | Planned |
| GET | `/users/me` | Own profile and statistics | Planned |
| PATCH | `/users/me` | Change display name, bio, avatar | Planned |
| GET | `/players/{username}` | Public profile | Planned |

### Questions and submissions (Phases 5 and 6)

| Method | Path | Purpose | Status |
|---|---|---|---|
| GET | `/questions` | List, filtered by topic and difficulty | Planned |
| GET | `/questions/{slug}` | Statement, starter code, public tests | Planned |
| POST | `/questions/{slug}/run` | Run public tests only | Planned |
| POST | `/questions/{slug}/submissions` | Submit in practice | Planned |
| GET | `/submissions/{id}` | Own submission and verdict | Planned |

### Matchmaking and battles (Phases 7 to 9)

| Method | Path | Purpose | Status |
|---|---|---|---|
| POST | `/matchmaking/queue` | Join the random queue | Planned |
| DELETE | `/matchmaking/queue` | Leave the queue | Planned |
| POST | `/battles/challenges` | Create a friend challenge | Planned |
| POST | `/battles/challenges/{code}/join` | Join by invite code | Planned |
| POST | `/battles/{id}/ready` | Confirm ready | Planned |
| GET | `/battles/{id}` | Full state, also used after reconnecting | Planned |
| POST | `/battles/{id}/run` | Run public tests only | Planned |
| POST | `/battles/{id}/submissions` | Submit code | Planned |
| POST | `/battles/{id}/surrender` | Give up | Planned |
| GET | `/battles/{id}/result` | Score breakdown | Planned |

There is deliberately no endpoint for sending a score or finishing a battle.

#### Example: submit code

```http
POST /api/v1/battles/{id}/submissions
Idempotency-Key: 5f0c1f0e-7f0a-4d0e-9a53-0d7b0f6c2a11

{ "sourceCode": "class Solution { ... }" }
```

```json
{
  "submissionId": "0b9f6a3e-2f1d-4c58-8a77-3f2b7a1c9d10",
  "status": "QUEUED",
  "receivedAt": "2027-01-10T12:04:31.120Z"
}
```

The verdict follows as a live event. `Idempotency-Key` is a random value the browser
creates for each click, so a repeated request is recognised.

### Progress and learning (Phases 10 to 12)

| Method | Path | Purpose | Status |
|---|---|---|---|
| GET | `/leaderboards` | Global or seasonal ranking | Planned |
| GET | `/achievements` | All achievements and own progress | Planned |
| GET | `/notifications` | Own notifications | Planned |
| GET | `/learning/worlds` | Worlds with own progress | Planned |
| POST | `/learning/missions/{id}/complete` | Send answers for checking | Planned |
| POST | `/hints/explain` | Explain an own failed submission | Planned |
| POST | `/hints/next` | Next hint for a practice question | Planned |

### Administration (Phase 5 onwards, `ADMIN` role)

| Method | Path | Purpose | Status |
|---|---|---|---|
| POST | `/admin/questions` | Create a question | Planned |
| PUT | `/admin/questions/{id}` | Edit a question | Planned |
| POST | `/admin/questions/{id}/verify` | Run the reference solution on all tests | Planned |
| POST | `/admin/questions/{id}/publish` | Make it available | Planned |

## Live events (Phase 8)

WebSocket address: `/ws`, using STOMP. The channels are listed in
[Battle lifecycle](docs/03-battle-lifecycle.md#live-channels).

| Event | Sent when |
|---|---|
| `MATCH_FOUND` | An opponent was found |
| `COUNTDOWN` | Both players are ready |
| `STARTED` | The battle begins. Contains the question |
| `OPPONENT_SUBMITTED` | The opponent sent code |
| `OPPONENT_PROGRESS` | Number of tests the opponent passed |
| `SUBMISSION_JUDGED` | Your own verdict |
| `COMPLETED` | The result is final |
