# 2. Database design

PostgreSQL, with every change made through a **Flyway** migration. A migration is a
numbered SQL file that Flyway runs once, so every computer ends up with the same tables.

The design is shown as two diagrams because one would be unreadable.

## Diagram A: accounts, questions and battles

These tables exist since Phase 3. `REFRESH_TOKENS` followed in Phase 4 together with the login.
`expires_at` and `active` followed in Phase 7, and `kind` in Phase 11.

```mermaid
erDiagram
    USERS ||--o{ USER_ROLES : has
    ROLES ||--o{ USER_ROLES : "given to"
    USERS ||--|| USER_PROFILES : has
    USERS ||--o{ REFRESH_TOKENS : owns
    CODING_QUESTIONS ||--|{ TEST_CASES : "checked by"
    CODING_QUESTIONS ||--o{ BATTLES : "used in"
    BATTLES ||--|{ BATTLE_PARTICIPANTS : includes
    USERS ||--o{ BATTLE_PARTICIPANTS : "plays as"
    BATTLES ||--o| BATTLE_RESULTS : "ends with"
    USERS ||--o{ SUBMISSIONS : sends
    CODING_QUESTIONS ||--o{ SUBMISSIONS : answers
    BATTLE_PARTICIPANTS |o--o{ SUBMISSIONS : "in battle"
    SUBMISSIONS ||--o{ SUBMISSION_RESULTS : "judged as"
    TEST_CASES ||--o{ SUBMISSION_RESULTS : produces

    USERS {
        bigint id PK
        varchar email UK
        varchar username UK
        varchar password_hash
        varchar kind
        varchar status
        timestamptz created_at
    }
    ROLES {
        bigint id PK
        varchar name UK
    }
    USER_ROLES {
        bigint user_id PK, FK
        bigint role_id PK, FK
    }
    USER_PROFILES {
        bigint user_id PK, FK
        varchar display_name
        varchar avatar_key
        varchar bio
    }
    REFRESH_TOKENS {
        bigint id PK
        bigint user_id FK
        varchar token_hash UK
        timestamptz created_at
        timestamptz expires_at
        timestamptz revoked_at
    }
    CODING_QUESTIONS {
        bigint id PK
        varchar slug UK
        varchar title
        text statement
        varchar difficulty
        varchar topic
        jsonb method_signature
        text starter_code
        text reference_solution
        int battle_seconds
        int time_limit_ms
        int reference_time_ms
        int revision
        varchar status
    }
    TEST_CASES {
        bigint id PK
        bigint question_id FK
        int position
        boolean is_hidden
        jsonb input
        jsonb expected_output
    }
    BATTLES {
        uuid id PK
        varchar mode
        varchar match_type
        varchar status
        varchar difficulty
        bigint question_id FK
        varchar invite_code UK
        timestamptz created_at
        timestamptz expires_at
        timestamptz starts_at
        timestamptz deadline_at
        int reference_time_ms
        timestamptz clinched_at
        timestamptz ended_at
        timestamptz completed_at
        uuid rematch_of FK
        int revision
    }
    BATTLE_PARTICIPANTS {
        bigint id PK
        uuid battle_id FK
        bigint user_id FK
        varchar state
        boolean active
        int final_score
        int correctness_points
        int efficiency_points
        int time_points
        int rating_before
        int rating_after
    }
    BATTLE_RESULTS {
        bigint id PK
        uuid battle_id FK, UK
        bigint winner_user_id FK
        varchar outcome
        varchar end_reason
        timestamptz decided_at
    }
    SUBMISSIONS {
        uuid id PK
        bigint user_id FK
        bigint question_id FK
        bigint participant_id FK
        varchar idempotency_key
        varchar code_hash
        text source_code
        varchar status
        int tests_passed
        int tests_total
        int runtime_ms
        int memory_kb
        text compiler_message
        timestamptz received_at
    }
    SUBMISSION_RESULTS {
        bigint id PK
        uuid submission_id FK
        bigint test_case_id FK
        varchar verdict
        int runtime_ms
    }
```

The line from `USERS` to `BATTLE_PARTICIPANTS` may run behind the `BATTLES` table. It
means: a user plays in many battles, once in each.

## Diagram B: progress, rewards and learning

The three `LEARNING` tables follow in Phase 12. All others exist.

```mermaid
erDiagram
    USERS ||--|| USER_STATISTICS : has
    USERS ||--o{ XP_TRANSACTIONS : earns
    USERS ||--o{ BOUGHT_AVATARS : buys
    LEARNING_WORLDS ||--|{ LEARNING_MISSIONS : contains
    LEARNING_MISSIONS ||--o{ MISSION_PROGRESS : "tracked by"
    USERS ||--o{ MISSION_PROGRESS : makes
    LEARNING_MISSIONS }o--o| CODING_QUESTIONS : "may use"
    USERS ||--o{ NOTIFICATIONS : receives

    USER_STATISTICS {
        bigint user_id PK, FK
        int xp_total
        int coins_spent
        int rating
        int wins
        int losses
        int draws
        int streak_days
        int best_streak_days
        date last_solved_on
    }
    XP_TRANSACTIONS {
        bigint id PK
        bigint user_id FK
        int amount
        varchar source_type
        varchar source_id
        varchar event_id
        timestamptz created_at
    }
    BOUGHT_AVATARS {
        bigint id PK
        bigint user_id FK
        varchar avatar_key
        int price
        timestamptz bought_at
    }
    LEARNING_WORLDS {
        bigint id PK
        varchar slug UK
        varchar title
        varchar path
        int position
    }
    LEARNING_MISSIONS {
        bigint id PK
        bigint world_id FK
        bigint question_id FK
        varchar type
        varchar title
        jsonb content
        int position
        int xp_reward
    }
    MISSION_PROGRESS {
        bigint user_id PK, FK
        bigint mission_id PK, FK
        varchar status
        int attempts
        timestamptz completed_at
    }
    NOTIFICATIONS {
        bigint id PK
        bigint user_id FK
        varchar type
        varchar source_id
        jsonb payload
        timestamptz read_at
        timestamptz created_at
    }
```

## Rules the database enforces itself

Code can have bugs, and two requests can arrive in the same millisecond. These rules
hold even then, because PostgreSQL refuses the second row.

| Rule | Constraint | Prevents |
|---|---|---|
| One result per battle | `UNIQUE (battle_id)` on `battle_results` | A battle being decided twice |
| One reward per source | `UNIQUE (user_id, source_type, source_id)` on `xp_transactions` | Duplicate XP, for battles, practice, days and achievements |
| XP only goes up | `amount` is above 0 on `xp_transactions` | A reward that takes something away |
| A rating change is complete | `rating_before` and `rating_after` are both filled or both empty | A battle that counts only halfway |
| An early end lies inside the battle | `clinched_at` lies between start and deadline | A battle that is decided before it began |
| A player joins a battle once | `UNIQUE (battle_id, user_id)` on `battle_participants` | Playing against yourself |
| A player is in one battle at a time | `UNIQUE (user_id)` on `battle_participants`, only for rows with `active` | A double match |
| Waiting has an end | `expires_at` is required for lobbies and ready checks | A lobby that stays open for ever |
| One row per retry | `UNIQUE (user_id, idempotency_key)` on `submissions` | Double-clicks counting twice |
| One verdict per test | `UNIQUE (submission_id, test_case_id)` on `submission_results` | Inflated pass counts |
| Nobody spends more than they have | `coins_spent` is at most `xp_total` ÷ 10 | Two purchases with the same coins |
| An avatar is bought once | `UNIQUE (user_id, avatar_key)` on `bought_avatars` | Paying twice for the same thing |
| A streak is possible | `streak_days` is never above `best_streak_days`, and needs a last day | Numbers that contradict each other |
| One notification per event | `UNIQUE (user_id, type, source_id)` on `notifications` | The same news twice |
| A winner has played | `(battle_id, winner_user_id)` must exist in `battle_participants` | A stranger winning a battle |
| You submit for yourself | `(participant_id, user_id)` must exist in `battle_participants` | Sending code in the opponent's name |
| Bonus only for correct code | Time and efficiency points must be 0 below 800 correctness points | A fast wrong answer beating a correct one |
| The score adds up | `final_score` equals the sum of its parts | A manipulated total |
| `ACCEPTED` means all tests | `tests_passed = tests_total`, and at least one test | A partly correct solution counted as correct |
| A running battle is complete | Question, start and deadline are required after the ready check | A battle without an end |
| A battle ends while it runs | `ended_at` lies between start and deadline, and is required once the battle is over | A battle that ended before it began, or later than it may |
| Hidden tests stay out of messages | `compiler_message` only together with `COMPILE_ERROR` | Saving what a program printed, which could be a hidden test |
| Names are unique in any spelling | Unique on `lower(email)` and `lower(username)` | "Asha" and "asha" as two players |

| Only players can sign in | `email` and `password_hash` are filled for the `kind` `PLAYER`, and empty for `GUEST` and `COMPUTER` | A guest or the computer with a password |
| Names show who is who | Only guests and the computer have a hyphen in their `username` | A player who pretends to be the computer |
| There is one computer | `UNIQUE (kind)` on `users`, only for `COMPUTER` | Two accounts for the same opponent |

All of them are in place, and `DatabaseRulesTest` tries to break each one.

## Design notes

- **`users.kind`** is `PLAYER`, `GUEST` or `COMPUTER`. When a guest signs up, only this row changes. All battles,
  rewards and settings belong to the same id and stay where they are.
- **Replays have no table.** They are read from `submissions`, `battles` and `battle_results`.
- **`battles.difficulty`:** the question is chosen only when both players are known, so that
  neither has seen it. Until then the battle has to remember the chosen difficulty.
- **`battles.expires_at`:** when a lobby or a ready check is over.
- **`battle_participants.active`** is true until the battle is over. It repeats what the status of the
  battle says, because a unique index can only look at its own table. Only `BattleService` and
  `BattleRoom` change both.
- **`battles.ended_at`** is when the fight was over: at the deadline or earlier. Checking the last code
  can take longer.
- **`battles.clinched_at`** is the moment from which the player who is behind can no longer win. It is empty
  while that would only happen after the deadline. Every verdict calculates it again.
- **`battles.reference_time_ms`** is a copy of the time of our solution when the battle began. So a new
  measurement never changes the points of a running battle.
- **`xp_transactions.source_id`** is the id of a battle or question, a day such as `2026-12-26`, or the name of an
  achievement. **`event_id`** is the battle or submission that brought the reward. One event can bring several
  lines, and the result page shows them together.
- **`user_statistics.xp_total`** is the sum of all lines. It is kept because rankings and every page need it. Both
  change in the same transaction.
- **The update to Phase 10** also gives XP for questions that were solved in practice before. The same code would
  not be checked again, so those players could never get them.
- **`battles.rematch_of`** is the battle after which the same two players meet again.
- **`battle_participants.rating_before`** and `rating_after` are empty if the battle did not count, for example
  because the same two players had already played three battles within 24 hours.
- **`battles.revision`** goes up with every change that a player can see, so the browser knows which of two
  messages is newer.
- **`user_statistics.rating`** starts at 1000 and must stay between 0 and 10,000.
- **Links between modules are plain ids.** `Battle` holds a `questionId`, not a `CodingQuestion`,
  so the modules stay separate. PostgreSQL still checks that the question exists.
- **`users`, not `user`:** `user` is a reserved word in PostgreSQL.
- **UUIDs for battles and submissions:** their ids appear in URLs, and a UUID cannot be
  guessed by adding one.
- **XP is a ledger:** every change is a new row in `xp_transactions`.
  `user_statistics.xp_total` is a saved total that can always be recalculated from it.
- **`received_at` is set by the server** when the request arrives.
- **`winner_user_id` may be empty**, which means a draw.
- **Hidden tests:** the API has separate DTOs for public tests. A hidden test's input and
  expected output have no field in any player-facing response.
- **`coding_questions.reference_time_ms`** is how much CPU time our own solution needs for all tests: the
  middle of 5 measurements. It is empty until the solution has passed every test in the sandbox, and
  again after every change.
- **`revision`** goes up with every change of a question. If a question changes while its check is
  still running, the result does not count for the new version.
- **`submissions.runtime_ms`** is the CPU time of the whole program, including the start of Java. In a
  battle it is the fastest of up to 3 measurements. `submission_results.runtime_ms` comes from inside the program, so it could be
  faked and must never decide a score.
- **Roles:** `PLAYER` and `ADMIN` to begin with.

## Added later, when their phase needs them

| Tables | Phase |
|---|---|
| `seasons`, `season_rankings` | 10 |
| `avatar_items`, `user_avatar_items` | 10 |
| `tournaments`, `tournament_rounds`, `tournament_entries` | 12 |
| `battle_rounds` (several questions per battle, for Battle Royale) | 12 |
| `hints` | 13 |

Phase 3 created the core that every battle needs. From here on, each phase creates only the
tables it uses, so there are no empty tables that later turn out to be wrong.
