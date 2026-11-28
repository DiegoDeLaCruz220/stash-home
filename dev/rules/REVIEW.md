# Review queue: how you ask Diego anything

Read this before you ask Diego for a decision, an approval or a look at something. A review is the only way to ask
him. One review is one file: `dev/reviews/R-044.json` (the number changes; the pattern is `R-` and digits).

## Who writes reviews

Only the orchestrator writes files in `dev/reviews/` and assigns their ids. If you are a builder or verifier and
you need to ask Diego something, put the ask at the top of your hand-over. The orchestrator opens the review.

## The fields

| Field | What to write |
| --- | --- |
| `id` | `R-044`. The orchestrator assigns it. |
| `kind` | One of the five kinds below. |
| `item` / `journey` | The item id and/or journey id the review is about. |
| `ask` | One sentence: what Diego needs to do or decide. Plain words. |
| `brief` | Three to six plain sentences, no file names, that Diego can decide from without opening anything. Required for `plan`, `merge`, `question` and `security`. See "The brief". |
| `evidence` | Paths to what he should look at: the check list, the merge card, the step strip, screenshots, a diagram. |
| `options` | Optional. Two to four choices when it is a decision. Each has an id, a one-line meaning, and what moves. |
| `opened` | The date you opened it. |
| `answer` | Left empty until Diego answers. Then `yes`, `no`, `note`, or an option id. |
| `note` | Left empty until Diego answers. Then his words, verbatim. |
| `closed` | The date of the answer. |

## The five kinds

- `plan`: Diego approves the checks before the build. Its evidence is the check sentences.
- `merge`: the merge card. Diego's `yes` is the word to merge.
- `result`: Diego looks at what shipped.
- `question`: a one-way door (see `AGENTS.md`, "Doors").
- `security`: a security finding that needs Diego's call (see `dev/rules/SECURITY.md`).

## The brief

Before you open a `plan`, `merge`, `question` or `security` review, write its `brief`. A `result` review needs none.
Diego is not a developer and will not open any file to understand the ask. Write three to six plain sentences, with
no file names, that cover these six parts in this order:

1. What is being asked.
2. Why it matters.
3. What `yes` means.
4. What `no` means.
5. The cost, in sessions or time.
6. Your recommendation.

An ask that Diego cannot decide from the brief alone is a defect.

## Rules

- One ask per review. Never put two questions in one review.
- Give every review evidence. The validator (the check that runs when you commit) refuses a review without
  evidence, except a `question`.
- Give every review except a `result` a `brief`. The validator refuses one without it.
- The inbox shows Diego the brief first. Next it shows, for a `plan`, the item's check sentences as plain bullets,
  and for a `merge`, the merge card's recommendation line. Then it shows the buttons. Evidence paths sit folded
  under "details".
- An open `plan` review blocks its item's build. Start no build while it is open.
- An open `merge` review blocks its merge. Do not merge while it is open.
- An open `result` review blocks nothing, but the item cannot become `proven` while it is open.
- Never open a review for a two-way door. Take the default and record it on the item under `defaults`. Defaults
  show on the dashboard under "Defaults taken". Each has a one-click way for Diego to turn it into a `question`.

## How Diego answers

Diego answers from the dashboard inbox, or by editing the review file. Either way, the answer must be committed.
It is committed by one of three people:

- Diego himself;
- Hermes (an agent Diego uses), on his behalf;
- the next orchestrator session, as its first commit, with the message "Diego answered R-044" (use the real id).

If you are the orchestrator and Diego gave you an answer as pasted text, write `answer`, `note` (his words,
verbatim) and `closed` into the review file yourself, and make that your first commit.

## The two inbox paths

The dashboard is a file. A page opened from disk (`file://`) cannot write to disk. So the inbox offers two paths:

1. Run `devprocess inbox <project>`. It serves the dashboard on localhost, and the yes, no and note buttons write
   the answer into the review file.
2. Use the buttons on the plain dashboard. They produce a block of text. Diego pastes that block to any agent, and
   the agent commits the answer as above.

Nothing else is promised.
