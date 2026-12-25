-- What the sandbox needs on top of V4 and V6

-- What the compiler says. Never the output of a program, because that can contain hidden tests.
alter table submissions add column compiler_message text;
alter table submissions add constraint submissions_message_from_compiler check (
    compiler_message is null or status = 'COMPILE_ERROR' and char_length(compiler_message) <= 4000
);

-- Finds code that a player has already sent, and whether anyone has used a question
create index submissions_same_code on submissions (question_id, user_id, code_hash);

-- Goes up with every change, so that an old check of our solution does not count for a new version
alter table coding_questions add column revision integer not null default 1;
alter table coding_questions add constraint coding_questions_revision_positive check (revision > 0);
