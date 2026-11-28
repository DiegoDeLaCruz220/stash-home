# Usage limits and model routes

Read before a wide fan-out, and when a child fails within seconds.

- Choose the route (model and account) by the role of the work, as `dev/process.json` `models` says, not by habit.
  Sending every task to one route drains it and leaves the others idle.
- Before a wide fan-out check the quota of the account the children run on. Children on one account hit the limit in
  the same minute. List the available sign-ins with the driver's own command before saying a provider is not signed
  in: a profile can use credentials that its own credential file does not list.
- Right after dispatch, list the children and read which model each really landed on. Record that model, not the one
  you intended.
- A child that fails within seconds having changed nothing is on a rate-limited or signed-out route. Re-dispatch the
  same brief on a working route at once, add "reuse the branch or folder if it exists", and do not wait.
- A usage cap can hit mid-run (a 429 with a reset time) or a sign-in can expire (a 401). The child's commits and
  uncommitted files are on disk: treat it as a cut-off child (`taking-over-interrupted-work.md`), tell the owner the
  reset time, and put the finisher on another route. About a minute after any re-dispatch, search each live
  transcript for `401|expired|429` so a second silent death is caught.
- A quoted reset time is not a promise. Keep work on the working route until a child on the capped one has actually
  run. Do not put two long packages on a small-plan route at once.
- On the first limit, ask the owner which route continues. Once he has answered for the milestone, later provider
  failures follow that answer without another ask; the first line of the reply says which route the work moved to and
  why.
- Banked or prepaid usage resets belong to the owner. Never activate one. When both providers fail in turn, restart
  once on the other route with a commit after each defect, then wait for the reset rather than bouncing.
- When a route is signed out, do not re-dispatch until the owner says the account is signed in again.
- A cheaper route is fine for mechanical tidy rounds and short re-checks; a verifier round is never skipped to save
  usage.
- Context length is the usage lever: brief tightly and let long sessions compact.
