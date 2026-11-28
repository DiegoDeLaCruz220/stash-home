# Local preview servers and ports

Read when the owner asks to see unreleased work, or when several builders run servers on one machine.

- Say what the preview contains BEFORE you send the address: list the branches merged into the served branch and name
  every finished-but-unmerged branch (`git merge-base --is-ancestor <branch> <served>`). The owner judges the preview
  as "the whole redesign"; a feature left on a sibling branch reads as "not done". It shows one commit's build: after new
  merges, rebuild and restart, and say which round it is on.
- Address servers as `127.0.0.1`, never `localhost`. On Windows `localhost` resolves to IPv6 first, and another builder's
  server on the same port number can answer. A check that "reloads mid-run" on one branch only is usually this: rerun on
  `127.0.0.1` before investigating code.
- Give each parallel builder its own port in the brief. Builders never build in, or stop, a worktree or port that
  serves the owner.
- A dev server of an app that polls mail, syncs, or writes on boot can touch production. Start it only behind a guard
  preload that blocks those connections and every server-side write, with its own cache folder, and confirm the guard
  line in the log before use. Stop it, and delete any copied settings file, at the end.
- Serve to the owner on loopback only, with the write guard, behind an https tunnel or reverse proxy. Check the existing
  tunnel entries first, pick a free port, never change entries that exist, and tell him how to remove yours. Plain
  http breaks signed-in pages when the session cookie is secure-only, and the configured origin must be the https address
  or form posts are rejected.
- Prove the path the owner will use. A session cookie injected by script skips cookie security and the login form, so it
  proves nothing about his sign-in; if the form cannot be submitted, say plainly that sign-in is untested.
- Tell the owner every time: the preview reads the real database and browser saves are real; the guard blocks only the
  server's own writes; a softphone or similar client may ring in two tabs; it runs until the machine restarts.
- Stop a server from Git Bash: find the PID with `netstat -ano | grep ":<port> .*LISTENING"`, then `taskkill -PID <pid> -F`
  (the `//PID` form is rejected). Start background node as `node.exe ... < /dev/null`: the Git Bash `node` shim
  exits with "stdin is not a tty" and the exit looks like a failed build.
