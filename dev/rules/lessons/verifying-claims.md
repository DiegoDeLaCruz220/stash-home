# Verifying claims

Read when you take a child's report, brief a verifier, or write a verdict.

- A child's report is a claim. Before acting on it: `git log` and `git status` on its branch (a reported hash is a
  self-report, and "built" sometimes means uncommitted), rerun its named tests, and check any production fact it relied
  on yourself. Label an unchecked claim "the builder's report only".
- A claim that production itself is broken is confirmed by your own read-only query before the owner hears it, with
  since when (or "unknown: only N hours are kept"), what was not checked, and the one thing he must do. Never fill a
  gap with a guess: say "not identified". When a later result makes an ask he holds unsafe, retract it in the first
  line of the reply, and repeat the hold until it lifts.
- Verifier briefs say: do not trust the item's own checker. Read it, confirm each named check measures what its sentence
  says, take an independent measurement, run it on records the builder did not use (empty fields, long names, a second
  case), and review the diff for files no check explains. A checker that only ever ran on one record hides failures
  behind "0 failures".
- Code that has never executed gets no merge card on "passes as read", however many rounds agree: reading rounds do not
  converge on SQL or other hard-to-read code. Run it for real (offline harness, then the real engine) and have the
  verdict separate "the code as read" from "unproven until applied".
- Redundant layers hide each other: an end-result test stays green when one guard is removed. Test each layer alone and
  prove it with planted faults. Give thresholds exact boundary values on both sides. One case per failure condition;
  a case turning several on proves none. A part substituted in tests (a clock, a fixture) is tested against nothing:
  check the real text against an independently computed value.
- A test that needs an outside harness must fail, not skip, when it is missing.
- Planted breaks: one at a time, restore right after each run, save the report after each step. Write the original
  bytes to a pending-restore file before planting, restore at the next start, and grep the diff for break shapes
  before every commit (a timed-out run leaves the break in the tree; a builder once committed its own). Commit before
  planting, because a checkout-based restore also wipes uncommitted edits. Break scripts must match the file's line
  endings. A planted guard the tests never reach is untested, not proven; report it as an untested second line.
- A hole found in one place is a class: enumerate every file that uses the same privileged client, sort each (safe /
  needs a guard / already closed), put the table in the hand-over, and add a structural test with a reviewed list that
  fails on an unlisted file. Plant harder cases (a guard whose result is ignored, one named only in a comment).
- Before a builder deletes a route or function because "nothing in the repo calls it", read the callers the repo cannot
  show: scheduled jobs, database function bodies, deployed functions.
- Rounds must converge. Budget one fix round per feature, then one short re-check ("was each defect fixed, did the fix
  add a serious problem"). Attack a mechanism added in a fix round (its cost and abuse) first. After two rounds of only
  low findings, ask for a two-sentence judgement on whether anything still holds the merge or the rounds are polishing.
- Work proven only by tests on a path nobody used (a save, an account change) gets a browser pass against the non-live
  copy with a test login. Until someone has really used the path, report "deployed, not proven", never "working".
