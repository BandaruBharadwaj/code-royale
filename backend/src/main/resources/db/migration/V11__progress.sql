-- Practice XP, daily streaks, achievements, coins, rankings and notifications

-- What the player did when this XP was earned: the battle or the submission. One event can bring several rewards.
alter table xp_transactions add column event_id varchar(40);
update xp_transactions set event_id = source_id;
alter table xp_transactions alter column event_id set not null;

-- An achievement is unlocked as soon as it has its line here, so nobody can unlock it twice
alter table xp_transactions drop constraint xp_transactions_source_type_known;
alter table xp_transactions add constraint xp_transactions_source_type_known check (
    source_type in ('BATTLE', 'PRACTICE', 'DAILY', 'ACHIEVEMENT')
);

-- For the ranking of a month
create index xp_transactions_created_at on xp_transactions (created_at);

-- Practice questions that were solved before there was XP for them. Sending the same code again would not be
-- judged again, so these players could never get their reward.
insert into xp_transactions (user_id, amount, source_type, source_id, event_id, created_at)
select distinct on (submissions.user_id, submissions.question_id) submissions.user_id,
    case coding_questions.difficulty when 'EASY' then 40 when 'MEDIUM' then 60 else 80 end,
    'PRACTICE', submissions.question_id::text, submissions.id::text, submissions.received_at
from submissions join coding_questions on coding_questions.id = submissions.question_id
where submissions.status = 'ACCEPTED' and submissions.participant_id is null
order by submissions.user_id, submissions.question_id, submissions.received_at;

update user_statistics set xp_total = (
    select coalesce(sum(amount), 0) from xp_transactions where xp_transactions.user_id = user_statistics.user_id
);

-- Days in a row on which the player has solved a question, up to last_solved_on
alter table user_statistics add column streak_days integer not null default 0;
alter table user_statistics add column best_streak_days integer not null default 0;
alter table user_statistics add column last_solved_on date;
alter table user_statistics add constraint user_statistics_streak_possible check (
    streak_days between 0 and best_streak_days and (last_solved_on is null) = (streak_days = 0)
);

-- Every 10 XP are worth a coin. So only the coins that are gone have to be remembered.
alter table user_statistics add column coins_spent integer not null default 0;
alter table user_statistics add constraint user_statistics_coins_earned check (coins_spent between 0 and xp_total / 10);

create table bought_avatars (
    id         bigint generated always as identity primary key,
    user_id    bigint      not null references users on delete cascade,
    avatar_key varchar(40) not null,
    price      integer     not null,
    bought_at  timestamptz not null,
    constraint bought_avatars_once_per_player unique (user_id, avatar_key),
    constraint bought_avatars_price_positive check (price > 0)
);

create table notifications (
    id         bigint generated always as identity primary key,
    user_id    bigint      not null references users on delete cascade,
    type       varchar(20) not null,
    -- For example the id of a battle
    source_id  varchar(40) not null,
    payload    jsonb       not null,
    created_at timestamptz not null,
    -- Empty until the player has seen it
    read_at    timestamptz,
    constraint notifications_once_per_source unique (user_id, type, source_id),
    constraint notifications_type_known check (type in ('REWARD', 'REMATCH')),
    constraint notifications_payload_is_object check (jsonb_typeof(payload) = 'object')
);
