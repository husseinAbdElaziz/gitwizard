# Git Wizard

Free and fast git helpers for WebStorm and IntelliJ IDEA.

## Features

- **Inline blame**: see who changed the line, and when. Like `You, 4 minutes ago • fix login`.
- **Commit popup**: hover the blame to see the commit. Open it in the Git log, copy its hash, or open its **PR/MR**.
- **Branch status**: see how many commits you are ahead or behind, in the status bar. Click it to fetch.
- **Uncommitted lines**: a wave underline shows the lines you did not commit yet.
- **Branch name completion**: type a branch name in the commit message box and get suggestions.
- **Old branches**: find merged branches with no commits for 90 days, and delete them with one click. You can restore them. It never lists `main`, `master`, or `develop`.

## Install

You need WebStorm or IntelliJ IDEA **2026.2 or newer**.

1. Open **Settings | Plugins | Marketplace**.
2. Search for **Git Wizard**.
3. Click **Install**.

## PR links

If the commit message has the PR number, like `fix login (#123)`, the link just works.

If not, Git Wizard asks GitHub or GitLab. For this you need their free command line tool. Log in once:

- GitHub: install [gh](https://cli.github.com), then run `gh auth login`
- GitLab: install [glab](https://docs.gitlab.com/cli/), then run `glab auth login`

## Settings

Open **Settings | Tools | Git Wizard** to turn features on or off.

## Privacy

Git Wizard does not collect any data. It uses the network only when:

- you click to fetch.
- you hover the blame and it looks for a PR. You can turn this off in the settings.
- the plugin has an error and **you** choose to send the report to JetBrains.

## Help and contributing

- Found a bug or have an idea? [Open an issue](https://github.com/husseinAbdElaziz/gitwizard/issues).
- Want to help with the code? Read [CONTRIBUTING.md](CONTRIBUTING.md).
- Please follow our [Code of Conduct](CODE_OF_CONDUCT.md).

## License

[MIT](LICENSE), free forever.
