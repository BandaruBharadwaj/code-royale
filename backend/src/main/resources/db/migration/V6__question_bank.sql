-- What the question bank needs on top of V2

-- Our own solution. As secret as the hidden tests.
alter table coding_questions add column reference_solution text not null default '';
alter table coding_questions alter column reference_solution drop default;

alter table coding_questions add constraint coding_questions_topic_known check (topic in (
    'LOOPS_AND_CONDITIONS', 'MATHS', 'ARRAYS', 'STRINGS', 'HASH_MAPS', 'SORTING', 'SEARCHING', 'STACKS_AND_QUEUES',
    'LINKED_LISTS', 'TREES_AND_GRAPHS', 'RECURSION', 'GREEDY', 'DYNAMIC_PROGRAMMING'
));
