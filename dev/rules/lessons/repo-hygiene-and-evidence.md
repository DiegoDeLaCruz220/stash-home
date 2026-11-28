# Repository hygiene and evidence files

Read before you commit evidence, copy settings files, delete anything, or push.

- Evidence (before/after screenshots, recordings) is agent evidence; the product uses none of it. Ignore evidence images
  and video under `dev/log/` in the app repo. Builders keep evidence on disk in their worktree and name the folder in the
  hand-over; they do not force-add it. A big redesign round once put over a hundred megabytes of images in commits
  waiting to be pushed, and the push hung with no error.
- A push that hangs with no output: measure what is about to go out before retrying (sum the object sizes of
  `git rev-list --objects origin/main..main`). Tens of megabytes means binaries are in the history. Branches made before
  the ignore rule still carry them: release such work as ONE commit whose tree is the merged tree without the evidence
  and whose parent is the remote main, and keep the full history on a local branch. A later merge of an older branch
  brings the images back: check `git ls-files` before every release.
- A settings file (`.env`) copied into a worktree to run something is deleted when done, in its own short command, and
  never committed. A release worktree may need it to build: copy, build, delete before committing.
- Delete nothing recursively and delete nothing in a long compound command. A delete can raise an approval prompt; if nobody
  answers, the whole command is blocked and is not retried without the owner's word. Build into the scratch folder and let
  it be pruned. Check that no link inside a folder points outside it before deleting the folder.
- Line endings: print blobs with `git show`, not the working copy. Confirm with `git ls-files --eol` or `tail -c 30 | od -c`
  (`grep -c $'\r'` can wrongly count every line on Git Bash). A checkout restore under autocrlf can turn an LF file CRLF
  while status stays clean.
- Scratch under the profile scratch folder, not the system temp folder. A shell's `/tmp` can resolve to a path a native program
  cannot open; give native tools drive-letter paths. Resolve relative output paths before changing directory. Set TMPDIR,
  TEMP and TMP explicitly for child processes. Clear another session's `NODE_OPTIONS` before proof scripts.
