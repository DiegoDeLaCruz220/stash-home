# Dry runs and approved writes on a live database

Read before any script touches live data. Only after the owner has said where dry runs may run (recorded in
DECISIONS) and a fresh verifier has said the script is safe to run live.

## What the script must have

- One transaction that ends in a rollback (or, for an approved committing stopgap, an explicit commit), `set local`
  only, never a session-wide setting.
- Three caps at the top: lock timeout, statement timeout, and an idle-in-transaction timeout. The last matters most:
  when a statement fails mid-request the trailing rollback may be skipped, and without the cap the failed transaction
  keeps its exclusive locks until the connection closes. A builder adds the line, not the orchestrator.
- The embedded migration byte-identical to the migration file (checksum of LF-normalised text), re-embedded after every
  fix round.
- Look up records by id, never by name or slug; check named prerequisites first and raise before changing anything.
- Assertions that name the check they belong to. A refusal test asserts the actual refusal message: a syntax error also
  "fails".

## Order of work

1. Probe with a tiny rolled-back script that must fail with a marker error.
2. Pre-flight, read-only: take before-fingerprints (checksums over function definitions and rights, policy text, counts)
   to compare later. Confirm you are the expected role, no idle transactions, no old transactions, no ungranted
   locks on the tables altered, and the live facts the assertions rely on still hold.
3. Read the triggers on every table the script WRITES, including rows its assertions update, for anything that sends
   or notifies. A synchronous outbound call escapes a rollback; queued ones only fire on commit.
4. Send the whole file as ONE request behind a guard that refuses before anything runs if the received text is not the
   committed file: compare a checksum of the text between two markers with the checksum of the committed blob
   (`git show <commit>:<path>`, never the working copy, whose line endings may differ). The text passes through a
   model, so a slip is possible, and an after-the-fact fingerprint only says something else ran on production. End
   with a final SELECT as the success signal: tools often return only the last statement's rows and drop notices, so
   every pass or stop condition must be a raised error or a result row.
5. After, one read: new objects absent, old rights and policy counts as before, no marker rows, no idle transaction, no
   exclusive lock.
6. Write an evidence file on main: before, the run, after, and a plain "what this does and does not prove". Update the
   item from NOT RUN to run-and-passed with the path.

## Rules of thumb

- Print a file for copying with `git show`, never with a tool that adds line numbers, and check for tabs, non-ASCII
  and trailing spaces first. Tool output may mask digit runs and key-like values with asterisks: re-print such a line
  with characters separated and type the real value.
- Size decides the route. A script of tens of kilobytes may not survive hand copy, and the guard will refuse it. Do not
  spend a second attempt: report the pre-flight clean and give the owner two routes (he pastes the file as one
  request at a quiet hour, or provides a byte-exact route such as a connection string). Do not extract the tool's
  token from configuration to build your own route.
- An approved stopgap that commits runs only on the owner's explicit yes to that file, after a verifier has said it is
  safe as committed and nothing legitimate calls what it closes. Pre-flight every fact the file's header lists,
  send it behind the same guard, read each statement's effect after, smoke the live site from outside, and write the
  evidence including where the undo file is and that it has never been run.
- Never run a dry run, a probe table or any DDL or DML against live on your own reading of "it rolls back", and never
  write such a permission into STATUS or a brief as if granted. Plan approval is permission to build. Offer the owner
  the choice: live at a quiet hour, a paid throwaway copy (get the price first), or no dry run before merge.
- Apply a proven migration yourself only with the owner's word on timing, telling him beforehand what he will feel.
  Pre-check, apply in ONE transaction with the pre-state checksum and a post-check against the proven result inside it,
  read back, then log time (from the clock), file, checksum, read-back, revert path and what no person has tried.
