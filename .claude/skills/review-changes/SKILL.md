---
name: review-changes
description: Check Skyliners' uncommitted changes (staged, unstaged and untracked) by running the repo's checks and reading the diff for bugs. Use before every commit, when asked to check or review the working tree, and when the Stop hook asks for it.
---

# Review changes

1. Run `./gradlew check --console=plain`, then `node tools/generate_resources.mjs` and `git status --short`: a file the
   generator changes was edited by hand or disagrees with it.
2. Read `git diff HEAD` and every untracked file, and report the bugs the checks cannot see: wrong behaviour, crashes,
   saves or payloads that no longer read what the last release wrote, client code reached on the server, plot and
   world coordinates mixed.
3. Report each failure and bug with its `path:line`, most severe first, or say that the change is ready to commit.
