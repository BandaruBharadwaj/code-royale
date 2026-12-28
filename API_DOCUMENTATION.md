# API documentation

> **Accounts, questions, running code, finding an opponent and live battles work. The rest is planned.**
> Each phase changes its endpoints from "Planned" to "Working" after they are tested. While
> the backend runs, http://localhost:8080/swagger-ui.html shows the working endpoints. To try
> the protected ones there, log in, copy `accessToken` and paste it under **Authorize**.

## Conventions

- Base path: `/api/v1`
- Format: JSON. Times are UTC in ISO 8601 format.
- Sign-in: `Authorization: Bearer <access token>`
- Errors use the standard "problem details" format:

```json
{
  "title": "Not Found",
  "status": 404,
  "detail": "There is no player with this name."
}
```

If the problem belongs to input fields, `errors` names them:

```json
{
  "title": "Bad Request",
  "status": 400,
  "detail": "Please check the marked fields.",
  "errors": { "username": "Use 3 to 20 letters, digits or underscores" }
}
```

Every endpoint needs a sign-in, except `/status` and `/auth/...`. Without one, even an unknown
address answers 401.

| Status | Meaning |
|---|---|
| 400 | The input is invalid |
| 401 | Not signed in, or the token has expired |
| 403 | Signed in, but not allowed |
| 404 | Not found, or not visible to you |
| 409 | Conflicts with the current state, for example the battle has ended |
| 429 | Too many requests. `Retry-After` says how many seconds to wait |
| 503 | The sandbox or the line for random matches is not available. Try again later |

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
| POST | `/auth/register` | Create an account and sign in | **Working** |
| POST | `/auth/guest` | Play without an account | **Working** |
| POST | `/auth/login` | Get an access token and refresh cookie | **Working** |
| POST | `/auth/refresh` | Get a new access token with the cookie | **Working** |
| POST | `/auth/logout` | Cancel the refresh token of this browser | **Working** |
| GET | `/users/me` | Own profile | **Working** |
| PATCH | `/users/me` | Change display name, bio, avatar | **Working** |
| POST | `/users/me/account` | Turn a guest into a player with an email and a password | **Working** |
| GET | `/players/{username}` | Public profile, without the email address | **Working** |

#### Register and log in

```http
POST /api/v1/auth/register

{ "email": "asha@example.com", "username": "Asha", "password": "at least 10 characters" }
```

`/auth/login` takes only `email` and `password`. Both answer like this, `register` with status
201 and `login` with 200. `/auth/refresh` needs no body and gives the same answer:

```json
{
  "accessToken": "eyJhbGciOi...",
  "expiresInSeconds": 900,
  "user": {
    "username": "Asha",
    "guest": false,
    "email": "asha@example.com",
    "displayName": "Asha",
    "avatarKey": "crown",
    "bio": null,
    "roles": ["PLAYER"],
    "memberSince": "2026-12-25T13:10:05.120Z"
  }
}
```

The refresh token is not in the answer. It arrives as the cookie `refresh_token`, which
JavaScript cannot read. It is valid for 14 days or until logout.

| Rule | Value |
|---|---|
| Username | 3 to 20 letters, digits or underscores. Cannot be changed |
| Password | At least 10 characters, at most 72 bytes |
| Email or username taken, in any upper or lower case | 409, with the field in `errors` |
| Email or password wrong | 401, without saying which one |
| Account blocked | 403, only after the right password |
| Logins from one address | 10 wrong ones for one email, 100 wrong ones in total, per 15 minutes |
| Sign-ups from one address | 100 per hour, guests included |

#### Play as a guest

`POST /auth/guest` needs no body and answers like `register`, with status 201. The name is chosen by the server,
for example `Guest-7KQ2XM`, `guest` is true and `email` is empty. A guest may do everything that a player may.
There is no password, so the account can only be used in the browser that has the cookie.

`POST /users/me/account` takes the same body as `/auth/register` and answers with the new profile. Everything the
guest has earned stays, and the player remains signed in. An account that is not a guest gets 409.

#### Change the profile

Fields that are missing stay as they are. An empty `bio` removes it. The answer is the new
profile.

```http
PATCH /api/v1/users/me

{ "displayName": "Asha R.", "bio": "Learning Java", "avatarKey": "gem" }
```

| Field | Rule |
|---|---|
| `displayName` | 1 to 40 characters with at least one letter or digit |
| `bio` | At most 300 characters, line breaks allowed |
| `avatarKey` | `bolt`, `crown`, `shield`, `flame`, `star`, `gem`, or one that you have bought, see [Avatars](#example-buy-an-avatar) |

#### Example: read a public profile

`GET /players/Asha` also shows how successful a player is:

```json
{
  "username": "Asha",
  "displayName": "Asha R.",
  "avatarKey": "gem",
  "bio": "Learning Java",
  "memberSince": "2026-12-25T10:12:04.120Z",
  "rating": 1101,
  "wins": 3,
  "losses": 1,
  "draws": 0,
  "xp": 1475,
  "level": 5,
  "rank": "APPRENTICE",
  "bestStreak": 4
}
```

`rank` is `ROOKIE_CODER`, `APPRENTICE`, `HACKER`, `CODE_MASTER` or `LEGEND`. `bestStreak` is the longest row of
days with a solved question. See [Scoring](docs/04-scoring.md#levels-and-ranks).

### Questions and submissions (Phases 5 and 6)

| Method | Path | Purpose | Status |
|---|---|---|---|
| GET | `/questions` | All published questions, from easy to hard | **Working** |
| GET | `/questions/{slug}` | Statement, starter code, public tests | **Working** |
| POST | `/questions/{slug}/run` | Try code on the public tests. Nothing is saved | **Working** |
| POST | `/questions/{slug}/submissions` | Send code for judging with all tests | **Working** |
| GET | `/submissions/{id}` | Own submission and its verdict | **Working** |

The list is short, so the website filters it itself.

#### Example: read a question

```http
GET /api/v1/questions/power-pair
```

```json
{
  "slug": "power-pair",
  "title": "Power pair",
  "difficulty": "EASY",
  "topic": "HASH_MAPS",
  "statement": "A duo challenge needs a team of two players ...",
  "starterCode": "import java.util.*;\n\nclass Solution { ... }",
  "timeLimitMs": 2000,
  "examples": [
    {
      "arguments": [
        { "name": "powers", "value": "[2,7,11,4]" },
        { "name": "target", "value": "9" }
      ],
      "expected": "[0,1]"
    }
  ],
  "hiddenTests": 7
}
```

- `examples` are the public tests. Of the hidden tests, players only learn how many there are.
- All test values are texts, because JavaScript would silently round large numbers.
- Drafts and archived questions answer 404, exactly like questions that do not exist.
- The statement is plain text with three signs: an empty line starts a paragraph, `- ` makes a
  list, and backticks show code. HTML has no effect.

#### Example: run code

```http
POST /api/v1/questions/power-pair/run

{ "sourceCode": "class Solution { ... }" }
```

The answer comes when the program has finished, usually after about a second. This one crashed in
the second of three public tests:

```json
{
  "verdict": "RUNTIME_ERROR",
  "compilerMessage": null,
  "tests": [
    { "verdict": "PASSED", "answer": "[0,1]", "printed": "target 9", "error": null, "millis": 3 },
    {
      "verdict": "RUNTIME_ERROR",
      "answer": null,
      "printed": "target 11",
      "error": "ArithmeticException: / by zero (line 9)",
      "millis": null
    },
    { "verdict": "PASSED", "answer": "[0,1]", "printed": "target 8", "error": null, "millis": 0 }
  ]
}
```

#### Example: submit code

```http
POST /api/v1/questions/power-pair/submissions
Idempotency-Key: 5f0c1f0e-7f0a-4d0e-9a53-0d7b0f6c2a11

{ "sourceCode": "class Solution { ... }" }
```

It answers 202 at once, with the status `QUEUED`. Ask `GET /submissions/{id}` until the status is
neither `QUEUED` nor `RUNNING`. Here, only two of the ten tests are shown:

```json
{
  "id": "0b9f6a3e-2f1d-4c58-8a77-3f2b7a1c9d10",
  "question": "power-pair",
  "status": "WRONG_ANSWER",
  "receivedAt": "2026-12-25T15:04:31.120Z",
  "compilerMessage": null,
  "testsPassed": 7,
  "testsTotal": 10,
  "runtimeMs": 134,
  "memoryKb": 42000,
  "tests": [
    { "hidden": false, "passed": true },
    { "hidden": true, "passed": false }
  ]
}
```

| Verdict | Meaning |
|---|---|
| `ACCEPTED` | All tests passed |
| `WRONG_ANSWER` | A test got another answer |
| `TIME_LIMIT`, `MEMORY_LIMIT` | Too slow, or more than 256 MB. After `TIME_LIMIT`, the later tests do not run |
| `RUNTIME_ERROR` | An exception, or the program ended early |
| `COMPILE_ERROR` | `compilerMessage` says why. Also used when the class or method has another name |
| `SYSTEM_ERROR` | Only for submissions: the sandbox failed. It does not count |

A single test can also be `PASSED` or `NOT_RUN`. The overall verdict is that of the first test that
did not pass.

| Rule | Value |
|---|---|
| Code | 1 to 50,000 characters |
| `Idempotency-Key` | A new UUID for each click. The same key returns the same submission |
| Same code again | Returns the earlier submission, unless the sandbox had failed |
| Limits | One program at a time and 20 per minute per player, Run and Submit together. Otherwise 429 |
| Submissions of other players | 404, like unknown ones |
| Decimal numbers | Right if they differ by at most 0.000001, or by a millionth for large numbers |

There is no way to get the output of a submission, because it could contain hidden tests.

### Matchmaking and battles (Phases 7 to 9, and 11)

| Method | Path | Purpose | Status |
|---|---|---|---|
| POST | `/matchmaking/queue` | Look for a random opponent | **Working** |
| GET | `/matchmaking/queue` | How the search is going. Ask every second | **Working** |
| DELETE | `/matchmaking/queue` | Stop searching | **Working** |
| POST | `/battles/challenges` | Open a lobby for a friend | **Working** |
| GET | `/battles/challenges/{code}` | Who invites you, before you join | **Working** |
| POST | `/battles/challenges/{code}/join` | Join by invite code | **Working** |
| POST | `/battles/computer` | Start a battle against the computer | **Working** |
| GET | `/battles` | Your last 20 finished battles, the newest first | **Working** |
| GET | `/battles/current` | The lobby or battle you are in, or 204 | **Working** |
| GET | `/battles/{id}` | One of your battles, with everything you may know | **Working** |
| POST | `/battles/{id}/ready` | Confirm ready | **Working** |
| POST | `/battles/{id}/leave` | Close a lobby or decline a match | **Working** |
| POST | `/battles/{id}/run` | Try code with the public tests. The opponent does not notice | **Working** |
| POST | `/battles/{id}/submissions` | Submit code | **Working** |
| POST | `/battles/{id}/surrender` | Give up. Doing it twice changes nothing | **Working** |
| POST | `/battles/{id}/rematch` | Meet the same opponent again | **Working** |
| GET | `/battles/{id}/replay` | Everything both players sent in a finished battle | **Working** |

There is deliberately no endpoint for sending a score or finishing a battle. The result is part of the battle
itself, see [the result](#example-the-result).

#### Example: look for a random opponent

```http
POST /api/v1/matchmaking/queue

{ "difficulty": "MEDIUM" }
```

```json
{
  "state": "WAITING",
  "difficulty": "MEDIUM",
  "since": "2026-12-25T16:04:31.120Z",
  "ratingFrom": 900,
  "ratingTo": 1100,
  "serverTime": "2026-12-25T16:04:31.124Z",
  "battleId": null
}
```

Ask `GET /matchmaking/queue` every second. **Whoever does not ask for 10 seconds loses the place in the
line.** When the `state` is `IN_BATTLE`, `battleId` leads to the battle. `NOT_WAITING` means that you are
not in the line. While the server is creating a battle, the values between `state` and `serverTime` can
be empty for a moment.

#### Example: challenge a friend

`POST /battles/challenges` with the same body answers 201 with the new lobby. All other endpoints of
battles, except `run`, answer in the same form:

```json
{
  "id": "5d1f4f0e-8c0b-4b38-9c39-0f1f3a7f6f11",
  "revision": 3,
  "matchType": "FRIEND",
  "status": "READY_CHECK",
  "difficulty": "MEDIUM",
  "inviteCode": "KP3CHYQCA9",
  "expiresAt": "2026-12-25T16:09:31.120Z",
  "startsAt": null,
  "deadlineAt": null,
  "clinchedAt": null,
  "endedAt": null,
  "serverTime": "2026-12-25T16:04:31.124Z",
  "question": null,
  "you": {
    "username": "Asha",
    "displayName": "Asha R.",
    "avatarKey": "gem",
    "rating": 1000,
    "state": "READY",
    "attempts": []
  },
  "opponent": {
    "username": "Ben",
    "displayName": "Ben",
    "avatarKey": "bolt",
    "rating": 1000,
    "state": "JOINED",
    "attempts": []
  },
  "work": null,
  "result": null,
  "rematchOffered": false
}
```

`revision` goes up with every change. If two answers overtake each other, the higher number is right.
`matchType` is `FRIEND`, `RANDOM` or `COMPUTER`. `deadlineAt`, `question` and `work` are empty until the battle starts, and `result` until it is `COMPLETED`.

| Status | Meaning |
|---|---|
| `LOBBY` | Waiting for the friend until `expiresAt`. `opponent` is empty |
| `READY_CHECK` | Both must press Ready before `expiresAt` |
| `COUNTDOWN` | Both are ready. The battle starts at `startsAt`. Only then does the answer contain the question |
| `IN_PROGRESS` | Both can send code until `clinchedAt`, or until `deadlineAt` if `clinchedAt` is empty |
| `EVALUATING` | The battle ended at `endedAt`, and the last code is being checked |
| `COMPLETED` | The battle is over and counts. A player who gave up has the `state` `SURRENDERED` |
| `VOID` | The sandbox did not work for 3 minutes after the end. The battle does not count |
| `CANCELLED` | It did not take place. The `state` of the players shows why: `JOINED`, `READY` or `LEFT`. If both were `READY`, the server was off |

`clinchedAt` is the moment from which the player who is behind can no longer win. It can move closer when that
player sends wrong code.

| Rule | Value |
|---|---|
| Rating of a random opponent | At most 100 more or less, 50 more after every 5 seconds, at most 500 |
| Time to press Ready | 15 seconds for a random match, 5 minutes for friends |
| A lobby stays open | 10 minutes |
| If a random match fails | Whoever was ready goes back to the line with the time already waited |
| Leaving | Possible until the countdown starts, then 409 |
| At the same time | One lobby or battle per player. Otherwise 409 |
| Limits per minute | 20 searches, 10 lobbies and battles against the computer together, 20 wrong invite codes. Otherwise 429 |
| Battles of other players | 404, like unknown ones |
| Closed or unknown invite codes | 404. Somebody else was faster: 409 |
| Blocked accounts | 403 |
| Redis does not answer | 503 for random matches. Lobbies still work |

#### Example: play the computer

`POST /battles/computer` with `{ "difficulty": "EASY" }` answers 201 with a battle that is already in its
countdown. Nobody has to press Ready. The opponent is `Royale-Bot` with an empty `rating`, and everything else
works like a battle between two people. The result has no ratings, and its `reward` has the lines of practice
instead of `BATTLE`. A search for a random opponent ends.

#### Example: submit code in a battle

```http
POST /api/v1/battles/{id}/submissions
Idempotency-Key: 5f0c1f0e-7f0a-4d0e-9a53-0d7b0f6c2a11

{ "sourceCode": "class Solution { ... }" }
```

The answer is 202 with the whole battle, as above. These parts tell how it is going, here a few seconds
later, when the code has been checked:

```json
{
  "you": {
    "username": "Asha",
    "attempts": [
      { "receivedAt": "2026-12-26T05:25:33.446Z", "checked": true, "testsPassed": 8 }
    ]
  },
  "opponent": {
    "username": "Ben",
    "attempts": [
      { "receivedAt": "2026-12-26T05:25:40.120Z", "checked": false, "testsPassed": null }
    ]
  },
  "work": {
    "submissionsLeft": 19,
    "nextSubmissionAt": "2026-12-26T05:25:43.446Z",
    "lastSubmission": {
      "id": "0b9f6a3e-2f1d-4c58-8a77-3f2b7a1c9d10",
      "status": "WRONG_ANSWER",
      "testsPassed": 8,
      "testsTotal": 10
    }
  }
}
```

- `attempts` is all that players learn about each other. If `checked` is true and `testsPassed` is empty, the
  sandbox could not check that code. It does not use up a submission.
- `work` is only for you. `lastSubmission` has the same form as in practice, see
  [submit code](#example-submit-code).
- `run` answers like [run code](#example-run-code) in practice.

| Rule | Value |
|---|---|
| Submissions | 20 per battle, 10 seconds apart (429), one at a time (429) |
| Runs | 20 per minute, otherwise 429 |
| Exactly the same code again | 409. The best code counts, so nothing is lost |
| The same `Idempotency-Key` again | 202 with the current battle. The code counts once, even if the battle is over |
| Before the start and after the end | 409 |
| After your code has passed every test | You are finished, so more submissions answer 409. `run` still works |
| End of the battle | The deadline, a surrender, or `clinchedAt`. See [Scoring](docs/04-scoring.md#ending-early-the-clinch-rule) |
| The question of a running battle in practice | `run` and `submissions` answer 409 |
| The sandbox does not work | Submitted code is tried again. `run` answers 503 |

#### Example: the result

When the battle is `COMPLETED`, its `result` shows who won and why:

```json
{
  "outcome": "WIN",
  "endReason": "CLINCHED",
  "you": {
    "total": 942, "correctness": 800, "time": 62, "efficiency": 80,
    "ratingBefore": 1084, "ratingAfter": 1101
  },
  "opponent": {
    "total": 617, "correctness": 617, "time": 0, "efficiency": 0,
    "ratingBefore": 1102, "ratingAfter": 1085
  },
  "reward": {
    "xp": 260,
    "lines": [
      { "source": "BATTLE", "name": null, "xp": 150 },
      { "source": "DAILY", "name": null, "xp": 10 },
      { "source": "ACHIEVEMENT", "name": "Flawless", "xp": 100 }
    ],
    "newLevel": 5,
    "newRank": "APPRENTICE"
  }
}
```

| Field | Meaning |
|---|---|
| `outcome` | `WIN`, `DRAW` or `LOSS`, always from your side |
| `endReason` | `CLINCHED` (nobody could catch up any more), `DEADLINE` or `SURRENDER` |
| `ratingBefore`, `ratingAfter` | Both are empty if the battle did not count, because the same two players had already played 3 battles within 24 hours. Then there is no `BATTLE` line either |
| `reward` | What you have earned with this battle. Only you see it |
| `reward.lines` | Every part of it. `source` is `BATTLE`, `DAILY` (the first solution of the day) or `ACHIEVEMENT` |
| `newLevel`, `newRank` | Empty if they are still the same |

Battles from Phase 8 have no `result`, because there were no points yet.

After a battle against the computer, `ratingBefore` and `ratingAfter` are empty, and `reward.lines` can have the
source `PRACTICE` (the first solution of this question).

#### Example: rematch

`POST /battles/{id}/rematch` needs no body and answers with the new lobby. The first player opens it, and the
second one joins it with the same request. While the opponent is waiting there, `rematchOffered` of the old
battle is true.

| Rule | Value |
|---|---|
| Which battles | `COMPLETED` or `VOID`, otherwise 409 |
| Difficulty | The same as before |
| Everything else | Like a friend challenge: 10 per minute, one battle at a time, open for 10 minutes |
| Against the computer | There is no lobby. The answer is a new battle in its countdown |

#### Example: the last battles

`GET /battles` lists only battles with a result:

```json
[
  {
    "id": "cff4ca88-2916-4c14-8eae-57eafa12d2fc",
    "matchType": "COMPUTER", "difficulty": "EASY", "questionTitle": "Energy refills",
    "completedAt": "2026-12-28T07:31:08.412Z",
    "outcome": "WIN", "points": 970, "opponentPoints": 380, "ratingChange": null,
    "opponentUsername": "Royale-Bot", "opponentName": "Royale Bot", "opponentAvatarKey": "robot"
  }
]
```

`ratingChange` is empty if the battle did not change the rating.

#### Example: a replay

`GET /battles/{id}/replay` shows what both players sent, and how many points each code was worth at that moment:

```json
{
  "id": "cff4ca88-2916-4c14-8eae-57eafa12d2fc",
  "matchType": "COMPUTER", "difficulty": "EASY",
  "question": "energy-refills", "questionTitle": "Energy refills",
  "startsAt": "2026-12-28T07:29:24.901Z",
  "endedAt": "2026-12-28T07:31:07.950Z",
  "deadlineAt": "2026-12-28T07:39:24.901Z",
  "outcome": "WIN", "endReason": "CLINCHED",
  "you": {
    "username": "Asha", "displayName": "Asha R.", "avatarKey": "gem", "points": 970,
    "codes": [
      {
        "receivedAt": "2026-12-28T07:29:50.633Z", "status": "WRONG_ANSWER",
        "testsPassed": 5, "testsTotal": 10, "runtimeMs": 212, "points": 380,
        "sourceCode": "class Solution { ... }"
      }
    ]
  },
  "opponent": { "username": "Royale-Bot", "displayName": "Royale Bot", "avatarKey": "robot", "points": 380, "codes": [] }
}
```

| Rule | Value |
|---|---|
| Battles of other players, and unknown ones | 404 |
| The battle is still running, or its last code is being checked | 409. Nobody can read the opponent's code before the result is certain |
| Battles that did not take place or did not count | 409 |
| `testsPassed` | Empty if the sandbox could not check this code |
| Hidden tests | Never part of the answer, only how many were passed |

### Progress and rewards (Phase 10)

| Method | Path | Purpose | Status |
|---|---|---|---|
| GET | `/users/me/progress` | XP, level, rank, coins and daily streak | **Working** |
| GET | `/users/me/avatars` | Coins, and all avatars with their prices | **Working** |
| POST | `/users/me/avatars/{key}` | Buy an avatar | **Working** |
| GET | `/practice/solved` | The slugs of the questions that you have solved in practice | **Working** |
| GET | `/achievements` | All achievements and own progress | **Working** |
| GET | `/players/{username}/achievements` | What a player has unlocked, the newest first | **Working** |
| GET | `/leaderboards` | A ranking and your own place in it | **Working** |
| GET | `/notifications` | Your 30 newest notifications | **Working** |
| POST | `/notifications/read` | Mark notifications as read | **Working** |

There is no request that asks for a reward. The server gives rewards by itself when a question is solved or a
battle ends. The rules are in [Scoring](docs/04-scoring.md#what-brings-xp).

#### Example: your progress

```json
{
  "progress": {
    "xp": 1240,
    "level": 5, "levelStartsAt": 1000, "nextLevelAt": 1500,
    "rank": "APPRENTICE", "nextRank": "HACKER", "nextRankAt": 5000
  },
  "coins": 74,
  "streak": { "days": 4, "best": 9, "countedToday": false, "dayEndsAt": "2026-12-27T00:00:00Z" }
}
```

`nextRank` and `nextRankAt` are empty for legends. While `countedToday` is false, the player has time until
`dayEndsAt` to keep the streak.

#### Example: buy an avatar

`POST /users/me/avatars/ghost` needs no body. It answers like `GET /users/me/avatars`, with the new number of
coins:

```json
{ "coins": 49, "avatars": [ { "key": "bolt", "price": 0, "owned": true }, { "key": "ghost", "price": 25, "owned": true } ] }
```

| Rule | Value |
|---|---|
| Not enough coins | 409. The message says how many are missing |
| Unknown avatar | 404 |
| Bought before, or free | 200, and it costs nothing |
| To wear it | `PATCH /users/me` with its `avatarKey` |

#### Example: achievements

```json
[
  {
    "code": "SOLVED_5",
    "title": "Warmed up",
    "description": "Solve 5 different questions",
    "goal": 5, "progress": 3, "xp": 50,
    "unlockedAt": null
  }
]
```

#### Example: a leaderboard

`GET /leaderboards?board=MONTH&month=2026-12`

```json
{
  "board": "MONTH",
  "season": {
    "month": "2026-12", "endsAt": "2027-01-01T00:00:00Z", "isOver": false,
    "previous": "2026-11", "next": null
  },
  "players": [
    { "place": 1, "username": "Chen", "displayName": "Chen", "avatarKey": "bolt", "level": 7, "rank": "APPRENTICE", "points": 1200 }
  ],
  "you": { "place": 53, "username": "Asha", "displayName": "Asha R.", "avatarKey": "gem", "level": 5, "rank": "APPRENTICE", "points": 310 }
}
```

| Field | Meaning |
|---|---|
| `board` | `MONTH` (XP of one month, also without this parameter), `RATING` or `XP` (all time) |
| `month` | Only for `MONTH`. Without it, the current one. A month without a ranking answers 404 |
| `season` | Only for `MONTH`. `previous` and `next` are the months that can be opened |
| `players` | The best 50. Equal points share a place |
| `you` | Your own line, also when you are among the best. Empty if you have no points in this ranking |

#### Example: notifications

```json
{
  "unread": 1,
  "items": [
    {
      "id": 812, "type": "REMATCH", "read": false, "createdAt": "2026-12-26T10:12:04.120Z",
      "payload": { "battleId": "0f2c6a57-6a0e-4a53-9f0e-0d9d5a1f3c11", "name": "Ben" }
    }
  ],
  "serverTime": "2026-12-26T10:12:05.007Z"
}
```

| `type` | `payload` |
|---|---|
| `REWARD` | `reward`, in the same form as in the [result of a battle](#example-the-result). In practice, `battleId` is empty and the line `PRACTICE` has the name of the question |
| `REMATCH` | The battle whose page has the button **Accept the rematch**, and the name of the opponent. It disappears when the offer is accepted or over |

`POST /notifications/read` with `{ "upTo": 812 }` marks this one and all older ones as read, and answers with the
new list. Newer ones stay unread, so nothing that arrives at the same moment is missed. Notifications are kept for
30 days.

### Learning and hints (Phases 12 and 13)

| Method | Path | Purpose | Status |
|---|---|---|---|
| GET | `/learning/worlds` | Worlds with own progress | Planned |
| POST | `/learning/missions/{id}/complete` | Send answers for checking | Planned |
| POST | `/hints/explain` | Explain an own failed submission | Planned |
| POST | `/hints/next` | Next hint for a practice question | Planned |

### Administration (Phase 5 onwards, `ADMIN` role)

| Method | Path | Purpose | Status |
|---|---|---|---|
| GET | `/admin/questions` | All questions with their status and number of tests | **Working** |
| GET | `/admin/questions/{id}` | One question with hidden tests and our solution | **Working** |
| POST | `/admin/questions` | Create a draft | **Working** |
| PUT | `/admin/questions/{id}` | Replace the content of a draft or archived question | **Working** |
| POST | `/admin/questions/{id}/verify` | Run our solution on all tests, also the hidden ones | **Working** |
| POST | `/admin/questions/{id}/publish` | Show it to players | **Working** |
| POST | `/admin/questions/{id}/archive` | Take it away from players | **Working** |

#### Example: create a question

```http
POST /api/v1/admin/questions

{
  "slug": "double-it",
  "title": "Double it",
  "statement": "Return `number` times two.",
  "difficulty": "EASY",
  "topic": "MATHS",
  "methodName": "twice",
  "returnType": "int",
  "parameters": [{ "name": "number", "type": "int" }],
  "battleMinutes": 10,
  "timeLimitMs": 2000,
  "referenceSolution": "class Solution { int twice(int number) { return 2 * number; } }",
  "tests": [
    { "hidden": false, "arguments": "[2]", "expected": "4" },
    { "hidden": true, "arguments": "[-7]", "expected": "-14" }
  ]
}
```

The answer contains `id`, `status`, the generated `starterCode`, `referenceTimeMs` and everything
above as `content`. `referenceTimeMs` is empty until `verify` has answered `ACCEPTED`, and again after
every change. `verify` answers like `run`, together with `cpuMillis` and `memoryKb`. It measures a correct
solution 5 times, and the time in the middle counts.

| Rule | Value |
|---|---|
| Types | `int`, `long`, `double`, `boolean`, `String`, `int[]`, `String[]`, `int[][]`, `List<Integer>`, `List<String>` |
| Parameters | 1 to 6 |
| Tests | 2 to 50, at least one public and one hidden. `arguments` is a JSON list with one value per parameter |
| Public tests | At most 300 characters per value, because players read them |
| Battle time | 5 to 60 minutes |
| Time limit per test | 500 to 5,000 milliseconds |
| Mistakes | 400, with the place in `errors`, for example `tests[1].arguments` |
| Address already taken | 409, with `slug` in `errors` |
| Publishing without a passed check | 409. Call `verify` first |
| Changing a published question | 409. Archive it first |
| Changing a question that players have already sent code for or had in a battle | 409. Create a new one |

## Live connection (Phase 8)

WebSocket address: `/ws`, on the same host and port, using STOMP 1.2. **It only brings news.** Players act
through the endpoints above.

1. Open the connection. Only pages from the website's own address may do that.
2. Send `CONNECT` with the header `Authorization: Bearer <access token>` within 10 seconds.
3. Subscribe to one or both channels. There are no others:

| Channel | Message |
|---|---|
| `/user/queue/battles` | After every change, both players get the whole battle in the same form as `GET /battles/{id}`, exactly as that player may see it |
| `/user/queue/notifications` | After every change, the player gets the whole list in the same form as `GET /notifications` |

After a lost connection, ask both addresses once.

| The server closes with | Meaning |
|---|---|
| 4001 | The token is missing, wrong or has expired. Get a new one and connect again |
| 4003 | Not allowed: another channel, sending something, or more than 10 connections of one player |
| 1009 | The message was larger than 8 KB |

Both sides send a heartbeat every 10 seconds. The connection ends when the token expires, after at most
15 minutes.
