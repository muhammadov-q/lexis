# Architecture

How Lexis is built today. Start with the overview.

| Note                                       | What it covers                                             |
| ------------------------------------------ | ---------------------------------------------------------- |
| [System overview](overview.md)             | The stack and how the parts connect.                       |
| [Frontend](frontend.md)                    | The web app: request path, code layout, loaders.           |
| [mobile/README.md](../../mobile/README.md) | The mobile app: running it, code layout, conventions.      |
| [API contract](api-contract.md)            | Backend endpoints and how the frontend types stay in sync. |
| [Database](database.md)                    | Tables, where the database code lives, migrations.         |
| [Authentication](authentication.md)        | Sign up, sign in, sessions and the cookie.                 |
| [Design patterns](design-patterns.md)      | Patterns in the code, with a class diagram.                |
| [Design system](design-system.md)          | Colours, type and surfaces for the UI.                     |
| [Testing](testing.md)                      | What we test, with which tool, and how to run it.          |

The decisions behind these are in [the ADRs](../adr/README.md).
