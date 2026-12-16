# Git Wizard

Free, fast git helpers for WebStorm and IntelliJ IDEA. No account needed. Everything runs locally through git, except two things you trigger yourself: **fetch** (click the branch widget) and **PR lookup** (hover the blame text). You can turn PR lookup off in the settings.

## Features

- **Inline blame** — grey text after the caret line, like `You, 4 minutes ago • fix login`.
- **Commit popup** — hover the blame text to see the author, date, and message, open the commit in the Git log, copy its hash, or open its **PR/MR**.
- **Branch status in the status bar** — shows ahead/behind counts for the current branch. Click to fetch.
- **Uncommitted author markers** — lines with uncommitted changes get a subtle wave underline.
- **Branch name completion** — type a branch name in the commit message box, get suggestions.
- **Outdated branches tool window** — lists merged local branches with no commits for 90 days (you can change it), with a one-click delete that the IDE can restore. Never lists `main`, `master`, or `develop`.

## How the PR link works

1. It reads the PR number from the commit message, like `fix login (#123)`. No network.
2. If there is no number, it asks GitHub or GitLab through your own `gh` or `glab`. Log in once with `gh auth login` or `glab auth login`.

Works when the remote host name contains `github` or `gitlab`. If you have an `upstream` remote, it is used before `origin`.

## Build

```bash
sh gradlew buildPlugin
```

The plugin zip is written to `build/distributions/`.

## Run in a sandbox IDE

```bash
sh gradlew runIde
```

Opens a fresh WebStorm/IntelliJ instance with the plugin loaded. Useful for smoke-testing features.

## Settings

Open **Settings | Tools | Git Wizard**.

Defaults:
- Inline blame: on, ignore whitespace: on
- Show author/date in blame: on
- Show uncommitted author markers: on
- Show branch status: on
- Outdated branches threshold: 90 days
- Branch completion in commit box: on
- Online PR lookup: on

## Project structure

```
src/main/kotlin/com/gitwizard/
├── GitWizardStartup.kt          # Starts the editor features
├── LruCache.kt                  # Small cache with a size limit
├── blame/
│   ├── EditorBlames.kt          # Gives each editor its own blame
│   ├── InlineBlame.kt           # Blame of one editor
│   ├── BlameRenderer.kt         # The grey text
│   ├── UncommittedLineMarker.kt # The wave underline
│   ├── CommitPopup.kt           # Opens and closes the hover popup
│   └── CommitPanel.kt           # What you see in the popup
├── branches/
│   ├── BranchStatus.kt          # Reads ahead/behind counts
│   ├── BranchStatusWidget.kt    # Status bar widget and fetch
│   ├── OutdatedBranches.kt      # Finds and deletes old branches
│   ├── OutdatedBranchesToolWindow.kt
│   └── BranchNameCompletionContributor.kt
├── config/
│   ├── GitWizardConfig.kt       # Saved settings
│   └── GitWizardConfigurable.kt # Settings page
├── git/
│   ├── GitService.kt            # Runs git through the IDE
│   ├── GitChanges.kt            # Tells features when to refresh
│   ├── BlameService.kt          # Runs and caches git blame
│   └── BlameCommit.kt           # Blame model and parser
└── pr/
    ├── GitHost.kt               # All GitHub/GitLab differences
    ├── RemoteRepo.kt            # Reads the remote URL
    ├── PullRequest.kt           # PR model, finds the PR in a message
    ├── HostCli.kt               # Asks gh/glab
    └── PullRequestService.kt    # Message first, then gh/glab
```

## License

MIT — free forever.
