# Briefing builders and fanning out

Read before you start more than one builder or verifier, or before you write any brief.

## What goes in a brief

- Put every safety rule in the first brief. A steer reaches a child only at its next tool result and is lost if the
  child already finished; a hazard corrected by steer has usually already happened. After a late steer, measure the
  damage yourself, read-only, instead of trusting the child's log.
- Write each task's brief in full. A brief is sent exactly as written: there is no shared-text substitution across a
  fan-out, so a placeholder for "the common rules" reaches the child literally. Search the outgoing text for leftover
  markers (angle brackets, "see above") before dispatch. Some drivers reject a goal that contains a placeholder.
- Save the brief to `dev/log/<item>/brief.md` before dispatch and pass the path. A restart then needs one line plus
  what changed since.
- A brief is self-contained: role, worktree, reading order, deliverables, hard rules, the measured facts, the owner's
  words quoted, and the model to use.
- Size the brief to one package. Children stop at a tool-call cap (a few hundred calls) with no hand-over. Require a
  commit after each part and the hand-over skeleton written first and filled as parts finish. Split a package that
  spans many parts, or say which parts come first.
- Give each builder its own dev-server port and cache folder. A shared dev workspace needs a marker on test rows,
  "touch only rows you created", and a list of rows left behind in the hand-over. List ports that serve the owner in
  every brief so no builder stops or rebuilds them.
- State the requirement and let the builder choose and prove the mechanism. A mechanism written into a brief is a new
  mechanism that nobody has attacked yet.
- Anything the orchestrator adds to a fix brief that changes behaviour for people the item does not name is built as
  one removable, clearly marked block, listed at the top of the hand-over as the owner's decision. Name exact tables
  or records it covers, never a category. Where a verifier leaves an access choice open, brief the narrower answer.

## Fanning out

- A wide fan-out that builds on a shared base the owner has not reacted to (a new frame, a new pattern): start the two
  or three areas that matter most, show the base with before and after images, hold the rest for his word. A disliked
  base is cheaper to change before every area is built on it.
- Two children that will touch the same component: tell the first to leave a named slot for the other and to keep
  logic files untouched.
- Parallel area builders each grow their own copy of the same small components. Forbid edits to the shared shell,
  global styles and kit (name the one builder who may), have each list its requests in the hand-over, then send ONE
  integrator to merge the branches one at a time, move duplicates into the kit, run a consistency pass and collect
  every "not yet done" row into one list.
- Before dispatching an integrator or serving a preview, list every unmerged branch and decide each one in or out by
  name. Say what the result does NOT contain when you hand it over.
- Before a batch of feature branches goes live, one integrator merges them onto current main in a release worktree,
  re-checks each migration against production as it is now, and writes a release manifest (files, checksum,
  pre-check, read-back, order). The orchestrator executes the manifest.
- When two branches touch the same object, decide the order at once, record it in DECISIONS, and check that file
  numbers sort in that order. Tell every builder in the chain to re-read shared objects at run time rather than
  hard-stop on today's fingerprint, and steer a running builder as soon as another branch's result changes its
  assumptions.
- A finding outside the item a child was sent for is not fixed inside that item. The item reports the affected step as
  "waiting" on a named item (never passed, never silently skipped).
- Never `git worktree remove`, or delete a folder, that holds a link (junction or symlink) to shared packages: the
  delete follows the link and destroys the shared install. Remove the link first. Say so in every brief.
