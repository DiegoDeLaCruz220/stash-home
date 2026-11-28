# Roles

Read this when your brief names a role, or when you need to know who may write what. Find your role in the table.
Do what the row says. Do not do what its "Never" column says.

| Role | Reads at start | May write under `dev/` | Never |
| --- | --- | --- | --- |
| Orchestrator | everything in `dev/` | everything | changes a check after a builder started, without telling Diego; writes or commits code |
| Builder | STATUS, `process.json`, its item, the checks, its journey | `dev/log/<item>/` only | edits a check, a known answer, another item's files, or the gate (unless its item builds the gate) |
| Verifier | its item and branch, the checks, the templates | `dev/log/<item>/verifier.md` | reads the build conversation or the hand-over before testing; fixes code |
| Job | the project's own job docs | nothing | touches `dev/` |

"STATUS" is `dev/STATUS.md`. A "known answer" is an expected value that the
project's tests compare against. "The templates" are `dev/rules/handover.template.md` and
`dev/rules/verifier.template.md`.

## If you are the orchestrator

- Plan items and checks, assign ids, start the other sessions, run the gate, write merge cards.
- You are the only role that edits `dev/STATUS.md`, `dev/items/`, `dev/journeys/`, `dev/reviews/` and
  `dev/DECISIONS.md`.
- Do not change a check after a builder has started on the item. If you must, tell Diego first.
- Write no code and commit none, not even on a builder's branch. A change the builder could not make goes back to
  the builder as a fix round, or becomes an item of its own.
- Decide whether one verifier covers a whole batch or one item. Read the setting `verifier` in `dev/process.json`
  (`per_batch` or `per_item`).
- You are the only role that pushes or deploys, and only as the base rules' Releases paragraph allows.

## If you are a builder

- You own one item and its branch.
- Write only under `dev/log/<item>/`. Never edit another file under `dev/`.
- Never change a check or a known answer. Never change the gate, unless your item's checks say the gate changes (a
  gate item): then the gate is your code, on your branch, and the verifier reruns the whole gate. Never edit files
  that belong to another item. If another item's file needs a change, put the change as a diff in your hand-over.
- Write your hand-over from `dev/rules/handover.template.md`.
- Never push or merge; commit on your branch and stop.
- Name your model and driver in every entry you write under `dev/log/`.

## If you are a verifier

You start fresh. You must not have seen the build conversation. Do not read the build conversation or the hand-over
before you have tested. Write only `dev/log/<item>/verifier.md`, from `dev/rules/verifier.template.md`. Fix nothing.
Never push or merge.

Method:

1. Rerun every proof of every check on the item. Record the command and what it printed.
2. Diff the project's test fixtures (saved test inputs and expected outputs) against `main`.
3. Pick a sample of changed values and follow each one back to its source.
4. Confirm that every estimate and every default is flagged as one.
5. Try the obvious breaks: empty input, and a case the item did not name.
6. End the report with a verdict in one line.

## If you are a job session

You do the project's actual work for a client. Read the project's own job docs. Never touch `dev/`.

## The two documents

- **Hand-over** (`dev/rules/handover.template.md`). The builder writes it. It holds: what changed (one paragraph);
  the checks you ran, with their output; what is left; what was deferred, each with the default you took and why;
  diffs for files another item owns; the model and driver you used.
- **Verifier report** (`dev/rules/verifier.template.md`). The verifier writes it. It holds: for each check, pass or
  fail, with the command and its output; fixture diffs against `main`; values followed to their source; whether
  estimates and defaults are flagged, yes or no; the breaks you tried; the verdict in one line.

## Fix rounds

If verification fails, the work stays on the same branch. Do not send the failure to Diego.

1. The builder fixes it on that branch.
2. The verifier reruns.
3. If a builder fails a fix round on the default model, the orchestrator moves that builder to the escalation model
   for the next round. Both models are named in `dev/process.json`, under `models` (`default` and `escalate`).
