# English Center database

Import english-center.sql into an empty MySQL 8 database. It contains the current schema, the role definitions, and the ten catalog courses.

The local database keeps its existing administrator credentials. The shared SQL leaves account tables empty. The private clean backup includes the local administrator for restoration on this machine.

The exam launcher initializes its own database and loads its own fixtures.