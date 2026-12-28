-- Guests play without an email and a password. The computer has an account too, so battles against
-- it work like all others.

alter table users add column kind varchar(20) not null default 'PLAYER';
alter table users alter column kind drop default;
alter table users add constraint users_kind_known check (kind in ('PLAYER', 'GUEST', 'COMPUTER'));

alter table users alter column email drop not null;
alter table users alter column password_hash drop not null;
alter table users add constraint users_only_players_sign_in check (
    (kind = 'PLAYER') = (email is not null) and (kind = 'PLAYER') = (password_hash is not null)
);

-- The hyphen makes sure that nobody can sign up with a name that looks like a guest or the computer
alter table users drop constraint users_username_format;
alter table users add constraint users_username_format check (
    username ~ case kind when 'PLAYER' then '^[A-Za-z0-9_]{3,20}$' else '^[A-Za-z]+-[A-Za-z0-9]+$' end
);

create unique index users_one_computer on users (kind) where kind = 'COMPUTER';

alter table battles drop constraint battles_match_type_known;
alter table battles add constraint battles_match_type_known check (match_type in ('FRIEND', 'RANDOM', 'COMPUTER'));
