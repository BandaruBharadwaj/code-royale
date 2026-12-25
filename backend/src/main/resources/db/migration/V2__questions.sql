-- Coding questions and the tests that check a solution

create table coding_questions (
    id                bigint generated always as identity primary key,
    slug              varchar(80)  not null,
    title             varchar(120) not null,
    statement         text         not null,
    difficulty        varchar(10)  not null,
    topic             varchar(40)  not null,
    method_signature  jsonb        not null,
    starter_code      text         not null,
    battle_seconds    integer      not null,
    time_limit_ms     integer      not null,
    -- Measured in the sandbox with our own solution. Empty until then.
    reference_time_ms integer,
    status            varchar(20)  not null,
    constraint coding_questions_slug_unique unique (slug),
    constraint coding_questions_slug_format check (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
    constraint coding_questions_difficulty_known check (difficulty in ('EASY', 'MEDIUM', 'HARD')),
    constraint coding_questions_status_known check (status in ('DRAFT', 'PUBLISHED', 'ARCHIVED')),
    constraint coding_questions_signature_is_object check (jsonb_typeof(method_signature) = 'object'),
    constraint coding_questions_times_positive check (
        battle_seconds > 0 and time_limit_ms > 0 and reference_time_ms > 0
    )
);

create table test_cases (
    id              bigint generated always as identity primary key,
    question_id     bigint  not null references coding_questions on delete cascade,
    position        integer not null,
    is_hidden       boolean not null,
    -- The arguments of the method, as a JSON list
    input           jsonb   not null,
    expected_output jsonb   not null,
    constraint test_cases_position_unique unique (question_id, position),
    constraint test_cases_position_positive check (position > 0),
    constraint test_cases_input_is_list check (jsonb_typeof(input) = 'array')
);
