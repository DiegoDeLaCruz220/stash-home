# Taking over interrupted work

Read when you start on a repo mid-flight, when a child died, or when a notification arrives.

## A cut-off child

- A child that ends with an error and no summary was cut off by the tool, not by its work. Most of the work is on
  disk. Run `git log main..HEAD`, `git status` and check whether a merge is in progress in its worktree. Then dispatch
  a finisher whose brief states that exact state (head commit, uncommitted files, what is missing) and orders the
  remaining steps with a commit after each. Do not restart the package.
- Leave a dead child's uncommitted edits alone. The next builder starts from `git status` and `git diff` and reads
  every file critically ("continuing another builder's unfinished, unverified work").
- A builder that continues another builder's round reviews the commits it did not write against the known defects
  before building on them, and commits after every defect.
- A builder that reports "built, not committed" on one stuck step gets a small finish task naming that step, not a new
  round. A builder that stops honestly on a blocker gets a fix round on the same branch with your decision written
  into the brief and recorded as a default on the item.
- A builder that reports its package as partial or "not ready" is believed. Do not merge. Tell the owner what is done
  and what is not, and dispatch a continuation for the listed gaps.
- After a batch, list live children and listening server ports. Cut-off children leave servers up, copied settings
  files (`.env`) in the worktree, and uncommitted fixture or proof routes. Stop only the server whose port your brief
  named, delete the settings copy, remove the fixture route, then commit or hand the rest to a finisher. Stop
  processes by PID or port, never by name: other sessions run browsers and servers too.
- A dead verifier may leave a planted break in a tracked file. Run `git status` in each worktree, restore tracked
  changes that match a plant, and say so in the first line of your reply.

## Before acting on a notification or a restart

- A completion notice can be a late replay of a result already handled. Check the clock (`date`), `git log` on main and
  each item branch, the tail of `dev/log/orchestrator.md`, `git status` in each worktree and the list of live
  children. A branch whose status says "running" with no new commit and no live child died silently: read the tail of
  its transcript for the cause and tell the owner about the gap in the first line.
- At every new owner message while children may be running, list the children and compare with the last batch. A batch
  can die with no message, and hours pass unnoticed.
- Read the machine clock for every log entry. Estimated times drift by hours.
- Rewrite `dev/STATUS.md` in full with every batch commit. A STATUS two days behind names dead commits and asks for
  things already done. Keep one "Waiting on Diego" list that drops asks he has answered or that turned out not to be his.

## A repo asked to use the process but with no `dev/`

1. Install on a branch. Do not push it until the owner approves releasing the install (base rules, Releases).
2. If `core.hooksPath` is already set the installer wires nothing: add a `pre-commit` there that exits 0 unless
   `dev/process.json` exists in the checkout and the hook file exists on the machine, so other worktrees and
   machines keep committing.
3. Run `git check-ignore -v AGENTS.md`: another agent tool may have excluded it locally. Force-add it and say so.
4. Fill `dev/process.json`, then audit read-only before planning. The first items need measured findings, written to
   the repo's audit folder with no client data.
5. For an access question, prove it instead of reading policies: act as a real login of that role inside a transaction
   that rolls back, and count what it sees. SELECTs only.
6. One plan review per item and one question review per one-way door. Who may see what, and what a person is paid, are
   the owner's calls, never defaults.
