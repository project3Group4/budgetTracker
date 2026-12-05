# Demo script

Prepare the production web URL, Android build, two demo accounts, and the current and previous release SHAs. Confirm the runbook prerequisites and rehearse the production flow before class.

## Product walkthrough

1. Sign in with GitHub or Google and show the Budget Tracker home screen.
2. Create a paycheck, set savings, and create a category budget.
3. Add an expense and show the updated remaining amount.
4. Sign in with the second account and show that it cannot access the first account's financial data.
5. Reopen the saved budget on Android and show the same data.
6. Show the admin tools, CI results, and the main Playwright test.

## Drawn scenario card

| Card | Runbook steps | Expected result |
| --- | --- | --- |
| Another user's financial data | Ownership | Owner sees the data; second account gets `403`. |
| Revoke admin access | Admin authorization | The former admin gets `403`. |
| Roll back a release | Rollback | Previous release works; current release is restored. |
| Rotate a secret | Secret rotation | Old credential fails; new login works. |
| Database unavailable | Database outage | App shows an error; data works after recovery. |

Follow the card in the production environment when possible. Restore changed roles, access, and the current release afterward. Each team member should briefly explain their PR, design decision, and covering test.
