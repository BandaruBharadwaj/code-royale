# 7. Running the project

## Run it on Windows

You need [Java 21](https://adoptium.net), [Node.js](https://nodejs.org) 22.22 or newer and
[Docker Desktop](https://docs.docker.com/desktop/setup/install/windows-install/). Maven is not
needed: the project downloads the right version itself.

**Once:** copy `infra/.env.example` to `infra/.env` and replace every `change-me` with your own
long, random value. Git ignores this file. This prints a good value, a new one each time:

```powershell
[guid]::NewGuid().ToString('N') + [guid]::NewGuid().ToString('N')
```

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

Then open http://localhost:5173. The top right corner should say **Server online**. Click **Play now**
and you are in a battle against the computer, without an account. Stop either terminal with `Ctrl+C`.

In a question, **Run** tries your code with the public tests and shows what it returned and printed.
**Submit**, or `Ctrl+Enter`, checks it with all tests.

### Try it alone

- **Play now** on the start page signs you in as a guest and starts an easy battle against the computer. It
  sends a wrong first try and later a correct solution, so somebody who is slow can lose.
- **Watch the replay** on the result page shows how the battle went, with the code of both sides.
- **Keep your progress** turns the guest into an account with an email and a password. A guest exists only in
  this browser: whoever logs out without signing up cannot come back.
- **Practice** has the same questions without a clock.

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
bring XP for the battle. The points are explained in [Scoring](04-scoring.md).

### Collect XP and climb

The first solution of every practice question brings XP, and so does the first solution of each day. The
bell at the top tells you what you got, also while you are on another page. **Level** at the top opens your
achievements, **Leaderboard** shows the best of this month, by rating and of all time, and in your profile you
can spend your coins on avatars. All rules are in [Scoring](04-scoring.md).

The link starts with `localhost`, so it only works on your own computer. Friends on other computers can
play once the project runs on a public server, see the [roadmap](06-roadmap.md).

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

## The demo on GitHub Pages

https://bandarubharadwaj.github.io/code-royale/ shows the website without a server. Everything is the real website, and
only the network is replaced ([frontend/src/demo](../frontend/src/demo)):

- `demoServer.js` answers the requests of the website with recorded answers of the real server.
- `DemoSocket.js` takes the place of the live connection and speaks the same protocol, STOMP.
- `playback.js` plays the recorded battle. Waiting is shortened, and everything that happens is shown at its real speed.
- `autopilot.js` types the recorded code into the editor.

Visitors cannot run code or change anything there, and nothing they do is sent anywhere. The forms for signing in are left
out, so nobody types a password into a page that cannot use it.

GitHub publishes the demo after every push to `main`, as soon as all tests have passed. To see it on your computer, stop
the website if it is running, start the demo with this command and open http://localhost:5173/code-royale/:

```powershell
.\scripts\frontend.cmd run dev -- --mode demo
```

**After a change in the API or in the pages, record it again.** The script needs a backend with an empty database. It
creates eight players who practise and battle, then a guest who plays the computer, and it saves the answers in
`recording.json`. That takes about ten minutes, and nothing else that is heavy should run next to it:

```powershell
node frontend/scripts/record-demo.mjs http://127.0.0.1:8080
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
[backend/src/main/resources/db/migration](../backend/src/main/resources/db/migration). Flyway runs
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
[backend/src/main/resources/questions](../backend/src/main/resources/questions). The backend copies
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
