# Vendor developer portals and secrets

Read before you advise which outside account to create, build a connection to a vendor's API, or touch a secret.

## Choosing and registering

- Read the vendor's public developer docs first and find its integration types. Many separate "one customer integrating
  its own system" (keys pasted per company) from "platform offered to the vendor's customers" (one platform registration,
  each company signs in with its own login). A multi-tenant product usually wants the platform type. Say when the app was
  built against the other type and what must be rebuilt.
- Read the vendor's prohibited uses before the owner applies for production access, and compare them with existing
  features. Note what the platform type cannot do and whether a sandbox with a test user exists.
- State which docs were read and which were not (terms, portal guide, auth spec). Before promising an integration with a
  named product, have its API checked: it may have none.
- Register platform accounts under the product's own organisation identity, not a client's, with real business details
  even when told "throwaway" (only the mailbox is disposable). Developer portals are separate from customer logins.
- Read every agreement the sign-up binds a named person to, not only the page behind the tick box, and report payment
  guarantees the same turn.
- Register the redirect addresses for production, the dev workspace and one fixed local port, and tell the builder the
  exact callback path. Organisation-wide consent and optional sign-in switches are the owner's decisions: describe in
  one sentence what they let the app do for everyone.
- Anything that costs money at the vendor waits for the owner's list, even under a blanket approval.

## Secrets

- A secret never goes into chat, a log, a brief or printed output. Read it inside the tool's own code, write it straight
  to the secrets store, print only its length and expiry. Search for a secret by variable name, print file names and line
  numbers only. A value found in tracked files is in history: report it as leaked and to be rotated.
- Never use a password or code the owner types into chat, even if he calls it temporary: raise the credential vault's
  prompt. Give him the login identifier in chat first so the prompt is not dismissed, and open it only when he says he is
  at the screen. A saved login the service refuses gets ONE retry, then ask him: repeated tries lock accounts.
- A secret he saves cannot be confirmed until the next request uses it: ask for one real use and read the log for that
  minute. Ship a new check (a signature) in log-only mode and enforce it after several real requests logged valid.
- When the only tool that reads one credential returns every production variable, do not call it; ask for the one line.
- A probe against a vendor makes ONE connection and exits on the first close. A harness that leaves a self-reconnecting client
  running can lock the whole office out. After a suspected block stop probing, say the probe added to it, and test from
  another network.
- To read an account whose dashboard cannot be opened, deploy a temporary read-only function that only a holder of the server
  key can call, masks identifiers and returns no secrets; read it once, then delete it and log that it existed.
- Report integration state from the live state (secret names present, connection rows, the page's "not set up" branch),
  not the release log: live or not, connected or not, what the vendor still owes, the owner's one step, and that no real
  request has run.
