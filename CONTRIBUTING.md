# Contributing

Thank you for helping! Bug reports, ideas, and code are all welcome.

## Report a bug

[Open an issue](https://github.com/husseinAbdElaziz/gitwizard/issues) and tell us:

1. What you did.
2. What you expected, and what happened.
3. Your IDE name and version, from the **About** window.

## Change the code

For a big change, open an issue first, so we can agree on the idea.

You need Java 25 and git.

1. Fork the repo and create a branch.
2. Make your change. Keep it small: one change in each PR.
3. Try it in a test IDE: `./gradlew runIde`
4. Run the tests: `./gradlew test`
5. If users will notice the change, add a line to `CHANGELOG.md`.
6. Open a PR and say what you changed, and why.

On Windows, use `gradlew.bat` in place of `./gradlew`.

To build the plugin zip, run `./gradlew buildPlugin`. You will find it in `build/distributions/`.

## Code style

- Simple code is better than clever code.
- Write a comment only to say **why**, or to warn about a trap.
- Fixed a bug? Add a test for it if you can.

By joining, you agree to follow our [Code of Conduct](CODE_OF_CONDUCT.md).
