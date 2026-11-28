# Release order and reverts

Read before any push, deploy, permission change or production script. Who may push and when is the base rules'
Releases paragraph (only the orchestrator; a release approval stands for its body of work; one named ask first for an
access change on existing data, anything outbound, spending, a destructive data change or a skipped safety step).
This file is how to release safely once that allows it.

## Order

1. Find what the live app reads. For each change decide: safe with the deployed code, or code must go first, or code
   must follow within minutes. A change that ADDS something (a table) lets the database go first; one that TAKES
   AWAY access (a revoked column or function) breaks the old build at once, so the code goes out before or with it.
   Grep the deployed code (the remote main) for what is removed. Give every item a verdict, "safe with the app as
   deployed" or "needs deploy first", before any production write.
2. Prove on the non-production copy, including revert and re-apply. A test harness lacks the extensions and event
   triggers of the real engine.
3. Read-only pre-checks on production, then the item's dry run (`live-dry-runs-and-approved-writes.md`). A dry run
   that stops means do not apply; send the error to a builder asking whether the flaw is in the probe, the item, or
   already live.
4. Apply in one transaction with a guard on the pre-state and a post-check against what the proving copy showed.
5. Read back, then the health endpoint and the stored answers of scheduled calls.
6. Push, wait for the deployed build stamp to change, and open EVERY screen the release added as a real user. A call
   that answers a probe can still fail in a browser (cross-origin headers, an old bundle). "Deployed" is not "seen".
   After two pushes close together the first stamp change belongs to the earlier push.
7. Log every write: time from the clock, target, file, checksum, read-back, what was not checked.

- Run a push as its own command under a timeout. A push that hangs with no output may carry huge binaries
  (`repo-hygiene-and-evidence.md`) or be waiting for a sign-in you cannot answer.
- A background build's exit code lies when the process died at start-up: read its log. A few bytes means it never ran;
  a passed build prints its done line. Push only after that line.
- Code that needs a migration or a new host secret is merged locally only. Do not push main again until migration,
  secret and push can go in one window the owner agreed. Write that on the merge card.

## Shipping part of an unpushed main

- Feature branches cut from a local main that is ahead of the remote inherit its undeployed code. Branch from the
  remote main in a release worktree, cherry-pick the feature's commits (or check out its files from the merge
  commit after confirming each existing file is identical on the remote and the merge's first parent), run its
  named tests, the project's gates and a full build, push, then merge the branch back into local main.
- If that merge conflicts because local main holds an earlier copy of the same feature, take the pushed branch's side
  (it is what is deployed) and rerun the named tests. Do not chain a log commit after a merge with `&&`.
- A fresh worktree has no installed packages. Link or install them, and never delete the link carelessly
  (`briefing-and-fanning-out.md`).
- Unreleased work piles up on local main: every status report lists "built, not released" items by name with what each
  waits on.

## Reverts

- Reverting a release shipped alone: `git revert --no-edit <released-base>..HEAD` in the release worktree, confirm
  `git diff --stat <released-base> HEAD` is empty, push, wait for the stamp, then merge the release branch back so
  local main matches what is live. Tell the owner the revert time when shipping.
- A revert script must not undo later branches. Record found and left state, restore only objects still equal to the
  left state, and refuse (not skip) when a later item's marker object exists. Compare fingerprints after sorting
  rights lists, and run the earlier item's revert while the later one is applied to see the end state.
- A half release is said as such: if the data and function parts are live and the app push is blocked, report exactly
  that split and whether the new function works with the old app.
