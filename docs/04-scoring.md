# 4. Fair battle scoring

All scoring happens on the backend, from saved submissions. The browser never sends a
score, and any score field in a request is ignored.

## The formula (maximum 1000 points)

| Part | Points | Condition |
|---|---|---|
| Public tests | 160 × passed ÷ total | Always |
| Hidden tests | 640 × passed ÷ total | Always |
| Time bonus | 120 × time left ÷ battle time, minus 10 per earlier wrong submission, never below 0 | Only if **every** test passes |
| Efficiency bonus | 80, 50, 20 or 0 | Only if **every** test passes |

Each part is rounded down.

A **wrong submission** is code that the sandbox has checked and that did not pass every
test. Code that does not compile counts too, because **Run** finds such mistakes for free.
If the sandbox itself fails, the submission does not count.

### Why a fast wrong answer can never win

- A correct solution scores **at least 800**.
- A solution that fails even one test scores **at most 799**, because it gets no bonus.

So correctness decides first, always. Speed and efficiency only separate two correct
solutions.

### Why hidden tests are worth more

Public tests are visible, so someone could hard-code the answers. That earns at most 160
points.

### Efficiency bonus

Each question has our own solution, and the server has measured its time in the same sandbox.

| Your CPU time compared with our solution | Points |
|---|---|
| Up to 2 times | 80 |
| Up to 4 times | 50 |
| Up to 8 times | 20 |
| Slower | 0 |

There are bands, not exact milliseconds, because the same code never takes the same time
twice. In Phase 9 we ran 22 correct programs 16 times each in the real sandbox: our own
12 solutions and 10 slower ones. The same program took 206 ms once and 1,625 ms another
time, when the computer was busy. With the limits that we had planned first (1.5, 3 and
6 times, one measurement), our own solutions would have lost points in 15 of 100 battles.
So three things protect players from bad luck:

1. The time of our solution is the **middle of 5 measurements**.
2. If correct code from a battle looks slow, the server measures it up to **3 times**, and
   the fastest time counts.
3. The limits are wide. Together, this brought the unlucky cases below 1 in 100.

The price: both times include the start of Java, about 0.2 to 0.3 seconds. So only code
that is clearly slower loses points, for example code that compares every number with every
other one in a long list. If a time is missing, the player gets all 80 points. The time of
our solution is remembered when a battle begins, so it stays the same until the end.

### Difficulty

Both players in a 1v1 get the same question, so difficulty cannot change who wins. It
multiplies the XP reward: Easy × 1, Medium × 1.5, Hard × 2. In Battle Royale, where rounds
use different questions, it will also multiply the points.

## Examples (20-minute battle, 3 public and 7 hidden tests)

| Player | What happened | Correctness | Time | Efficiency | Total |
|---|---|---|---|---|---|
| Asha | All pass at 8:00, one wrong submission before | 800 | 72 − 10 = 62 | 80 | **942** |
| Ben | All pass at 9:00, slower code | 800 | 66 | 50 | **916** |
| Chen | Submits at 2:00, fails 2 hidden tests | 160 + 457 = 617 | 0 | 0 | **617** |

Chen was by far the fastest and still loses to both correct solutions.

## Deciding the winner

1. The higher score wins. Each player's best submission counts.
2. Equal scores, both correct: the solution received first wins.
3. Equal scores, not both correct: a draw.
4. Both score 0: a draw with no win reward.
5. Surrender: the opponent wins.

## Ending early: the clinch rule

A player who passes every test is finished. The opponent plays on only while they can
still win.

> The battle ends once the leader's score is at least the highest score the opponent
> could still reach.

The opponent's highest possible score is 800 + 80 + whatever time bonus is left for them.
It goes down with every second and with every wrong submission, so the server knows the
exact moment in advance. Both players see it: the battle clock runs to this moment instead
of the deadline.

- With the top efficiency band and no wrong submissions, the first correct solution ends
  the battle at once.
- In the example above, Asha has 942 at 8:00. Someone solving it one second later could
  still reach 951, so the battle continues. It is clinched just after 9:30.
- With less than 880 points, the leader can be overtaken until the deadline.
- If both players have solved the question or used all 20 submissions, the battle ends at
  once.

Everything that arrived before the end is always judged first, also if the sandbox needs a
moment longer.

## XP, rank and rating are separate

| | XP and rank | Arena rating |
|---|---|---|
| Shows | Learning and effort | Current battle strength |
| Goes down? | Never | Yes, after losses |
| Earned by | Battles, practice, daily streak, achievements | 1v1 battles only |
| Used for | Level, rank, coins, ranking of the month | Matchmaking, ranking by rating |

A weaker player who practises daily can still reach Legend.

The rating uses the Elo system known from chess. It starts at 1000 and never goes below 0.
One battle changes it by at most 32 points, and one player gains what the other one loses:

| Your rating | Opponent | Win | Draw | Loss |
|---|---|---|---|---|
| 1000 | 1000 | +16 | 0 | −16 |
| 1000 | 1200 | +24 | +8 | −8 |
| 1200 | 1000 | +8 | −8 | −24 |

**Only the first 3 battles within 24 hours against the same person count.** All others are
for fun: they change neither the rating nor the number of wins, and winning them brings no XP.
Otherwise two friends could trade wins all day. Only the daily bonus and achievements for
solving questions are still possible, because the player has really solved something.

### What brings XP

| Event | XP |
|---|---|
| Win | 100 × difficulty |
| Draw | 60 × difficulty |
| Loss, but solved correctly | 60 × difficulty |
| Loss, some tests passed | 25 × difficulty |
| Draw or loss without a single passed test | 0 |
| First solution of a question in practice or against the computer | 40 × difficulty |
| First solution of the day, in practice or in a battle | 10 × days in a row, at most 50 |
| Achievement | See below, each one once |

Results are rounded down, so a loss with some tests in a Medium battle is worth 37 XP.

**Every reward is given once.** Each one is a line in a ledger with its source: this battle, this
question, this day or this achievement. The database refuses a second line for the same source. The
line is saved together with the verdict or the result it belongs to, so there is never one without
the other.

A question that was solved in a battle before still brings its XP for practice, because the player
has to write it again without the clock.

**Battles against the computer count as practice.** They have the same points and the same winner rules, but
they change neither rating nor wins, and losing one costs nothing. A question pays once, whether it was solved in
practice or against the computer first.

### Levels and ranks

Level 2 begins at 100 XP, and every level needs 100 XP more than the one before: 100, 300, 600,
1,000, 1,500 and so on. There is no highest level. Levels come often, ranks are rare:

| Rank | Total XP |
|---|---|
| Rookie Coder | 0 |
| Apprentice | 1,000 |
| Hacker | 5,000 |
| Code Master | 15,000 |
| Legend | 40,000 |

XP never go down, so nobody ever loses a level or a rank.

### The daily streak

A day counts when the player sends code that passes all tests, in practice or in a battle. What
matters is when the code arrived, not when the sandbox had time to check it. Solving an old
question again counts too, as long as the code is not exactly the same as before.

- Days begin at midnight UTC for everybody, which is 5:30 in the morning in India. One rule for all
  is easier to trust than the clock of each browser, which a player could change. The website shows
  the time on the player's own clock.
- The streak ends when a whole day passes without a solution. The best one is kept.

### Coins and avatars

Every 10 XP bring one coin. Buying something never costs XP. Coins cannot be bought with money and
only change how a player looks, never the chances in a battle.

| Avatar | Coins |
|---|---|
| Bolt, Crown, Shield, Flame, Star, Gem | Free |
| Ghost | 25 |
| Rocket | 50 |
| Planet | 75 |
| Robot | 100 |
| Castle | 150 |
| Dragon | 250 |

### Achievements

| Achievement | Goal | XP |
|---|---|---|
| First light | Solve your first question | 25 |
| Warmed up | Solve 5 different questions | 50 |
| Problem solver | Solve 10 different questions | 150 |
| All-rounder | Solve questions from 5 different topics | 100 |
| No fear | Solve a hard question | 100 |
| Never give up | Solve a question after 5 or more wrong submissions for it | 75 |
| Good habit | Solve a question on 3 days in a row | 50 |
| One full week | Solve a question on 7 days in a row | 150 |
| Unstoppable | Solve a question on 30 days in a row | 500 |
| Into the arena | Finish a battle against another player | 25 |
| First victory | Win a battle against another player | 50 |
| Contender | Win 10 battles | 200 |
| Champion | Win 50 battles | 500 |
| Flawless | Beat another player by solving the question at the first try | 100 |
| Giant slayer | Beat somebody whose rating is at least 100 points higher | 150 |
| Rising star | Reach a rating of 1200 | 200 |

Half of them need no victory, because learning counts as much as winning. The server checks them
whenever a question is solved or a battle ends. Battles for fun and battles against the computer do not count as
battles or wins.

### Leaderboards

| Ranking | Points | Who is in it |
|---|---|---|
| This month | XP earned in the month (UTC). Everybody starts again at 0 | Whoever has earned XP |
| Rating | The arena rating | Whoever has finished a battle that counted |
| All time | All XP | Whoever has XP |

The best 50 are shown, and always your own place. Equal points share a place. Earlier months can still
be opened. The ranking of a month is calculated from the ledger each time, so it cannot disagree
with the XP.

## Protection against cheating

| Trick | Defence |
|---|---|
| Sending a made-up score | No score is accepted from the browser |
| Replaying the finish request | There is none. The server finishes battles itself |
| Sending more code after solving it, to improve the time | Whoever has solved the question is finished |
| Claiming a reward twice | Unique constraint on the reward ledger |
| Spending the same coins twice | The player's row is locked while buying, and a constraint forbids spending more than was earned |
| Moving the own clock to keep a streak | Only the clock of the server counts |
| Solving the same question again and again | It brings XP once. Later it only counts for the day |
| Beating the computer again and again | It brings XP once per question, like practice, and never rating |
| Reading the opponent's code early | A replay exists only after the result is saved |
| Two friends trading wins | Rewards only for the first 3 battles within 24 hours against the same person |
| Hard-coding public answers | Hidden tests carry 80% of the correctness points |
| Printing hidden inputs | After **Submit**, nothing that the program printed or returned is shown |
| Faking the result inside the program | The backend compares the answers itself, and the sandbox does not know the right ones |
| Copying a solution | Similar code is flagged for an admin, never punished automatically |

**Not solved:** someone can create several accounts and let them lose. And the platform
cannot stop anyone from using another device or outside help during a battle. Similarity checks
and unusual-speed flags (planned for later) make it visible, not impossible.
