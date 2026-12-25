-- Battles, their players and the final result

create table battles (
    id           uuid primary key,
    mode         varchar(20) not null,
    match_type   varchar(20) not null,
    status       varchar(20) not null,
    difficulty   varchar(10) not null,
    -- Chosen when both players are known, so it is empty at first
    question_id  bigint references coding_questions,
    invite_code  varchar(20),
    created_at   timestamptz not null,
    starts_at    timestamptz,
    deadline_at  timestamptz,
    completed_at timestamptz,
    constraint battles_invite_code_unique unique (invite_code),
    constraint battles_mode_known check (mode in ('ONE_VS_ONE')),
    constraint battles_match_type_known check (match_type in ('FRIEND', 'RANDOM')),
    constraint battles_status_known check (status in (
        'LOBBY', 'READY_CHECK', 'COUNTDOWN', 'IN_PROGRESS', 'EVALUATING', 'COMPLETED', 'CANCELLED', 'VOID'
    )),
    constraint battles_difficulty_known check (difficulty in ('EASY', 'MEDIUM', 'HARD')),
    constraint battles_friend_needs_invite check (match_type <> 'FRIEND' or invite_code is not null),
    constraint battles_started_is_complete check (
        status in ('LOBBY', 'READY_CHECK', 'CANCELLED')
        or (question_id is not null and starts_at is not null and deadline_at is not null)
    ),
    constraint battles_deadline_after_start check (deadline_at > starts_at),
    constraint battles_completed_has_time check (status <> 'COMPLETED' or completed_at is not null)
);

create table battle_participants (
    id                 bigint generated always as identity primary key,
    battle_id          uuid        not null references battles on delete cascade,
    user_id            bigint      not null references users,
    state              varchar(20) not null,
    final_score        integer,
    correctness_points integer,
    efficiency_points  integer,
    time_points        integer,
    rating_before      integer,
    rating_after       integer,
    constraint battle_participants_player_once unique (battle_id, user_id),
    -- Lets a submission point to a player and their battle seat together
    constraint battle_participants_id_and_user unique (id, user_id),
    constraint battle_participants_state_known check (state in ('JOINED', 'READY', 'SURRENDERED')),
    constraint battle_participants_score_complete check (
        num_nonnulls(final_score, correctness_points, efficiency_points, time_points) in (0, 4)
    ),
    constraint battle_participants_score_range check (
        correctness_points between 0 and 800
        and efficiency_points between 0 and 80
        and time_points between 0 and 120
    ),
    constraint battle_participants_score_sum check (
        final_score = correctness_points + efficiency_points + time_points
    ),
    -- A fast wrong solution must never beat a correct one
    constraint battle_participants_bonus_needs_all_tests check (
        correctness_points = 800 or (efficiency_points = 0 and time_points = 0)
    )
);

create index battle_participants_user on battle_participants (user_id);

create table battle_results (
    id             bigint generated always as identity primary key,
    battle_id      uuid        not null references battles on delete cascade,
    winner_user_id bigint,
    outcome        varchar(20) not null,
    end_reason     varchar(20) not null,
    decided_at     timestamptz not null,
    constraint battle_results_one_per_battle unique (battle_id),
    constraint battle_results_winner_played foreign key (battle_id, winner_user_id)
        references battle_participants (battle_id, user_id),
    constraint battle_results_outcome_known check (outcome in ('WIN', 'DRAW')),
    constraint battle_results_end_reason_known check (end_reason in ('DEADLINE', 'CLINCHED', 'SURRENDER')),
    constraint battle_results_only_a_win_has_a_winner check ((outcome = 'WIN') = (winner_user_id is not null))
);
