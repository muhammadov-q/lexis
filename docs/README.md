# Lexis docs

Notes on how Lexis is built and how we work. Open `docs/` as a vault in Obsidian for the graph view, or read the files on GitHub.

The notes only describe what exists or what the team has agreed on. Add to them in the PR that changes the thing they describe.

| Folder                                 | What goes here                                       |
| -------------------------------------- | ---------------------------------------------------- |
| [architecture](architecture/README.md) | Stack, how the parts connect, patterns, tests.       |
| [workflow](workflow/README.md)         | Issues, branches, pull requests, Definition of Done. |
| [ml](ml/README.md)                     | The models, how they read a page, the benchmark.     |
| [models](models/README.md)             | One model card per model we use.                     |
| [adr](adr/README.md)                   | Decisions that are hard to undo.                     |
| `presentations/`                       | Slides and demo videos.                              |
| `logo/`                                | The Lexis logo and app icons.                        |

New here? Start with [Onboarding](onboarding.md). What the course asks for is in [Requirements](requirements.md).

## Conventions

- One note per topic, named `lowercase-kebab.md`. Each folder's index is its `README.md`.
- Link notes with relative Markdown links, like `[System overview](architecture/overview.md)`, so they work on GitHub and in Obsidian. Only link notes that exist.
- Put source files in inline code and name the function or class, not a line number.
- Draw diagrams in Mermaid. GitHub and Obsidian both render it.

Run `python3 docs/check-docs.py` after editing. It fails on broken links, `[[wikilinks]]`, line-number citations and source files that no longer exist. The pre-push hook and CI run it too.
