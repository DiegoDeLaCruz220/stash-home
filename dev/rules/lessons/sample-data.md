# Sample data for demos

Read when the owner asks to see sample records, or before you seed anything.

- Seed a practice tenant, never the owner's real one: fake customers and jobs would mix with real ones. Say so when he asks
  for "sample data" without naming where.
- One idempotent seed plus a revert, keyed on the tenant's id, every row tagged so the revert removes exactly those rows.
  Rehearse seed, revert and double-seed on the non-production copy with a throwaway tenant. Before production, read the
  triggers on each table for anything that sends (notifications, outbound calls, invites) and sidestep them. Prove with
  per-tenant counts before and after that no other tenant changed.
- Never fake credentials or connection rows. Seed rows shaped like what the app stores from the vendor (take the shapes
  from a sandbox run), marked as sample, and report which screens show with sample rows and which appear only with a real
  connection. Seed the settings rows that pages create on first load, so they open under a read-only capture.
- Seed data exposes bugs that empty tenants hide, such as a failed query shown as "feature not switched on". Screenshot
  the seeded tenant and treat an unexpectedly empty screen as a bug to trace, not a seed gap.
- A login not linked to a team member sees every "my own" screen empty, so a personal screen proven with it is proven on
  sample data only. Do not link a shared login mid-run.
- Check what the proof workspace lacks (a company, an invoice, a price list) before sending a verifier, or the run ends
  "blocked" having proven nothing. A blocked proof still pays: fix the old defects it surfaced on a branch from the
  remote main and re-prove before pushing.
