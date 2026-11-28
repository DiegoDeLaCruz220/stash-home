# Test-suite safety when the only database is production

Read before you run any test, offer anything outbound, or choose a safeguard, on a project with no staging copy.

## Before running tests

- Never run the whole suite to check a merge in a repo you have not audited. Suites written against a hosted project
  may sign in with fixture logins, insert and delete rows, and a fixture login can sit inside a real company's
  workspace. Search each test file for client creation, sign-in calls and settings-file reads first, then run named
  files only. Put the same rule in every builder and verifier brief.
- Check what the runner collects (list the files) before trusting a count. Old agent folders and worktree copies hold
  duplicate test files that are collected too and bury the result. Exclude them.
- Keep the full output of any run in a file. A tail cannot say which tests failed or what they wrote.
- For a restricted run, use a fail-closed guard (network and sockets throw, except the local name lookup the dev server
  needs at start-up), report blocked calls honestly, and never call that result an unrestricted gate pass.
- If a run did write to live data: measure what it left by counts and creation times in the run's window, per
  workspace; tell the owner plainly what was left and what cannot be accounted for; delete only on his yes. Delete by
  id, each row also guarded by its name, workspace and creation time, in one statement that returns counts, checking
  foreign-key order, then read back. Leave older leftovers alone unless he says yes to those too.

## Before offering to send, re-run or "catch up" anything outbound

- Read the state first, then speak: the feature's switch, its log, its queue, read-only. A blocked scheduled job may
  have had nothing to do because its switch was off. Offering to re-send before checking alarms the owner and breaks
  his rule that nothing goes out unless he enabled it.
- The orchestrator triggers nothing outbound. When a job would send, describe what it does and stop.
- A job history that says "succeeded" proves only that a call was queued. Read the stored HTTP answers, and who refused
  (the server and mitigation headers), before reporting a block. Confirm a fix over a full window that includes the
  daily jobs, not one mark.
- A spend or outward action needs a server-side guarantee against acting twice (a unique index plus an idempotency key
  stored before the call). A disabled button is not one.

## Measure the hazard before building the safeguard

- Before a heavy safeguard (rotating keys, a multi-step window), measure whether the harm it guards against can happen
  today. If it depends on live state (switches off, empty queues, unique indexes that refuse a second write), replace
  the safeguard with a read-only pre-check: one SELECT, counts and booleans, a SAFE or STOP verdict row last, run right
  before the risky step and again after. Its reading of "on" must mirror the app code's truthiness, including a
  missing row. State how long the answer holds. Keep the heavy route as an appendix.
- A pre-check that judges the clock needs tests at the exact limits on both sides, with only the clock substituted, and
  an independent check of the clock expression. A test that reads the query's own printed time agrees with any wrong
  expression.
- A database branch is built by replaying migration files and starts without data: it is not a copy of production, and
  its reported status is not the measure (count tables, policies and rows yourself). A true copy is a restore from a
  backup, which only the owner can start; ask for the new project's reference at once and poll it yourself. A copy's
  scheduled jobs start the moment it is up and call live addresses.
- Read a deployed function's body and compare it with git before relying on "this job sends nothing". Deployed code
  can differ from the repo. Before applying a migration written days earlier, grep it for literal names and check
  them on live: a renamed record makes a lookup by name match nothing.
