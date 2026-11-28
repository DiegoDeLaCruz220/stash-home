# Hand-over: <item id>  (<date>, <builder session name>)

## What changed
One paragraph. What now exists or behaves differently, in plain words.

## Checks run
Each check from the item: the command and its output, pasted, then pass or fail. Interim proofs say so.

## What is left
Anything the item's checks do not yet cover, and the next command to run. "Nothing" if nothing.

## Deferred
Each: what was not done, the default taken, and why. The orchestrator turns these into planned items at merge.

## Diffs for files another item owns
Each as a diff the orchestrator can apply, with the file path. "None" if none. Never edit those files yourself.

## Model and driver
Model id, and the driver (Claude Code, Hermes, Codex, local model name).
