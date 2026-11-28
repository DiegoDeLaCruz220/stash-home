# Walkthrough and tutorial verification

Read before you ship any guided tour, help text or captioned tutorial.

- Reaching the end proves nothing: a missing target can still let "Next" continue, and a test that finds a target's name
  in source does not prove it renders in that scene (a templated name can make a whole family pass).
- Watch EVERY step in a real browser at desktop and phone size: the highlighted element is on screen, an automatic
  "do it for me" changes the screen, no console error, and the caption describes only what the screen shows. A caption
  naming something the feature lacks is the worst defect: it tells the owner it was built. Read each screenshot against
  its caption. Report "N of M watched", honestly.
- A builder who writes guidance from code without watching the screen invents things. Require in the brief a browser run
  of every step with a per-step report.
- Captions and card labels use the learner's words, never developer words.
- A pass on the dev server is not a pass on what users get: the production build is minified and timed differently, the
  live host injects its own scripts, and a dev server reloads pages when it first optimises a dependency. Run against a
  production build before release and the live site after. Until then say "passed on the dev server only". The verifier
  must not import source from the page.
- Post-release spot check without the full verifier: as the test login loop every tour pressing the automatic action
  (else Next), read "Step N of M", search the page for the fallback sentence and failure text, and report the count run
  and the count failing. Tours are sandboxed, so this is safe on production; press nothing outside them.
