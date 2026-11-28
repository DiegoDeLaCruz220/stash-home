# Decisions

Append only, one line each: `id | date | decision | why | affected items, journeys or reviews`.
Approvals, holds, scope cuts, defaults Diego confirmed, and rejected approaches are all decisions. A project that
already has longer decision records keeps them and adds this one-line index on top.

D-001 | 2026-11-27 | Standing go-ahead: plans are approved by default, builds start at once, verified work is pushed and deployed as ready with a report after; reviews are kept as a record, not as stops | Diego: side project he wants fast; the process is for documentation and order, not permission | all items; R-001 to R-005 closed yes
D-002 | 2026-11-27 | One app: the web app served by the home server is the Dracari Music app on every platform; the phone gets a thin shell that loads it (rebuilt only when the shell changes); the server stays on the home PC, not Railway | Diego chose "shell + home server": features even across platforms and one rebuild updates every app; Railway would mean paid storage for the library and a public server | server I-007, I-008; app I-002, I-003, I-004 on hold
