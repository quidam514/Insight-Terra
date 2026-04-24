# Architecture Notes

This folder is the companion to the root `README.md`.

Initial scaffold decisions:

- Android app uses a single-activity Compose shell.
- Modules follow the README split across `app`, `core/*`, and `feature/*`.
- `core:llm` and `core:vision` currently provide fake offline implementations so the app can be wired before native model integration lands.
- `feature:meshchat` adds BLE-first offline peer messaging on top of the shared Room/DataStore stack.
- `Insight Package Store/` exposes the store endpoints described in the README using Fastify and TypeScript.
