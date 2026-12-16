# Workflow

How a change gets from an issue to a release.

```mermaid
flowchart LR
    Issue["Issue<br/>What / Why / DoD"] --> Branch["Branch off develop<br/>feat/7-name"] --> PR["PR to develop<br/>Closes #7"]
    PR --> Review["CI and one review"] --> Develop["develop"] -->|"when the team agrees"| Main["main<br/>release"]
```

| Note                                        | What it covers                               |
| ------------------------------------------- | -------------------------------------------- |
| [Issues](issues.md)                         | Writing issues and user stories.             |
| [Git workflow](git-workflow.md)             | Branches, commits, pull requests, hooks, CI. |
| [Definition of Done](definition-of-done.md) | What done means for every story.             |
