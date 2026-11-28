# Sharing lessons upstream

Read when you learn something about how the process works that another project would also need.

- Process lessons belong in the shared process repo, not in one agent's private notes: a lesson saved only in a profile
  folder reaches no other project.
- When you add a lesson anywhere, decide in the same turn whether it is GENERAL (any project run by agents: fanning out
  builders, usage limits, taking over, test safety, verification, previews, release order, vendor portals, evidence) or
  PROJECT-ONLY (one product's hosting, tenants, logins, tables, screens, vendor account details, design engine, one
  person's product decisions). When unsure, it is project-only.
- Write a general lesson as an imperative rule plus the reason, in generic words: no product names, project references or
  ids, emails, phone numbers, absolute user paths, dates or incident stories. Extend an existing reference before adding a
  new one. One file per topic.
- Commit on a branch in the shared repo, check `git status` is clean first, and never edit or remove other sessions'
  worktrees. A general lesson is documentation only: the orchestrator commits and pushes it to the shared repo in the
  same turn and names it in the reply (base rules, Releases). A builder or verifier commits it on its branch and
  leaves the push to the orchestrator.
- Never commit anything from a secrets folder, a session cookie, an id tied to a real customer, or a password location
  that would help an outsider. Scan your additions for token shapes, emails, ids and paths before committing.
- A lesson that conflicts with the base rules does not go in as a rule. Record the conflict in the log and ask the owner.
