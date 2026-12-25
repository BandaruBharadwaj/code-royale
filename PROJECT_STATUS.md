# Project status

**Current phase:** 1, design. Waiting for approval.
**Last updated:** 25 December 2026

| Phase | Status |
|---|---|
| 1. Requirements, architecture, database, UI concept, roadmap | Written, waiting for approval |
| 2. Project setup and Judge0 trial | Not started |
| 3. PostgreSQL, entities, migrations | Not started |
| 4. Authentication and profiles | Not started |
| 5. Question bank and editor | Not started |
| 6. Judge0 evaluation | Not started |
| 7. Matchmaking and lobby | Not started |
| 8. Live 1v1 battles | Not started |
| 9. Scoring and results (**MVP complete**) | Not started |
| 10. XP, ranks, achievements, leaderboards | Not started |
| 11. Learning missions and other modes | Not started |
| 12. Hints and explanations | Not started |
| 13. Security review and deployment | Not started |

## Decided

- Spring Boot 4.2.x instead of 3.x, because free support for 3.5 ended on 30 June 2026.
- The GitHub repository is private.
- The project is called Code Royale (first named Interview Battle Arena). Other projects use
  this name too, so check it again before a public launch.

## Proposed, needs approval

- Student code runs on Java 17, the newest Java that Judge0 offers.
- Judge0 is tried out in Phase 2 instead of Phase 6.
- Friend challenge is built before random matchmaking.
- The scoring formula and the clinch rule.
- The project moves out of the OneDrive folder before Phase 2.

## Tested so far

No application code exists, so there are no application tests. The diagrams and the
scoring examples in the design documents were checked.

## Before Phase 2

- Install WSL 2 and Docker Desktop (admin rights and a restart).
