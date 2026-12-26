-- The winner of a battle, and what the players get for it

-- From this moment on, the player who is behind can no longer win. Empty if that is not before the deadline.
alter table battles add column clinched_at timestamptz;
alter table battles add constraint battles_clinched_while_it_ran check (clinched_at between starts_at and deadline_at);

-- How long our own solution needed when the battle began, so that new measurements do not change its points
alter table battles add column reference_time_ms integer;
alter table battles add constraint battles_reference_time_positive check (reference_time_ms > 0);

-- The lobby in which the players of an earlier battle meet again
alter table battles add column rematch_of uuid references battles on delete set null;
create index battles_rematch_of on battles (rematch_of);

-- Empty if the battle did not count for the rating
alter table battle_participants add constraint battle_participants_rating_complete check (
    num_nonnulls(rating_before, rating_after) in (0, 2)
);
alter table battle_participants add constraint battle_participants_rating_range check (
    rating_before between 0 and 10000 and rating_after between 0 and 10000
);

alter table user_statistics add column wins integer not null default 0;
alter table user_statistics add column losses integer not null default 0;
alter table user_statistics add column draws integer not null default 0;
-- The sum of all xp_transactions of the player
alter table user_statistics add column xp_total integer not null default 0;
alter table user_statistics add constraint user_statistics_counts_not_negative check (
    wins >= 0 and losses >= 0 and draws >= 0 and xp_total >= 0
);

-- Every reward has one line, so everybody can see where XP came from
create table xp_transactions (
    id          bigint generated always as identity primary key,
    user_id     bigint      not null references users on delete cascade,
    amount      integer     not null,
    source_type varchar(20) not null,
    -- For example the id of a battle
    source_id   varchar(40) not null,
    created_at  timestamptz not null,
    constraint xp_transactions_once_per_source unique (user_id, source_type, source_id),
    constraint xp_transactions_amount_positive check (amount > 0),
    constraint xp_transactions_source_type_known check (source_type in ('BATTLE'))
);

-- A single measurement was too unsteady. The server measures all questions again when it starts.
update coding_questions set reference_time_ms = null;
