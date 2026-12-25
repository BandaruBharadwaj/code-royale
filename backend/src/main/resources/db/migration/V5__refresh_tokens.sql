-- Sign-ins that are still valid. One row per browser.

create table refresh_tokens (
    id         bigint generated always as identity primary key,
    user_id    bigint      not null references users on delete cascade,
    -- SHA-256 of the token. The token itself exists only in the browser's cookie.
    token_hash varchar(64) not null,
    created_at timestamptz not null,
    expires_at timestamptz not null,
    revoked_at timestamptz,
    constraint refresh_tokens_hash_unique unique (token_hash),
    constraint refresh_tokens_expires_later check (expires_at > created_at)
);

create index refresh_tokens_user on refresh_tokens (user_id);
