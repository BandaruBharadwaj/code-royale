-- Submitted code and the verdict for every test

create table submissions (
    id              uuid primary key,
    user_id         bigint      not null references users,
    question_id     bigint      not null references coding_questions,
    -- Empty for practice
    participant_id  bigint,
    -- Sent by the browser, so a double click counts once
    idempotency_key varchar(64) not null,
    code_hash       varchar(64) not null,
    source_code     text        not null,
    status          varchar(20) not null,
    tests_passed    integer,
    tests_total     integer,
    runtime_ms      integer,
    memory_kb       integer,
    received_at     timestamptz not null,
    constraint submissions_one_per_request unique (user_id, idempotency_key),
    constraint submissions_own_battle_only foreign key (participant_id, user_id)
        references battle_participants (id, user_id),
    constraint submissions_code_size check (char_length(source_code) between 1 and 50000),
    constraint submissions_status_known check (status in (
        'QUEUED', 'RUNNING', 'ACCEPTED', 'WRONG_ANSWER', 'COMPILE_ERROR', 'RUNTIME_ERROR',
        'TIME_LIMIT', 'MEMORY_LIMIT', 'SYSTEM_ERROR'
    )),
    constraint submissions_test_counts check (
        num_nonnulls(tests_passed, tests_total) in (0, 2) and tests_passed between 0 and tests_total
    ),
    constraint submissions_accepted_passed_all check (
        status <> 'ACCEPTED' or coalesce(tests_total > 0 and tests_passed = tests_total, false)
    ),
    constraint submissions_measurements_positive check (runtime_ms >= 0 and memory_kb >= 0)
);

create index submissions_participant on submissions (participant_id);

create table submission_results (
    id            bigint generated always as identity primary key,
    submission_id uuid        not null references submissions on delete cascade,
    test_case_id  bigint      not null references test_cases,
    verdict       varchar(20) not null,
    runtime_ms    integer,
    constraint submission_results_one_per_test unique (submission_id, test_case_id),
    constraint submission_results_verdict_known check (verdict in (
        'PASSED', 'WRONG_ANSWER', 'RUNTIME_ERROR', 'TIME_LIMIT', 'MEMORY_LIMIT', 'NOT_RUN'
    )),
    constraint submission_results_runtime_positive check (runtime_ms >= 0)
);
