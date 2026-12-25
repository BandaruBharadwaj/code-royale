-- Lobbies, ready checks and the rating that finds a fair opponent

-- Phases 9 and 10 add wins, XP and coins
create table user_statistics (
    user_id bigint primary key references users on delete cascade,
    rating  integer not null,
    constraint user_statistics_rating_range check (rating between 0 and 10000)
);

insert into user_statistics (user_id, rating) select id, 1000 from users;

-- Until when a lobby or a ready check waits for players
alter table battles add column expires_at timestamptz;
alter table battles add constraint battles_waiting_has_end check (
    status not in ('LOBBY', 'READY_CHECK') or expires_at is not null
);

-- The server looks for battles to continue or to close every second
create index battles_status on battles (status);

alter table battle_participants drop constraint battle_participants_state_known;
alter table battle_participants add constraint battle_participants_state_known check (
    state in ('JOINED', 'READY', 'LEFT', 'SURRENDERED')
);

-- True until the battle is over. The index lets nobody be in two battles at once.
alter table battle_participants add column active boolean not null default false;
alter table battle_participants alter column active drop default;
create unique index battle_participants_one_battle_at_a_time on battle_participants (user_id) where active;
