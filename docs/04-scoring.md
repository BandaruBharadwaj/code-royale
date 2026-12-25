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

### Why a fast wrong answer can never win

- A correct solution scores **at least 800**.
- A solution that fails even one test scores **at most 799**, because it gets no bonus.

So correctness decides first, always. Speed and efficiency only separate two correct
solutions.

### Why hidden tests are worth more

Public tests are visible, so someone could hard-code the answers. That earns at most 160
points.

### Efficiency bonus

Each question has a reference solution with a measured time.

| Your CPU time compared with the reference | Points |
|---|---|
| Up to 1.5 times | 80 |
| Up to 3 times | 50 |
| Up to 6 times | 20 |
| Slower | 0 |

Both times cover the whole program, including about 0.1 seconds for the start of Java.

There are bands, not exact milliseconds, because the same code can take 40 ms and then
55 ms on the same server. Nobody should lose a battle to noise. The reference time will be
measured on the same sandbox, and the bands will be tuned in Phase 9 with real numbers.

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

- With the top efficiency band and no wrong submissions, the first correct solution ends
  the battle at once.
- In the example above, Asha has 942 at 8:00. Someone solving it one second later could
  still reach 951, so the battle continues. It is clinched just after 9:30.

The opponent's submissions that arrived earlier are always judged first.

## XP, rank and rating are separate

| | XP and rank | Arena rating |
|---|---|---|
| Shows | Learning and effort | Current battle strength |
| Goes down? | Never | Yes, after losses |
| Earned by | Battles, practice, missions, streaks | 1v1 battles only |
| Used for | Rank title, level, unlocks | Matchmaking, seasonal leaderboard |

A weaker player who practises daily can still reach Legend. The rating uses the Elo
system known from chess and starts at 1000.

### Starting reward table (to be balanced in Phase 10)

| Event | XP |
|---|---|
| Win | 100 × difficulty |
| Draw | 60 × difficulty |
| Loss, but solved correctly | 60 × difficulty |
| Loss, some tests passed | 25 × difficulty |
| No judged submission | 0 |
| First solve of a practice question | 40 × difficulty |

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
| Claiming a reward twice | Unique constraint on the reward ledger |
| Two friends trading wins | Full rewards for the first 3 battles a day against the same person, then none |
| Hard-coding public answers | Hidden tests carry 80% of the correctness points |
| Printing hidden inputs | After **Submit**, nothing that the program printed or returned is shown |
| Faking the result inside the program | The backend compares the answers itself, and the sandbox does not know the right ones |
| Copying a solution | Similar code is flagged for an admin, never punished automatically |

**Not solved:** the platform cannot stop someone from using another device or outside help
during a battle. Similarity checks and unusual-speed flags make it visible, not impossible.
