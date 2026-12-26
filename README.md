# Code Royale

A competitive multiplayer coding platform. Two players get the same Java question at the
same moment, write a solution against the clock, and the server decides the winner fairly.
Around the battles there are XP, ranks, practice and structured Java and DSA learning.

> **Current state: Phase 10, ranks and rewards.** You can practise with 12 Java questions, challenge a friend
> with a link or look for a random opponent, and play a whole battle: same question, same clock, and you see
> live how many tests your opponent has passed. At the end, the server decides who has won and shows where the
> points come from. Practice and battles bring XP, five ranks, 16 achievements, a daily streak and coins for
> new avatars, and three leaderboards compare all players. **Still missing:** learning missions follow in
> Phase 11, hints and explanations in Phase 12.
> See [PROJECT_STATUS.md](PROJECT_STATUS.md).

## Run it on Windows

You need [Java 21](https://adoptium.net), [Node.js](https://nodejs.org) 22.22 or newer and
[Docker Desktop](https://docs.docker.com/desktop/setup/install/windows-install/). Maven is not
needed: the project downloads the right version itself.

**Once:** copy `infra/.env.example` to `infra/.env` and replace every `change-me` with your own
long, random value. Git ignores this file. This prints a good value, a new one each time:

```powershell
[guid]::NewGuid().ToString('N') + [guid]::NewGuid().ToString('N')
```

If your `infra/.env` is older than Phase 4, add a line `JWT_SECRET=` with such a value. The
backend does not start without it.

**Every time:** open Docker Desktop, then two terminals in the project folder.

**Terminal 1, the backend.** It also starts the databases PostgreSQL and Redis, and Judge0, the
sandbox that runs the code of players. It creates missing tables:

```powershell
.\scripts\backend.cmd
```

The very first start downloads about 3.4 GB for the sandbox and needs about 15 GB of disk space.
Later it takes a few seconds. The sandbox needs up to a minute more than the backend. Until the
backend writes `The sandbox is ready`, the website works but cannot run code.

**Terminal 2, the website:**

```powershell
.\scripts\frontend.cmd
```

Then open http://localhost:5173. The top right corner should say **Server online**. Click
**Create your account** to sign up, then on **Practice**. Stop either one with `Ctrl+C`.

In a question, **Run** tries your code with the public tests and shows what it returned and printed.
**Submit**, or `Ctrl+Enter`, checks it with all tests.

### Try it with two players

You need two accounts at the same time, so open the website in your normal window and in a private
window (or in a second browser), and sign in with a different account in each.

- **Challenge a friend:** click it in the arena, copy the link and open it in the other window. Accept
  the challenge there, then press **I am ready** in both.
- **Find a match:** choose the same difficulty in both windows and click it in both. You have 15 seconds
  to press **I am ready**.

After the countdown, both windows show the same question. **Run** is private. **Submit** counts, and the
other window shows at once how many tests your code passed. You can reload the page or lose the connection
at any time: the clock goes on, and your code is kept in the browser.

The battle ends when the time is over, when somebody surrenders, or as soon as nobody can catch up any more.
Fast and correct code can end it at once. Then both windows show the result: the winner, the points for
correctness, time and efficiency, and what changed in rating and XP. With **Rematch** in both windows, the same
two players meet again. Only the first 3 battles within 24 hours against the same person change rating and
bring XP for the battle. The points are explained in [Scoring](docs/04-scoring.md).

### Collect XP and climb

The first solution of every practice question brings XP, and so does the first solution of each day. The
bell at the top tells you what you got, also while you are on another page. **Level** at the top opens your
achievements, **Leaderboard** shows the best of this month, by rating and of all time, and in your profile you
can spend your coins on avatars. All rules are in [Scoring](docs/04-scoring.md).

The link starts with `localhost`, so it only works on your own computer. Friends on other computers can
play after the release in Phase 13.

After getting a new version of the project, stop both and start them again. The scripts then add
new libraries, tables and questions by themselves.

Use Chrome, Edge or Firefox. Safari does not keep the sign-in cookie without HTTPS.

| Address | What it shows |
|---|---|
| http://localhost:5173 | The website |
| http://localhost:8080/swagger-ui.html | The API, with buttons to try it |
| http://localhost:8080/actuator/health | Whether the backend is healthy |

## Test it

Docker Desktop must be open. The backend tests create their own empty databases and remove them
afterwards, so your data is safe. The tests with hostile programs need the sandbox and are skipped
while it is not running. They measure real time, so nothing else that is heavy should run next to them.

```powershell
.\scripts\backend.cmd test
```

```powershell
.\scripts\frontend.cmd test
```

## Databases

The backend script starts both by itself. **PostgreSQL** keeps everything that must last. **Redis** only
holds the line of players who look for a random opponent. If Redis stops, players can still challenge
friends. Your data stays when you stop the databases with this command:

```powershell
docker compose -f infra/compose.yaml down
```

To look inside PostgreSQL, start the backend and run this. `\dt` lists the tables and `\q` quits:

```powershell
docker compose -f infra/compose.yaml exec postgres psql -U coderoyale
```

The tables come from the numbered files in
[backend/src/main/resources/db/migration](backend/src/main/resources/db/migration). Flyway runs
each file once. **Never change a file that has already run.** Add a new one instead.

## Make an account an admin

Nobody can become an admin on the website. While the backend runs, use this command with the
username instead of `Asha`, then log out and in again:

```powershell
docker compose -f infra/compose.yaml exec postgres psql -U coderoyale -c "insert into user_roles (user_id, role_id) select users.id, roles.id from users, roles where users.username = 'Asha' and roles.name = 'ADMIN'"
```

It should answer `INSERT 0 1`. The menu then shows **Admin**, where you manage the questions.

## Write questions

Click **Admin**, then **New question**. The page checks that every test fits the method. A saved
question is a draft that players cannot see. **Check our solution** runs your solution with all
tests. When it passes, you can click **Publish**. To change a published question, archive it first.
Once a player has sent code for a question or had it in a battle, it can no longer change.

The first 12 questions come from
[backend/src/main/resources/questions](backend/src/main/resources/questions). The backend copies
them only into a database without any questions. After that the database counts, so change
questions on the admin page and not in these files.

## Judge0, the sandbox for the code of players

The backend script starts it. It keeps running after you stop the backend and uses about 700 MB of
memory. This stops it:

```powershell
docker compose -f infra/judge0/compose.yaml --env-file infra/.env stop
```

If the website says that the sandbox is not available, look at Docker Desktop. All four parts of
`code-royale-judge0` should be running. This sends 11 test programs through it, and the last line
should say `all passed`:

```powershell
node --env-file=infra/.env infra/judge0/trial.mjs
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
| [Battle lifecycle](docs/03-battle-lifecycle.md) | Matchmaking, timer, live connection, failures |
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
