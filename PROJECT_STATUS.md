# Project status

**Current phase:** 11 is finished. From Phase 14, the recorded demo is online:
https://bandarubharadwaj.github.io/code-royale/
**Last updated:** 28 December 2026

| Phase | Status |
|---|---|
| 1. Requirements, architecture, database, UI concept, roadmap | Done, 25 December 2026 |
| 2. Project setup and Judge0 trial | Done, 25 December 2026 |
| 3. PostgreSQL, entities, migrations | Done, 25 December 2026 |
| 4. Authentication and profiles | Done, 25 December 2026 |
| 5. Question bank and editor | Done, 25 December 2026 |
| 6. Judge0 evaluation | Done, 25 December 2026 |
| 7. Matchmaking and lobby | Done, 26 December 2026 |
| 8. Live 1v1 battles | Done, 26 December 2026 |
| 9. Scoring and results (**MVP complete**) | Done, 26 December 2026 |
| 10. XP, ranks, achievements, leaderboards | Done, 26 December 2026 |
| 11. Guests, computer opponent, replays, tests on GitHub | **Done, 28 December 2026** |
| 12. Learning missions and other modes | Not started |
| 13. Hints and explanations | Not started |
| 14. Security review and deployment | Started: the recorded demo is online |

**About the history:** each phase was first saved in one or two large commits. They were divided by topic afterwards, so
that they are easier to read. Every part has the date on which its phase was finished, not the date on which that part
was written. Only the end of each phase was tested as a whole. The tags `phase-01` to `phase-11` mark these states.

## The recorded demo

A public server for the sandbox costs money every month. The demo shows the game without one: the real website, with a
recording in place of the server. [Running the project](docs/07-running.md#the-demo-on-github-pages) explains how it
works.

| Part | State |
|---|---|
| **One click** plays a real battle against the computer in about 40 seconds, up to the result and the replay | Done, tested |
| **All pages for players** with recorded data of eight players and a guest | Done, tested |
| **A script records everything again** through the public API of a running server | Done, tested |
| **GitHub publishes the demo** after every push, as soon as all tests have passed | Done, tested |

### Tested

- **In a real browser,** the finished demo: the whole battle and all pages in windows 320, 375 and 1366 pixels wide.
  Nothing is wider than the window, there are no errors, and no request goes to another server.
- **With an editor that never arrives:** the browser held back its files, without an error. The battle still plays to
  the end.
- Website: 50 new automated tests, 271 in total. One of them compares the clock of the page with the recording ten times
  per second of the battle. Others check that the recording contains no tokens, email addresses or hidden tests, and that
  every page has its data.
- **Do the tests notice mistakes?** 30 faults were built into copies of the code, and all of them are found.

### Found and fixed while testing

- **In the real website too:** the simple editor appeared only after an error. In 2 of about 35 visits to the published
  demo, the full editor never arrived, but no error came either, so the page said "Loading the editor…" for ever. In a
  real battle, a player would have had no editor at all. Now everybody gets the simple one after 10 seconds. Why these
  downloads stopped is not known: many test browsers were open at that time.
- **In the real website too:** the card of the opponent flies in from the right. On a phone, this made the page wider
  than the screen for half a second.
- The code editor reported an error, because the demo used it before all its parts were loaded. The tests replace the
  editor, so only the real browser showed this.
- Two new tests failed on a busy computer. One expected the countdown of five seconds to be still there, and one went
  back to the arena before the battle was visible.

### Known limits

- Visitors only watch. Their own code cannot run without the sandbox, and every button that needs a server says so.
- After a change in the API, the recording must be made again by hand. Tests fail if a page is missing in it, but they
  cannot know whether an old answer would look different today.
- GitHub Pages answers deep links such as `/arena` with status 404 and still shows the right page. Only search engines
  notice that.

## Phase 11

The game needed two people at the same time, so a visitor could not try it alone. Now one click is enough.

| Part | State |
|---|---|
| **Play now:** one click on the start page leads into a battle, without an account | Done, tested |
| **Guests** can do everything that players can, and keep all of it when they sign up later | Done, tested |
| **The computer as an opponent** on all three difficulties, with real programs in the real sandbox | Done, tested |
| **Replays:** both codes, every submission and the points over time | Done, tested |
| **Your last battles** in the arena, with rating change and a link to the replay | Done, tested |
| **Automated tests on GitHub** for every push | Done, tested |

### Tested

- **Real battles against the computer** on the real server with the real sandbox: a script played all three
  difficulties with a win, a defeat, a surrender and a late win, and compared points, XP, list and replay. One battle
  ran in untouched real time for almost 8 minutes, and the computer moved exactly when it should. All 24 programs of the
  computer went through the sandbox: every first try failed, every solution passed.
- **Against the running server as a dishonest player:** 73 checks. Replays of strangers and of running battles, a
  guest who wants to become an admin, 30 new battles or 10 sign-ups of one guest in the same moment, signing in as
  the computer, and 110 guests from one address. Nobody got anything they should not have. The attacks of Phase 10
  still fail too.
- **In a real browser:** from the first click on **Play now** through battle, result and replay to the new account, also
  with the keyboard only. Windows 320, 375, 768, 1000, 1100 and 1366 pixels wide.
- **Updating:** the new version updated a copy of the real development database, which was in the state of Phase 10. The
  account and its battles kept everything, and a guest could play on it at once.
- Backend: 976 automated tests. Website: 221 automated tests and the code check (oxlint).
- **On GitHub:** the first run failed, because an older test did not know the new field `guest` in the profile. Now
  everything passes there, in about 7 minutes. 10 tests with hostile programs need the sandbox, so they are skipped on
  GitHub and run only on the development computer.
- **Do the tests notice mistakes?** 24 faults were built into copies of the backend and 26 into copies of the
  website. The tests first missed 5 of them. Those tests were improved, and now all 50 are found.

### Found and fixed while testing

- **A new page opened at the scroll position of the old one**, so it could begin somewhere in the middle. This was wrong
  since Phase 4. Every page now starts at its top, and going back returns to the old place.
- One of the tests for live connections gave the computer only one second of real time, so it failed when the computer
  was busy. It now stops the clock.
- On phones 320 pixels wide, the start page could be moved 2 pixels to the side.
- In a replay, `>=` looked like one special sign, because the font joins the two.
- The computer was shown with a rating of 1000, although it has none.
- Three achievements said "a battle", but battles against the computer do not count for them. They now say "against
  another player".
- After 60 seconds of searching, the page suggested something else. For somebody alone on the server, that is far too
  long. Now it takes 20 seconds, and the computer is the first suggestion.

### Known limits

- **A guest exists in one browser only.** Whoever deletes the cookies or logs out loses the progress. The page
  warns before logging out.
- **Guest accounts are never deleted automatically**, and guests with enough points appear in the leaderboards.
- **At most 100 new accounts and guests per hour from one address.** A whole class behind one address could reach
  this limit.
- The computer knows only the first 12 questions. New ones need two programs of its own. Until then, battles
  against the computer leave them out.
- After a battle, both players can read each other's code. A question that one of them has solved is then no
  longer a secret for the other one.
- The tests with hostile programs need the sandbox and do not run on GitHub.

### To handle later

- **Phase 14:** delete guests who have not played for a long time, and read the real address behind a proxy, because the
  limit for new accounts depends on it.

## Phase 10

| Part | State |
|---|---|
| **XP for practice**, once for every question, also for those that were solved before this phase | Done, tested |
| **Levels and five ranks**, from Rookie Coder to Legend | Done, tested |
| **Daily streak** with a bonus that grows up to the fifth day | Done, tested |
| **16 achievements**, for learning as well as for winning | Done, tested |
| **Coins and six more avatars** that can be bought with them | Done, tested |
| **Three leaderboards:** this month and earlier months, rating, all time | Done, tested |
| **Notifications** for rewards and rematches, live in every tab and saved for later | Done, tested |

**Repeating an event never pays twice.** That was the goal of this phase. The rules are in
[docs/04-scoring.md](docs/04-scoring.md).

### Tested

- **Real practice and real battles** against the real server and the real sandbox: a script solved 12
  questions and played 4 battles. It has its own copy of all reward rules, written from the document and not
  from the code. After every step it compared XP, level, rank, streak, coins, achievements and notifications.
  All 128 comparisons were right.
- **Against the running server as a dishonest player:** 56 checks. Many solutions, purchases and rematches
  in the same moment, forged XP and coins, 12 invented requests for rewards, somebody else's notifications, and
  impossible months. Nobody got anything twice, and nobody got anything they had not earned.
- **In a real browser:** three practice questions, a new rank, a battle against a scripted opponent, their
  offer for a rematch, the leaderboards of the month and by rating, and an avatar that was bought and worn.
  Windows 320, 375, 768, 1000 and 1366 pixels wide.
- **How fast are the leaderboards?** With 20,000 players and 800,000 rewards in the database, 220,000 of them
  in this month, the slowest ranking needs 0.11 seconds and the others 0.03. They are calculated anew for
  every visitor, so they are never out of date.
- **Updating:** the new version updated a copy of the real development database, which was still in the state
  of Phase 7. The practice, the battles and the attacks above then ran on this copy. An automated test
  updates a database from Phase 9 with solved practice questions and checks that their XP are right.
- Backend: 915 automated tests. Website: 186 automated tests and the code check (oxlint).
- **Do the tests notice mistakes?** 45 faults were built into copies of the backend and 27 into copies of
  the website. The tests found all but one: nothing checked that the second player of a battle can also
  earn "Giant slayer". Now a test does.

### Found and fixed while testing

- **On phones, the list of notifications was cut off** on the left side, and the menu at the top needed three
  lines without showing your name completely. Both are now made for small windows.
- After saving the profile, reloading the page opened the form again.
- After buying an avatar, keyboard users lost their place on the page.
- Whoever had to sign in first lost the choice in the address, for example the ranking by rating.
- The offer of a rematch had the gold edge that belongs to rewards.
- The start page still announced the leaderboards.
- When the computer was very busy, a few backend tests failed sometimes, for example the one with 20 players who
  click on everything at once. The server gives up after 5 seconds without a free connection to the database. A
  recording of all connections showed that they were slow and never blocked each other. So the tests are now
  more patient, and their simple sandbox counts computing time like the real one. The server did not change.

### Known limits

- **Days and months end at midnight in UTC** for everybody. In India that is 5:30 in the morning. The website
  shows the time on your own clock.
- **A streak cannot be repaired.** One missed day ends it.
- Somebody with several accounts can still collect XP by losing against themselves. Three battles a day count
  for each pair.
- Notifications are deleted after 30 days, and the list shows the newest 30.
- One player can have 10 live connections. In an 11th tab, everything works, but news appear only after
  a reload.

### To handle later

- **Phase 12:** missions bring XP through `RewardService` with a source of their own, so that the database
  refuses the same mission twice.
- **Phase 14:** measure the leaderboards again on the real server.

## Phase 9

| Part | State |
|---|---|
| **Points** out of 1,000 for correctness, time and efficiency, calculated only on the server | Done, tested |
| **The winner**, also when both have the same points, after a surrender or without a solution | Done, tested |
| **Early end:** the battle ends as soon as nobody can overtake the leader any more | Done, tested |
| **Rating** (Elo) and wins, losses and draws, from the first three battles a day against the same person | Done, tested |
| **XP** for battles, the part of Phase 10 that belongs to the MVP | Done, tested |
| **The result page** with points side by side, XP, rating and **Rematch** | Done, tested |
| Rating, wins, losses, draws and XP in the arena and in the profile | Done, tested |

**With this phase, the MVP is complete.** The rules with examples are in [docs/04-scoring.md](docs/04-scoring.md).

### Tested

- **The rules in the scoring document pass as automated tests**, the goal of this phase. Each rule about
  points, winner, rating and XP has at least one, and so has every example of the document.
- **Real battles** against the real server and the real sandbox: a script played 12 battles on all three
  difficulties and calculated points, XP and rating a second time by itself. Every number was the same.
- **In a real browser:** four battles in a row against a scripted opponent, with a win by better code, a win
  because the opponent could not catch up, a defeat, a mistake before the solution, and a fourth battle that
  did not count. **Rematch** was pressed first by one player and then by the other. In a fifth battle, the
  clock ran to the early end. The battle stopped at exactly that moment, and the winner was decided 0.01
  seconds later. Windows 375, 1100, 1211 and 1366 pixels wide.
- **Against the running server as a dishonest player:** 43 checks. Forged points in a request, 30 solutions
  in the same moment, 20 surrenders while code is checked, 30 rematches at once, and strangers who want the
  result. Every battle had exactly one result, and nobody was rewarded twice.
- **How fair are the points for efficiency?** 22 programs were measured 16 times each in the real sandbox
  before the limits were chosen.
- **Updating:** the new version updated a copy of the real development database, which was still in the state
  of Phase 7. The account and its battles kept everything. A battle from the time before there were points can
  be opened, and even a rematch works.
- Backend: 772 automated tests. Website: 152 automated tests and the code check (oxlint).
- **Do the tests notice mistakes?** 78 faults were built into copies of the backend and 34 into copies of
  the website. The tests found all 112.

### Found and fixed while testing

- **The planned rule for efficiency was unfair.** The same program can need several times as long as a moment
  before. With one measurement, our own best solutions would have lost points in about 15 of 100 battles.
  Now the reference is the middle of five measurements, slow code gets up to three tries, and the limits are
  wider. That leaves under 1 of 100.
- **A verdict could arrive after the battle was over and change finished code** (since Phase 8). Finished
  code now never changes again.
- A new measurement of our own solution could move the points of a battle that was already running. Each
  battle now keeps the time it started with.
- The battle could have ended early although older code of the leader was still waiting for its check.
- After solving the question, the page still said that Ctrl+Enter submits.

### Known limits

- **Only clearly slower code loses points for efficiency.** Starting Java takes most of the measured time,
  so small differences cannot be seen.
- **After the update, all questions are measured again** when the backend starts. That takes a few minutes.
  Until then, correct code gets all points for efficiency.
- Somebody with several accounts can still win against themselves. Three battles a day count for each pair.
- Battles from Phase 8 have no result. The page says so.

### To handle later

- **Phase 14:** look for pairs of accounts that only play against each other.

## Phase 8

| Part | State |
|---|---|
| **The battle page:** question, editor, clock, progress of both players and a feed | Done, tested |
| **Run** is private, **Submit** counts. The opponent sees at once how many tests passed | Done, tested |
| The battle ends at the deadline, after a surrender, or when both have solved it | Done, tested |
| Live connection (WebSocket) with sign-in. Everybody gets only what they may know | Done, tested |
| Lost connection, reload, restart of the backend: the battle continues where it was | Done, tested |
| Sandbox failure: code waits and is tried again. Without a sandbox, the battle does not count | Done, tested |
| Code from battles is checked before practice code | Done, tested |

**Scores and the winner are not part of this phase.** At the end, the page shows how many tests each player
passed and says that points follow. Only after a surrender the winner is already clear.

### Tested

- **Two browsers finish a battle, including a dropped connection**, the goal of this phase. In a real
  browser with two players, the real sandbox and the real server:
  - From **Find a match** to the end, with wrong code, code that does not compile, and correct code. One
    battle ended because of the time and one by a surrender. A script also played one against the same
    server until both had solved it.
  - The backend was stopped in the middle of a battle and started again 43 seconds later. Both players
    were told, kept their code, and carried on without a reload.
  - Sign-ins that last only 40 seconds: the live connection was renewed, and the player noticed nothing.
  - Windows 375, 1100, 1211, 1280 and 1366 pixels wide.
- **Against the running server as a dishonest player:** 42 checks. Strangers cannot see, run, submit or
  listen. 30 submissions in the same moment: exactly one counts. Two surrenders in the same moment: only
  one counts.
- **Sandbox switched off during a battle:** the code waited, better code could be sent meanwhile, and both
  verdicts were there 3.4 seconds after the sandbox came back. Without a sandbox, the battle did not count.
- **Speed:** the opponent heard of a submission after about 0.14 seconds, and of the verdict after about
  0.9 seconds.
- Backend: 630 automated tests. Website: 126 automated tests and the code check (oxlint).
- **Do the tests notice mistakes?** 36 faults were built into copies of the backend and 44 into copies of
  the website. The tests first missed 5 of them. Those tests were improved, and now all 80 are found.

### Found and fixed while testing

- **Code could arrive a moment too late and still count.** The server looked at the clock twice during one
  request, and the time could run out in between. Now one look decides everything.
- The website gave up sending code after 30 seconds without a server. A restart took 43 seconds. It now
  tries for 2 minutes and then lets the player decide.
- After leaving the battle page, the live connection stayed open. It is now closed at once.
- A player could not submit while **Run** was still working. Now **Submit** never waits for it.
- In small windows, only two lines of the editor were left. The page now makes room for it.

### Known limits

- **Live connections are kept in the memory of one server.** That is right for this project. With several
  servers, the messages would have to go through Redis.
- **After a server restart,** the browser needs up to a few seconds to connect again. It asks for the state
  of the battle every second meanwhile.
- While the sandbox is off, the backend writes one line into its log every 3 seconds for each waiting
  submission.
- Code is kept only in the browser in which it was written. Changing the computer during a battle means
  starting with an empty editor.
- Two windows of the same player show the same battle, but each has its own editor.

### To handle later

- **Phase 14:** the web server in front of the backend must pass on `/ws` and keep such connections open.
  Limit how many connections without a sign-in one address can open.

## Phase 7

| Part | State |
|---|---|
| **Challenge a friend:** a lobby with a link. Friends without an account sign up on the way | Done, tested |
| **Find a match:** a line for random opponents with a similar rating, in Redis | Done, tested |
| Ready check and countdown, the same for both players | Done, tested |
| The server chooses a question that neither player knows, and keeps it secret | Done, tested |
| Nobody is ever in two battles, checked twice: by Redis and by PostgreSQL | Done, tested |
| Website pages for searching and for the lobby, also after a reload | Done, tested |

### Tested

- **Many players at the same moment**, the goal of this phase:
  - 60 players join at once, again and again: always 30 battles, and nobody is in two.
  - 11 friends open one link at once: exactly one gets in. One player joins 10 lobbies at once: only one
    lets them in.
  - 1,500 random clicks by 20 players at once, while time runs out for some of them: no contradiction in
    the database, and no error of the server.
  - Against the running server: 100 players at once became 50 battles.
- Backend: 538 automated tests. Website: 97 automated tests and the code check (oxlint).
- **Do the tests notice mistakes?** 38 faults were built into copies of the backend and 24 into copies of
  the website. The tests first missed 2 of them. Those tests were improved, and now all 62 are found.
- **Failures:** with Redis stopped, random matches explain the problem and friends can still play. After
  Redis came back, even empty, the search worked again without a restart of the backend.
- **Updating from Phase 6:** a database made by the Phase 6 version kept its accounts.
- In a real browser with two players: the whole way from the link to the countdown with a friend who first
  had to sign up, a random match, an opponent who does not react, a reload while searching, and
  windows 375, 900 and 1366 pixels wide.

### Found and fixed while testing

- Every search failed on the real server, although all tests passed. The tests use their own clock, and
  the real one had an error. The real clock now has a test too.
- The number 1 was accepted as the difficulty "MEDIUM". Numbers are now refused.
- One sandbox test failed whenever this computer was overloaded: a program that fills the memory needs 0.4
  seconds normally, but then more than the allowed second. The test now gives it 5 seconds.

### Known limits

- **Speed:** while searching, the website asks the server once a second. On this computer, an answer takes
  about 10 milliseconds. When 100 players click **Find a match** in the same moment, it takes about 2
  seconds.
- **Someone who declines again and again** has no disadvantage yet.
- A player who closes the browser while searching can still be found for up to 10 seconds. The opponent
  then waits 15 seconds and goes back to the line without losing time.
- If Redis hangs instead of stopping, opening a lobby takes 2 seconds longer.

### To handle later

- **Phase 14:** measure the speed on the real server, also while it is busy. On an overloaded computer, a
  program can need more than twice its normal time, and a good solution could then hit the time limit.
  Consider a pause after declining several matches.

## Phase 6

| Part | State |
|---|---|
| **Run:** tries code with the public tests and shows answers, printed text and errors | Done, tested |
| **Submit:** checks code with all tests and saves the verdict | Done, tested |
| Own runner inside the sandbox, which calls the player's method once per test | Done, tested |
| Waiting line and limits, so that nobody can keep the sandbox busy alone | Done, tested |
| Admin page runs our solution. Publishing is possible only after it has passed | Done, tested |
| The start script also starts the sandbox | Done, tested |

### Tested

- **In the real sandbox:** all 12 of our solutions were accepted, and all 28 typical wrong ones were
  refused. Correct, wrong, slow, crashing, memory-hungry and non-compiling code each got the right
  verdict.
- Backend: 442 automated tests. 10 of them send honest and hostile programs to the real sandbox.
- Website: 68 automated tests and the code check (oxlint).
- **Do the tests notice mistakes?** 18 faults were built into copies of the backend and 16 into copies
  of the website. The tests first missed 3 of them. Those tests were improved, and now all 34 are
  found.
- **Against the running server:** 28 checks as a dishonest player. The programs tried to print, throw,
  save and fake their way to the hidden tests, to spy on a program that ran at the same moment, to use
  the network, and to start thousands of processes. No hidden test came out, and the next program ran
  normally each time.
- **Failures:** with the sandbox stopped, Run explains the problem and Submit does not count. After the
  sandbox came back, both worked again without a restart of the backend.
- **Updating from Phase 5:** a database made by the Phase 5 version kept its accounts and passwords.
- In a real browser: Run, Submit, `Ctrl+Enter`, a crash, a compiler message, an accepted solution,
  the admin check with a wrong answer in it, and windows 375, 900 and 1366 pixels wide.

### Found and fixed while testing

- Judge0's sandbox shared two folders between programs. A program could have left hidden tests there
  for a later one. Both folders are now removed.
- A submission could be judged twice if it arrived in the moment when the sandbox became ready. Then
  a good verdict was replaced by "sandbox failed".

### Known limits

- **Speed:** on this computer, Run takes about 0.8 seconds and Submit about 1 second. In the first
  trial it was 2 to 4 seconds. When many players check code at once, they wait in a line: two programs
  run at the same time.
- **Someone with many accounts** could keep the sandbox busy, because the limits count per account.
- **Hidden tests can be guessed bit by bit.** A program can fail on purpose when an input starts with
  "a", and learn one fact per submission. Every platform of this kind has this gap.
- The website shows only the last result. There is no list of earlier submissions yet.
- The time of a single test is measured inside the program and could be faked. It is only shown to the
  player and must never decide a score.

## Phase 5

| Part | State |
|---|---|
| 12 questions of our own: 4 easy, 5 medium, 3 hard. Each has 3 public and 7 hidden tests | Done, tested |
| Practice list with filters, and a page to solve a question | Done, tested |
| Code editor (Monaco). Unfinished code is kept in the browser, separately for each player | Done, tested |
| Admin pages to write, change, publish and archive questions | Done, tested |

### Tested

- Backend: 325 automated tests.
  - Our 12 solutions really run and pass all tests. 28 typical wrong solutions really run too,
    and hidden tests catch every one of them.
  - The right answers were calculated twice, by a slow and simple JavaScript program and by our
    Java solution. Both agree.
  - One test opens every address of the API as a player and searches the answers for hidden
    tests, our solutions and drafts. It will also check addresses that are added later.
  - 44 kinds of mistakes in a question, each reported at the right field.
- Website: 57 automated tests and the code check (oxlint).
- **Do the tests notice mistakes?** 17 faults were built into copies of the backend. The tests
  found all of them. Of 15 faults in copies of the website they first found 14. The missing
  check was added, and now they find all 15.
- Against the running server: 36 checks as a dishonest player, with odd addresses, forged
  headers, 12 equal questions at once, and editing and publishing at the same moment. No attack
  succeeded and no hidden value came out.
- In a real browser: writing code with suggestions, search and keyboard only, a reload, starting
  over, creating and publishing a question, and windows 375, 900 and 1366 pixels wide. The
  finished build works too and loads nothing from other companies' servers.

### Known limits

- Unfinished code stays in one browser. It does not follow the player to another device.
- If two admins change the same question at the same time, the last one to save wins.
- `npm audit` reports one weakness in the library DOMPurify, which came with the editor. It
  concerns an option that the editor does not use. Update `monaco-editor` when a fixed version
  appears.

## Phase 4

| Part | State |
|---|---|
| Sign up, log in, stay signed in, log out | Done, tested |
| Roles PLAYER and ADMIN, admin area closed for players | Done, tested |
| Own profile with display name, bio and one of 6 avatars | Done, tested |
| Public profile of other players, without their email | Done, tested |
| Limits against password guessing | Done, tested |
| Website pages for all of this, also for phones and keyboard only | Done, tested |

### Tested

- Backend: 154 automated tests. New ones cover forged, changed and expired tokens, 10 wrong
  passwords, 4 sign-ups with one name at the same moment, blocked accounts, and that neither
  passwords nor email addresses reach the log.
- Website: 42 automated tests and the code check (oxlint).
- **Do the tests notice mistakes?** 12 faults were built into a copy of the backend and 7 into a
  copy of the website. The tests found all of them.
- Against the running server: about 50 checks, such as odd addresses, broken input, 20 guesses
  at once and a comparison of answer times for known and unknown emails. No attack succeeded.
- In a real browser: the whole path from signing up to logging out, a reload, a wrong password,
  the renewal of an expired token, and a screen 360 pixels wide.

### Known limits

- **No email check and no password reset yet.** Nobody proves that an email is theirs, and a
  forgotten password can only be changed in the database. Both need a service that sends
  email. Decide before the public launch, at the latest in Phase 14.
- Signing up reveals whether an email already has an account.
- After blocking an account or changing its role, it takes up to 15 minutes until it counts.
- Logging out in one tab leaves other open tabs usable for up to 15 minutes.
- The limits count per internet address. For Phase 14: read the real address behind a proxy,
  limit successful logins and the request size, and switch off the Swagger page.

## Phase 3

| Part | State |
|---|---|
| Backend connected to PostgreSQL, started by one script | Done, tested |
| 4 migrations that create 11 tables and the roles PLAYER and ADMIN | Done, tested |
| 11 matching Java entities | Done, tested |
| Rules inside the database, for example one result per battle | Done, tested |

### Tested

- Backend: 66 automated tests, against a new and empty PostgreSQL 18 each time.
  - 35 attempts to store bad data, such as a second result or a winner who did not play.
    PostgreSQL refuses every one.
  - 8 requests that decide the same battle at the same moment. Exactly one succeeds.
  - Every kind of object is saved, read back and compared.
  - Java and the database know the same status values.
- Website: unchanged. 15 automated tests and the code check (oxlint) pass.
- By hand: first start on an empty database, a second start without repeating the migrations,
  the messages when Docker or `infra/.env` is missing, and losing and regaining the database
  while the server runs.

### Not part of this phase

There are no new API endpoints. Nothing writes to the tables yet except the migrations.

## Phase 2: what Judge0 did with 11 test programs

| Program | Result |
|---|---|
| Correct, using Java 21 features | Accepted, right output |
| Wrong answer | Accepted, output returned as printed. Comparing it is our backend's job |
| Letters outside English | Returned unchanged |
| Does not compile | Compilation Error with the compiler's message |
| Crashes | Runtime Error with the exception |
| Endless loop | Stopped after 3 seconds of CPU time |
| Uses too much memory | Stopped at the 256 MB limit |
| Connects to the internet | Blocked |
| Reads our passwords or Judge0's files | Nothing visible |
| Starts 5,000 threads | Stopped below 100 |

## Decided

- Spring Boot 4.2.x instead of 3.x, because free support for 3.5 ended on 30 June 2026.
- The project is called Code Royale (first named Interview Battle Arena). Other projects use
  this name too, so check it again before a public launch.
- The Phase 1 design, including the scoring formula, the clinch rule, and friend challenges
  before random matchmaking.
- The project folder should not lie in a folder that is synchronised to a cloud, because the tools write thousands of
  small files.
- Student code runs on Java 21, the same version as the backend.

## Found out about Judge0

- **It runs on WSL 2 with two settings changed.** By default its sandbox needs a Linux feature
  that WSL 2 no longer has (cgroup v1, Judge0 issue 603).
  `ENABLE_PER_PROCESS_AND_THREAD_TIME_LIMIT` and `..._MEMORY_LIMIT` switch that off.
- **The official image contains only Java 13.** Our own image adds Java 21.
- **It needs about 15 GB of disk space** and a few hundred MB of memory while idle.
- **Its answers are cached for a second.** Asking through `/submissions/batch` avoids that. Together
  with a prepared archive of Java's own classes, a check takes about 1 second instead of 2 to 4.
- **It keeps every program for ever.** Our backend deletes each one after reading the result, so no
  hidden test stays there.
- **It needs to know how long a request is.** Otherwise it reads the program as empty.
- **Text format:** always use `base64_encoded=true`. Otherwise it fails on letters like é.
- **CPU limit:** it covers the player's own program. A second program started by it is stopped only by
  the clock limit, after at most 20 seconds.
- **Memory limit:** 256 MB is set for Java itself. A second program started by a player is held back
  only by the 2 GB limit of the whole container. Trying to start 2,000 of them did not harm the next
  program.
