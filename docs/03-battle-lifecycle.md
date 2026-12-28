# 3. Battle lifecycle and matchmaking

## Battle states

```mermaid
stateDiagram-v2
    [*] --> LOBBY: friend challenge created
    [*] --> READY_CHECK: random match found
    [*] --> COUNTDOWN: battle against the computer
    LOBBY --> READY_CHECK: friend joins
    LOBBY --> CANCELLED: closed or 10 min pass
    READY_CHECK --> COUNTDOWN: both press Ready
    READY_CHECK --> CANCELLED: somebody leaves or time is over
    COUNTDOWN --> IN_PROGRESS: server clock reaches starts_at
    COUNTDOWN --> CANCELLED: server was off for the whole battle
    IN_PROGRESS --> EVALUATING: deadline, surrender or nobody can catch up
    EVALUATING --> COMPLETED: all received code is judged
    EVALUATING --> VOID: no sandbox for 3 minutes
    COMPLETED --> [*]
    CANCELLED --> [*]
    VOID --> [*]
```

`EVALUATING` matters for fairness. Code sent one second before the deadline is still
judged before anyone is declared the winner.

`VOID` means the sandbox failed, not the players. Nobody wins, and nobody loses rating.

A battle ends early when one player has solved the question and the other one can no longer get more
points. After every verdict, the server calculates this moment and saves it as `clinched_at`. Both players
see it, because their clock then runs to this moment instead of the deadline. The rule is explained in
[Scoring](04-scoring.md#ending-early-the-clinch-rule).

## Finding an opponent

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
    D --> E{"Waited 20 s?"}
    E -- "No" --> C
    E -- "Yes" --> F["Suggest the computer, a friend<br/>or practice, and go on searching"]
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

### Play the computer

One click starts the countdown, because the computer is always ready. It counts as practice: XP for the first
solution of a question, but no rating, no wins and no battle XP. Otherwise, somebody could climb the ranking
without ever meeting a person. How it plays is explained in
[Architecture](01-architecture.md#how-the-computer-plays).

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
    S-->>A: COUNTDOWN (starts_at, server time)
    S-->>B: COUNTDOWN (starts_at, server time)
    Note over A,B: Both see 3, 2, 1. The question is not sent yet.
    S-->>A: IN_PROGRESS (question, deadline_at)
    S-->>B: IN_PROGRESS (question, deadline_at)
    A->>S: Submit code
    S-->>B: Opponent submitted
    S-->>A: Your result: 6 of 10 passed
    S-->>B: Opponent passed 6 of 10
    B->>S: Submit code
    S-->>B: Your result: all passed
    S-->>A: Opponent passed 10 of 10
    Note over S: Deadline, surrender, or nobody can catch up
    S-->>A: EVALUATING
    S-->>B: EVALUATING
    S->>S: Judge remaining code, then decide the winner
    S-->>A: COMPLETED (points, rating, XP)
    S-->>B: COMPLETED (points, rating, XP)
```

### After the battle

The winner, the points, both ratings and the XP are saved **in one transaction**: either everything is saved
or nothing. So a crash can never leave a winner without a reward.

Both players can press **Rematch**. The first one opens a lobby that belongs to this battle, and the other
one sees "wants to play again" on the result page. With the same button, they join that lobby. If both press
at the same moment, there is still only one lobby.

### The replay

Both players can watch a finished battle again: who sent which code at which moment, how many tests it passed and
how the points developed. It exists from the moment the result is saved, never earlier. A battle can still be
won while the last code is being checked, so until then the server refuses it.

### What each player can see

| Information | You | Opponent |
|---|---|---|
| Number of tests passed | Yes | Yes |
| Points, and where they come from | After the battle | After the battle |
| Input and output of failed **public** tests | Yes, with **Run** | No |
| Details of **hidden** tests | Never, only pass or fail | Never |
| Your code | Yes | Only in the replay, once the result is certain |

## Timer rules

- The server decides the time. It sends `starts_at`, `deadline_at` and its own clock.
- The browser measures the difference to its own clock and only *draws* the countdown.
- Changing the computer's clock changes the picture, not the deadline.
- The question is sent when the battle starts, so it cannot be read early in the browser's
  network tab.

## When things go wrong

| Situation | What happens |
|---|---|
| Connection drops | The timer continues. The browser keeps the code, tries again and then asks for the full battle state. Code that was on its way is sent again for up to 2 minutes, and never counts twice. |
| Player never returns | Their best submission so far counts at the deadline. |
| Player surrenders | The opponent wins, no matter who has more points. |
| Player has solved the question | They are finished and wait. **Run** still works. The opponent can go on as long as a win is possible. |
| Same code sent twice | Refused with a note. The best code counts anyway, so nothing is lost. |
| Two submissions at once | One at a time per player, 10 s apart, 20 per battle. |
| Backend restarts | Deadlines are in PostgreSQL. On start-up the server picks up unfinished battles and judges code that was waiting. |
| Backend is off for the whole battle | The battle becomes `CANCELLED`. |
| Judge0 is slow | The submission keeps its `received_at` time. |
| Judge0 is down | The code is tried again every 3 seconds, and players can send better code meanwhile. If there is still no verdict 3 minutes after the end, the battle becomes `VOID`. After a surrender it is `COMPLETED`, because the winner is known. |
| Only this code breaks the sandbox | It gets two chances and then counts as not checked. Otherwise a player who is losing could make every battle `VOID`. Our own solution shows whether the sandbox works. |
| Older code of the leader is still being checked | It could be wrong and cost the leader points, so the battle does not end early before that is known. |
| A verdict arrives after the battle has given up on it | It is ignored. A submission that is finished never changes again. |
| Two threads finish one battle | The battle row is locked, so one of them comes second and changes nothing. Unique constraints also reject a second result and a second reward. |

## Live channels

| Channel | Carries | Who may subscribe |
|---|---|---|
| `/user/queue/battles` | Your battle, exactly as you may see it, after every change | The signed-in player only |
| `/user/queue/notifications` | Your list of notifications, after every change | The signed-in player only |

**There is only one kind of message: the whole battle.** Our first plan had seven kinds, such as "started"
or "opponent submitted". A browser that misses one of them would show something wrong. Now every message
replaces everything before it, and `GET /battles/{id}` answers in the same form. So a page that was
offline is correct again after one answer. Three rules make this safe:

- **Every change raises the `revision` of the battle.** The browser ignores a message with a lower number,
  which can happen when two messages overtake each other.
- **The server builds a separate message for each player.** The code, verdict and compiler message of one
  player are never in the message of the other.
- **The live connection only brings news.** Players act through normal requests. A message from a player
  over the live connection is refused.

The website also asks every 5 seconds, in case a message was lost, and every second while the connection is
down.

### How the live connection is secured

- The browser cannot send a token when it opens a WebSocket. So the connection opens without one, and the
  first message must contain the access token. Without it, the server closes the connection after about
  10 seconds.
- The connection ends together with its token, after 15 minutes at most. The website gets a new token and
  connects again. The player does not notice.
- Only `/user/queue/battles` can be subscribed. Spring adds the player's id from the token to the name, so
  nobody can listen to somebody else.
- Only pages from our own address can connect. A player can have 10 connections, and a message from the
  browser can have 8 KB.
