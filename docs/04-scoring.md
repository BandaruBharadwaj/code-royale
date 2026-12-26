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
| Earned by | Battles, practice, missions, streaks | 1v1 battles only |
| Used for | Rank title, level, unlocks | Matchmaking, seasonal leaderboard |

A weaker player who practises daily can still reach Legend.

The rating uses the Elo system known from chess. It starts at 1000 and never goes below 0.
One battle changes it by at most 32 points, and one player gains what the other one loses:

| Your rating | Opponent | Win | Draw | Loss |
|---|---|---|---|---|
| 1000 | 1000 | +16 | 0 | −16 |
| 1000 | 1200 | +24 | +8 | −8 |
| 1200 | 1000 | +8 | −8 | −24 |

**Only the first 3 battles within 24 hours against the same person count.** All others are
for fun: they change neither rating nor XP nor the number of wins. Otherwise two friends
could trade wins all day.

### Starting reward table

The rewards for battles work since Phase 9. Practice and the ranks follow in Phase 10,
which may also balance the numbers.

| Event | XP |
|---|---|
| Win | 100 × difficulty |
| Draw | 60 × difficulty |
| Loss, but solved correctly | 60 × difficulty |
| Loss, some tests passed | 25 × difficulty |
| Draw or loss without a single passed test | 0 |
| First solve of a practice question | 40 × difficulty |

Results are rounded down, so a loss with some tests in a Medium battle is worth 37 XP.

| Rank | Total XP |
|---|---|
| Rookie Coder | 0 |
| Apprentice | 1,000 |
| Hacker | 5,000 |
| Code Master | 15,000 |
| Legend | 40,000 |

## Protection against cheating

| Trick | Defence |
|---|---|
| Sending a made-up score | No score is accepted from the browser |
| Replaying the finish request | There is none. The server finishes battles itself |
| Sending more code after solving it, to improve the time | Whoever has solved the question is finished |
| Claiming a reward twice | Unique constraint on the reward ledger |
| Two friends trading wins | Rewards only for the first 3 battles within 24 hours against the same person |
| Hard-coding public answers | Hidden tests carry 80% of the correctness points |
| Printing hidden inputs | After **Submit**, nothing that the program printed or returned is shown |
| Faking the result inside the program | The backend compares the answers itself, and the sandbox does not know the right ones |
| Copying a solution | Similar code is flagged for an admin, never punished automatically |

**Not solved:** someone can create several accounts and let them lose. And the platform
cannot stop anyone from using another device or outside help during a battle. Similarity checks
and unusual-speed flags (planned for later) make it visible, not impossible.
