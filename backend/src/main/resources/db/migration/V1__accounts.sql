-- Accounts, roles and public profiles

create table users (
    id            bigint generated always as identity primary key,
    email         varchar(254) not null,
    username      varchar(20)  not null,
    password_hash varchar(100) not null,
    status        varchar(20)  not null,
    created_at    timestamptz  not null,
    constraint users_username_format check (username ~ '^[A-Za-z0-9_]{3,20}$'),
    constraint users_status_known check (status in ('ACTIVE', 'BLOCKED'))
);

-- "Asha" and "asha" must not be two different players
create unique index users_email_unique on users (lower(email));
create unique index users_username_unique on users (lower(username));

create table roles (
    id   bigint generated always as identity primary key,
    name varchar(20) not null,
    constraint roles_name_unique unique (name)
);

insert into roles (name) values ('PLAYER'), ('ADMIN');

create table user_roles (
    user_id bigint not null references users on delete cascade,
    role_id bigint not null references roles,
    primary key (user_id, role_id)
);

create table user_profiles (
    user_id      bigint primary key references users on delete cascade,
    display_name varchar(40) not null,
    avatar_key   varchar(40) not null,
    bio          varchar(300)
);
