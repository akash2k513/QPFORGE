# Contributing

1. Fork, create a branch, make your change.
2. Run the checks: `cd backend && mvn verify` and `cd frontend && npm run build`.
3. Open a pull request using the template. CI must pass.

Keep endpoints behind login and always check that the data belongs to the signed-in user.
