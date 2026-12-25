# 3. Battle lifecycle and matchmaking

## Battle states

```mermaid
stateDiagram-v2
    [*] --> LOBBY: friend challenge created
    [*] --> READY_CHECK: random match found
    LOBBY --> READY_CHECK: friend joins
    LOBBY --> CANCELLED: closed or 10 min pass
    READY_CHECK --> COUNTDOWN: both press Ready
    READY_CHECK --> CANCELLED: somebody leaves or time is over
    COUNTDOWN --> IN_PROGRESS: server clock reaches starts_at
    IN_PROGRESS --> EVALUATING: deadline, surrender or clinched
    EVALUATING --> COMPLETED: all received code is judged
    EVALUATING --> VOID: sandbox outage
    COMPLETED --> [*]
    CANCELLED --> [*]
    VOID --> [*]
```

`EVALUATING` matters for fairness. Code sent one second before the deadline is still
judged before anyone is declared the winner.

`VOID` means the sandbox failed, not the players. Nobody loses rating.

## Finding an opponent

The states up to `COUNTDOWN` work since Phase 7. Until Phase 8, the battle becomes `CANCELLED` at
`starts_at`.

### Challenge a friend

1. Player A picks a difficulty and gets a link with an invite code.
2. Player B opens the link, signs in and joins.
3. Both press Ready within 5 minutes. That is longer than for a random match, because the friend may
   still be in the chat where the link was sent.

You can test this alone with two browser windows. The invite code has 10 characters, so nobody finds the
lobby of a stranger by guessing.

### Random match

```mermaid
flowchart TD
    A["Player presses Find Match"] --> B["Added to Redis queue,<br/>sorted by rating"]
    B --> C{"Someone within<br/>the rating range?"}
    C -- "No" --> D["Widen the range<br/>by 50 every 5 s"]
    D --> E{"Waited 60 s?"}
    E -- "No" --> C
    E -- "Yes" --> F["Offer: keep waiting,<br/>challenge a friend, or practice"]
    C -- "Yes" --> G["Remove both players<br/>in one atomic step"]
    G --> H["Create battle,<br/>start 15 s ready check"]
```

- The range starts at ±100 rating and stops at ±500. Of two players, the range of the one who has waited
  longer counts. Whoever waits longest is served first.
- "One atomic step" means a player can never be matched into two battles at once.
- The page asks every second how the search is going. A player who closes it no longer asks, and after
  10 seconds the place is lost.
- If one player misses the ready check or declines, the other goes back to the queue, and the time already
  waited still counts.

### Choosing the question

A random published question of the chosen difficulty that neither player has seen. If none
is left, the one seen longest ago is used. "Seen" means that a player has sent code for it or had it in a
battle. Opening it in the practice arena does not count.

The question is chosen when both are ready. From then on, no admin can change it. Players learn it only
when the battle starts.

## A complete battle

```mermaid
sequenceDiagram
    participant A as Player A
    participant S as Server
    participant B as Player B

    A->>S: Ready
    B->>S: Ready
    S-->>A: COUNTDOWN (starts_at, deadline_at, server time)
    S-->>B: COUNTDOWN (starts_at, deadline_at, server time)
    Note over A,B: Both see 3, 2, 1. The question is not sent yet.
    S-->>A: STARTED (question)
    S-->>B: STARTED (question)
    A->>S: Submit code
    S-->>B: Opponent submitted
    S-->>A: Your result: 6 of 10 passed
    S-->>B: Opponent passed 6 of 10
    B->>S: Submit code
    S-->>B: Your result: all passed
    S-->>A: Opponent solved it
    Note over S: Deadline reached or battle clinched
    S->>S: Judge remaining code, score, decide once
    S-->>A: COMPLETED (both score breakdowns)
    S-->>B: COMPLETED (both score breakdowns)
```

### What each player can see

| Information | You | Opponent |
|---|---|---|
| Number of tests passed | Yes | Yes |
| Input and output of failed **public** tests | Yes, with **Run** | No |
| Details of **hidden** tests | Never, only pass or fail | Never |
| Your code | Yes | Only after the battle, if you share it |

## Timer rules

- The server decides the time. It sends `starts_at`, `deadline_at` and its own clock.
- The browser measures the difference to its own clock and only *draws* the countdown.
- Changing the computer's clock changes the picture, not the deadline.
- The question is sent when the battle starts, so it cannot be read early in the browser's
  network tab.

## When things go wrong

| Situation | What happens |
|---|---|
| Connection drops | The timer continues. On reconnecting, the browser asks for the full battle state and carries on. |
| Player never returns | Their best submission so far counts at the deadline. |
| Player surrenders | The opponent wins. |
| Same code sent twice | The earlier result is returned. Nothing is judged again. |
| Two submissions at once | One at a time per player, 10 s apart, 20 per battle. |
| Backend restarts | Deadlines are in PostgreSQL. On start-up the server picks up unfinished battles. |
| Judge0 is slow | The submission keeps its `received_at` time. |
| Judge0 is down | Retried, then the battle becomes `VOID`. |
| Two threads finish one battle | The battle row is locked and the unique constraint rejects a second result. |

## Live channels

| Channel | Carries | Who may subscribe |
|---|---|---|
| `/user/queue/matchmaking` | Match found, ready check | The signed-in user only |
| `/topic/battles/{id}` | Countdown, start, opponent progress, end | Participants of that battle |
| `/user/queue/battles` | Your own verdicts | The signed-in user only |
| `/user/queue/notifications` | Achievements, challenges | The signed-in user only |

The JWT is checked when connecting. Participation is checked on every subscription, not
only in the page.
