# 0. Project brief

The requirements at the start of the project, lightly condensed. Later changes are listed at the
end.

## Vision

A gamified multiplayer coding platform whose centre is **coding battles**. Students
challenge each other, enter live competitions, solve Java questions, earn XP, unlock
achievements, improve their rank and learn software development. It should feel like a
competitive online game combined with a high-quality programming school, not like a
conventional practice website.

## Priorities, in order

1. Live 1v1 coding battles
2. Java editor and secure code evaluation
3. Matchmaking and friend challenges
4. Battle scoring and results
5. XP, ranks, rewards and leaderboards
6. Learning mode with structured Java and DSA missions
7. Multiplayer tournaments and boss challenges
8. Hints and explanations
9. Analytics and progress tracking

## Battle modes

| Mode | Requirements |
|---|---|
| **1v1** (first, and reliable before any other) | Friend or random opponent, same question, synchronized countdown, real-time status, Java editor, public and hidden tests, submission results, fair winner, detailed result screen |
| **Battle Royale** | Many students in one challenge, live rankings, timed rounds, automatic results |
| **Boss Battle** | Difficult questions with several concepts, winning unlocks levels |
| **Practice Arena** | Solo Java and DSA, hints and explanations, unlimited retries, no pressure |
| **Tournament** | Scheduled, knockout rounds, semi-finals, finals, own leaderboard |

## Scoring

Transparent, and based on test correctness, hidden tests, difficulty, efficiency and a time
bonus. Correctness always matters more than speed: a fast incorrect solution must never
beat a correct one. Everything is calculated and validated on the backend. Duplicate
submissions, duplicate rewards and manipulated results must be prevented.

## Gamification

Avatars with unlockable customizations, XP and levels, coins, ranks (Rookie Coder,
Apprentice, Hacker, Code Master, Legend), achievements, badges, daily streaks, seasonal
leaderboards and win/loss statistics. Genuine learning and steady improvement are rewarded,
not only victories.

## Learning

- **Java:** variables and data types, conditions and loops, methods, arrays and strings,
  object-oriented programming, collections, exceptions, Java 8+ features, streams and
  lambdas, multithreading
- **DSA:** searching and sorting, linked lists, stacks and queues, hash maps, trees and
  graphs, recursion and backtracking, greedy algorithms, dynamic programming
- **Developer skills:** SQL, Git and GitHub, REST APIs, Spring Boot, Hibernate and JPA

Each with missions, examples, hints, explanations, quizzes and coding challenges.

## Hints and explanations

Explain incorrect solutions and concepts, suggest improvements, give progressive hints,
explain time and space complexity, and recommend topics based on mistakes. Hints never decide
winners or replace automated evaluation.

## Technology

- **Backend:** Java 21, Spring Boot, Spring Security, JWT, Spring Data JPA, Hibernate,
  Maven, REST, Spring WebSocket
- **Frontend:** React, Vite, JavaScript, HTML5, CSS3, Axios, React Router, Monaco Editor,
  Recharts
- **Data and real-time:** PostgreSQL, Redis, WebSocket, Flyway migrations
- **Code evaluation:** Judge0 or an equivalent isolated service. Student code never runs on
  the application server
- **Testing:** JUnit 5, Mockito, Spring Boot Test, frontend tests
- **Documentation and deployment:** Swagger/OpenAPI, GitHub, Docker, Docker Compose
- **Style:** modular monolith, no unnecessary microservices

## Interface

Premium esports look for college students and aspiring developers: dark navy, electric blue
and violet, smooth animation, battle cards, avatars, progress bars, live timers, leaderboard
animation, victory and achievement effects. Responsive, and never childish.

Pages: landing, login and registration, dashboard, matchmaking, friend lobby, live battle,
battle result, practice arena, learning worlds, leaderboard, player profile, achievements
and rewards, tournaments, admin dashboard.

## Backend modules

Authentication, users and profiles, questions, submissions, code evaluation, matchmaking,
battles, battle results, gamification, leaderboards, learning missions, hints,
notifications, administration. With DTOs, services, repositories, validation, exception
handling and security.

## Security and fairness

BCrypt password hashing, JWT, role-based authorization, secured WebSocket connections,
validation of all input, participant checks, private hidden tests, no trust in frontend
scores, no duplicate rewards, protected API credentials, isolated execution, rate limits and
submission restrictions.

## Way of working

- Work in phases, never everything at once. The [roadmap](06-roadmap.md) lists them.
- A phase is finished when its tests pass, the documents are updated, and it was tried on the running
  application.
- Results of tests are never invented, and nothing counts as working before it was tested.
- Technical decisions are written down with their reasons, in simple language.

## Changes

| Date | Change |
|---|---|
| 25 December 2026 | Spring Boot 4.2.x instead of 3.x, because free support for 3.5 ended on 30 June 2026 |
| 25 December 2026 | A new private repository instead of an existing one |
| 25 December 2026 | Renamed from Interview Battle Arena to **Code Royale** |
| 28 December 2026 | Guests, a computer opponent and replays, so that one visitor alone can try everything |
