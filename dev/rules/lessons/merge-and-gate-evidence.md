# Gate evidence and controlled merges

Read for a verified repair on an isolated branch when main has accumulated workflow or evidence commits.

- Before the gate starts, note the checkout's branch, `git rev-parse HEAD` and the tracked diff. Read the exit status and
  output of the real process, not a badge.
- Read the generated report, not the console tail. The tested commit and the comparison base are different fields; a
  console label "against main" does not identify what was tested. Require the expected commit, full mode, an overall
  pass, passing required sections and no unexplained moved records. A global pass can coexist with unmapped checks.
- Keep the branch report beside the item's log. Keep main's last main-code report separate until the branch is merged,
  or the dashboard implies main was tested when only a candidate was. Copy evidence byte for byte and compare
  checksums before cleaning a worktree.
- A gate or full run can rewrite tracked fixtures. List changed tracked paths before and after, archive the generated
  outputs and a diff outside the repo, check the archive, then restore only the explicit path list with
  `git restore --source=HEAD --worktree -- <paths>`. No broad reset and no deleting untracked files: another worker's
  report may be untracked. Never accept regenerated baselines because the gate passed. If status still shows a
  restored file modified, check `git diff --quiet -- <path>`; line endings can differ without a content change.
- Compare a trial merge without mutating anything: `git merge-tree --write-tree HEAD <approved-commit>` must succeed
  conflict-free. Diff that tree against the tested commit on every executable and fixture input the gate consumes.
  Equal inputs mean "the gate ran on the candidate and the trial tree has equal tested inputs", not "the gate ran on
  the merge commit". Tree equality does not cover untracked tools or the environment.
- Metadata the gate reads (status text, item notes) is executable proof input: rerun the tests that read it AFTER the
  final status and item edits. Restore truthful declarations; do not weaken the audit.
- Applying an approved merge: commit the owner's answers first (each review keeps its own kind and wording). Then
  `git merge --no-ff --no-commit`, run targeted tests on the merged tree, update item, status, dashboard and merge
  receipt in the same commit, run `git diff --check` and `git diff --cached --check`, commit, and verify both parents,
  that the approved commit is an ancestor, and that the code tree equals the tested candidate.
