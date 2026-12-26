-- Battles that are really played

-- Goes up with every change that players can see, so that a browser never shows an older state
alter table battles add column revision integer not null default 0;

-- When playing stopped. After that, the last code may still be checked.
alter table battles add column ended_at timestamptz;
alter table battles add constraint battles_ended_while_it_ran check (ended_at between starts_at and deadline_at);
alter table battles add constraint battles_over_has_end check (
    status not in ('EVALUATING', 'COMPLETED', 'VOID') or ended_at is not null
);
