# Intake: how a request becomes work

Read this when Diego gives a request: a new feature, a change, or "this feels wrong". It applies to all three the
same way. The orchestrator does intake. If you are a builder, verifier or job session, do not do it yourself; give
the request to the orchestrator.

## The six steps

1. **Restate.** Write the request as one sentence. Say the outcome Diego wants, not the feature to build.

2. **Map.** Before anything else, read `dev/items/` and, if the project has it, `dev/journeys/`. Find which items
   already do part of the request, and which journeys the request touches or creates (app projects only).

   If you create a new journey, name in it the existing journeys it shares screens or data with.

3. **Plan.** Write a new item, or edit the item that already matches. Give it checks, each with `says`, `proof` and
   `expect`. If the steps of a journey change, write or edit that journey too. Do not write code yet.

4. **Plan review.** Open a `plan` review (see `dev/rules/REVIEW.md`). Its evidence is the check sentences (`says`). If a
   journey's steps changed, add a step strip to the evidence: one box per step, showing `user_does` and
   `system_shows`, at wireframe level (a plain sketch: boxes and words, no styling). Diego reads sentences, not
   proofs, so write the sentences in plain words.

5. **Wait for yes.** Start no build while the plan review is open. If Diego answers `no` or `note`, go back to
   step 3 and plan again.

6. **Build, verify, gate, merge card, merge, result.** Follow the work cycle in `AGENTS.md`.

## Small changes

A small change is a change to copy, a field, or a color. Use this test: does any item's list of checks change, or
any journey's list of steps change? If the answer is no, the change is small.

For a small change, skip steps 4 and 5. Build it, then open one `result` review after the build.

## Deferred work

A builder lists deferred work in its hand-over. When you merge that builder's item, create a `planned` item for
each deferred piece. Put it in a later milestone, or set it to `hold` and write the reason in `hold_reason`.
