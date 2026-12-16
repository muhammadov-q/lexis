# Architecture decision records

Short notes on decisions that are hard to undo. Name them `NNNN-kebab-title.md` with the next number and keep three sections: Context, Decision, Consequences. To change a decision, write a new ADR that supersedes the old one.

| ADR                                                                           | Decision                                                             | Status   |
| ----------------------------------------------------------------------------- | -------------------------------------------------------------------- | -------- |
| [ADR 1: Web frontend stack](0001-web-frontend-stack.md)                       | Next.js web app with a same-origin proxy and generated API types     | accepted |
| [ADR 2: Control-room design system](0002-control-room-design-system.md)       | Dark control-room design with a light mode                           | accepted |
| [ADR 3: SQLite database](0003-sqlite-database.md)                             | SQLite with SQLAlchemy and Alembic, migrated when the backend starts | accepted |
| [ADR 4: Page images in SQLite](0004-page-images-in-sqlite.md)                 | Page images for the history are stored in the database               | accepted |
| [ADR 5: Claude Code as an optional reader](0005-claude-code-reader.md)        | Claude Code reads and translates pages on the user's own computer    | accepted |
| [ADR 6: Kotlin Multiplatform mobile app](0006-kotlin-multiplatform-mobile.md) | One Kotlin Multiplatform app for Android and iOS, with shared UI     | accepted |
