# Contributing to MobileHub

## Branch naming

- Create feature branches from `develop` when implementation starts.
- Use `feature/<member>/<workstream>`, `fix/<member>/<short-description>` or `docs/<member>/<short-description>`.
- The reserved feature branches are `feature/thien/sales-inventory`, `feature/kyly/product-catalog` and `feature/nhan/account-order-history`.

## Commits

Use concise Conventional Commit-style messages, e.g. `docs: update project scope` or `fix: prevent invalid stock changes`. Reference the relevant issue or requirement ID where applicable. Keep commits focused and attributable to the contributing member.

## Pull requests and review

1. Link the relevant issue and state the scope, changes, and verification evidence.
2. Open a pull request from the working branch to `develop`.
3. Obtain at least one approving review from another team member. Address review comments and resolve conflicts before merging.
4. Complete integration QA on `develop` before opening a pull request to `main`.
5. Preserve review and testing evidence. Avoid force pushes or branch deletion on `main` and `develop`.

## Testing

Document acceptance criteria and test the changed behavior, including relevant error cases and integration effects. Include reproducible test evidence in the pull request. Once automated tests exist, run the applicable tests before requesting review.

## Secret management

Keep credentials, passwords, access tokens, private keys and sensitive configuration out of commits, issues, pull requests, screenshots and logs. Use local environment configuration or approved secret storage. If a secret is accidentally committed, notify the Team Leader promptly and rotate or revoke it.

## Individual contribution evidence

Each member must use their own verified GitHub account, link work to issues, and preserve authored commits, pull requests, reviews, testing evidence and contribution log entries in the official team workspace. Record meaningful work and reviewer feedback for course assessment.

