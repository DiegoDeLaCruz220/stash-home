# Security checklist

Read this when a journey reaches `live`, when a journey's steps change, or when a `core` project finishes a
milestone. Run the eight lines below and write down the answers.

The builder of the journey runs the checklist. The orchestrator opens the resulting items and reviews.

## When to run it

- **App project** (`kind` is `app` in `dev/process.json`): the journey's builder runs it for each journey when
  the journey reaches `live`, and again whenever its steps change.
- **Core project** (`kind` is `core`): run it once per milestone, as one `infra` item. Cover three things:
  a dependency audit (check the libraries the project uses for known security problems), exposed endpoints (what
  the outside world can reach), and secrets in logs or evidence.

## Where the result goes

Write the result to `dev/log/<item>/security.md`. The journey links to it, in the journey's `security` field.

## The eight lines

Answer each line `pass`, `fail` or `n/a`, with one sentence of explanation.

1. Every screen requires the right role. Test it as the wrong role.
2. No other tenant's or user's data is reachable, including by changing ids. (A tenant is another customer or
   company using the same system.)
3. Every input is validated on the server.
4. No secrets, tokens or keys appear in client code, logs, screenshots or `dev/evidence/`.
5. Destructive steps ask for confirmation first, and log who did them and when.
6. Uploads are checked for type and limited in size, on the server.
7. Error states reveal nothing about the stack, the database or other users.
8. Third-party calls fail closed. (If the outside service errors or times out, refuse the action. Do not let it
   through.)

## When a line fails

- A fail becomes a `security` item. The orchestrator opens it.
- If the fix needs Diego's call, the orchestrator also opens a `security` review (see `dev/rules/REVIEW.md`).
- Never fix a finding silently.
