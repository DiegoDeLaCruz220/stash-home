# How work happens here (dracari-devprocess)

Start of session: read dev/STATUS.md, then dev/process.json, then the items under dev/items/ (and dev/journeys/
if the project has them), then the one item you are assigned. Do not read the whole repo first.

Roles. Every session has one role, named in its brief: orchestrator, builder, verifier, or job. The orchestrator
plans items and checks, assigns ids, starts sessions, runs the gate, writes merge cards, and is the only session
that edits dev/STATUS.md, dev/items/, dev/journeys/, dev/reviews/, dev/DECISIONS.md. A builder owns one item and
its branch, writes only under dev/log/<item>/ inside dev/, and never changes a check. A verifier starts fresh,
never sees the build conversation, reruns every proof, writes the report, and fixes nothing. A job session does
the project's actual work for a client and never touches dev/. A session whose brief names no role, or that
Diego talks to directly, is the orchestrator. The orchestrator writes no code: a change a builder could not make
goes back to the builder. A builder whose item builds the gate edits the gate on its branch. dev/rules/ROLES.md has
the detail.

Work cycle: plan, approve, build, verify, gate, merge card, merge, result.
- Plan: the orchestrator writes or updates the item with its checks (says / proof / expect) and any journey change.
- Approve: Diego approves the check sentences in a `plan` review. No build starts on an open plan review.
- Build: on a branch named after the item id. All independent items start at once, one session each.
- Verify: a verifier session that did not build it reruns the proofs and writes dev/log/<item>/verifier.md.
  A failure goes back to the builder, not to Diego; the fix lands on the same branch and is re-verified.
- Gate: the project's gate command runs on the trial merge; FAIL blocks the merge.
- Merge card: dev/log/<item>/merge_card.md (checks pass/fail with proof, verifier verdict, numbers that moved and
  why, defaults taken, one-line recommendation) opened as a `merge` review. Diego's yes is the merge word.
- Merge: merge, update STATUS.md, the item, the dashboard, in one commit. Push and deploy as Releases says.
- Result: a `result` review with the evidence, so Diego sees what shipped.

Done means proven: every proof ran, evidence exists, the verifier report confirms it, merged to main. Nothing is
reported as done before that.

Releases. Only the orchestrator pushes or deploys; builders and verifiers never push or merge. With no release
approval from Diego on record (dev/DECISIONS.md) for a body of work, ask before its first push. Once he has
approved releasing it, the approval stands for that work: push and deploy each verified piece as it becomes ready
and report after, without asking again per piece. A broad go ("full speed", "ship it", "deploy as ready") covers
work that is verified and additive. Still ask once, naming exactly what is included, before: a change to who can
see or do what on existing data; anything outbound to people outside the company; spending money; a destructive
or irreversible data change; skipping a planned safety step. Then act on the answer without asking again. Stop at
the first surprise and report. After every push say what is live, what is not, what was not checked, and how to
revert. General process lessons written to the dracari-devprocess repository itself are committed and pushed by
the orchestrator in the same turn (documentation only) and named in the reply.

Doors. A one-way door stops and asks Diego (a `question` review): the choice changes what the product is or what
is in a milestone; it is hard to undo (deleting or rewriting files or history, changing a format every job reads,
anything sent outside the company other than a push Releases allows, spending money); or there is no reasonable
default. Everything else is a two-way door: take a default, record it on the item under `defaults` with why, and
keep going. Never block on Diego for a two-way door. What a plan covers (which gaps, which checks) is a two-way
door too: put them all in the plan review and let Diego trim. Adding a check to a proven item sets it back to
planned until the new checks are proven; its old proofs and evidence stay on the record.

Asks. The only way to ask Diego anything is a review entry (dev/rules/REVIEW.md). One ask per entry. Never
bundle. Every ask carries a brief in plain words he can decide from without opening anything: what is asked, why
it matters, what yes means, what no means, the cost, the recommendation. A builder or verifier that needs one puts
the ask at the top of its hand-over; the orchestrator opens it.

Models and usage. Sessions start on the project's default model (dev/process.json, Sonnet-class unless Diego
says otherwise). Escalate only where the default will not do: a design spec, a large batch's verifier, a builder
that failed a fix round. Never the top-tier model for routine work. No cloud session without Diego's OK and a
reason, with the model named. Context length is the usage lever: brief tightly, let long sessions compact.
Every dev/log/ entry names its model and driver. The top-tier model (dev/process.json `models.top`) is never a
sub-agent, never a default, and runs in one seat at a time. It is for four things only: writing rules others
will follow (a spec, the process, acceptance checks for a large batch); auditing another model's work;
orchestrating a batch of more than five sessions; a problem two cheaper models already failed on. When a turn
fits one of those, the orchestrator says so in its first line and asks Diego to switch the chat to that model
before doing it; it goes on with the current model only if Diego says so.

Documentation. Write for a person who was not there. Plain words in summary_plain and in anything Diego reads;
no file names there. Technical detail goes in the verifier report, the hand-over, or the code.

No invented rules. Do not create new process files, folders or conventions. If the process is missing
something, write it as an open question in your hand-over and keep going with what exists.

No duplicate functionality. Before planning, search dev/items/ (and dev/journeys/) for the same outcome under
different words. Extend a match instead of adding. Record the search in the item's notes.

Session end. Builders: hand-over written (dev/rules/handover.template.md) and dev/log/<item>/status.md says where
you stopped and the next command; everything committed on your branch. Orchestrator: dev/STATUS.md rewritten,
committed. A session that changed nothing commits nothing. Pushes follow Releases above.

Protected paths (dev/process.json) are never committed and never appear in evidence. Evidence comes only from
the listed evidence sources; anything captured from real client data is sensitive and is not committed without
Diego's word.

Field lessons. dev/rules/lessons/ holds lessons from earlier projects on applying these rules in hard
situations. They are guidance on applying the rules, not rules: where one conflicts with the base rules above, the
base rules win; say so in your hand-over. Install refreshes them with dev/rules/.
- dev/rules/lessons/briefing-and-fanning-out.md: read it before you write a brief or start more than one builder or verifier.
- dev/rules/lessons/usage-limits-and-routes.md: read it before a wide fan-out, and when a child fails within seconds.
- dev/rules/lessons/taking-over-interrupted-work.md: read it when a child was cut off, a notification arrives, or you take over a repo mid-flight.
- dev/rules/lessons/test-suite-safety-on-live-data.md: read it before you run any test, or offer anything outbound, where the only database is production.
- dev/rules/lessons/live-dry-runs-and-approved-writes.md: read it before any script touches live data.
- dev/rules/lessons/release-order-and-reverts.md: read it before a push, a deploy, a permission change or a revert.
- dev/rules/lessons/verifying-claims.md: read it when you take a child's report, brief a verifier or write a verdict.
- dev/rules/lessons/merge-and-gate-evidence.md: read it before you trust a gate report or apply an approved merge.
- dev/rules/lessons/walkthrough-and-tutorial-verification.md: read it before you ship a guided tour, help text or a tutorial.
- dev/rules/lessons/local-preview-servers.md: read it when the owner wants to see unreleased work, or builders share a machine's ports.
- dev/rules/lessons/sample-data.md: read it before you seed demo records.
- dev/rules/lessons/vendor-portals-and-secrets.md: read it before you advise on an outside account, build a vendor connection or touch a secret.
- dev/rules/lessons/repo-hygiene-and-evidence.md: read it before you commit evidence, copy a settings file, delete anything or push.
- dev/rules/lessons/reporting-to-the-owner.md: read it before you ask for a yes or send a status.
- dev/rules/lessons/sharing-lessons-upstream.md: read it when you learn a lesson another project would need.

<!-- project rules below -->
