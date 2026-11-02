# Privacy

Status date: 2026-05-14. Privacy claims below are repo-local policy statements; real release evidence still requires device/network validation records.

## Privacy Position

Insight Terra is built as an offline-first Android product. Privacy claims must be backed by repeatable verification, not documentation-only statements.

## Policy

- Core app workflows should remain usable without continuous internet access.
- No implicit analytics or telemetry integrations.
- New network-capable dependencies require explicit review.
- Browser CORS on Node services is deny-by-default unless allowlisted.

## Network-Capable Surfaces

- `core/network` (Android catalog/package integrations)
- `backend/` and `Insight Package Store/` services
- package/map source fetches defined in `shared/package-store/catalog/`
- external links opened by Android components

## Verification Expectations

1. Run `npm audit --audit-level=high` in `backend/` and `Insight Package Store/`.
2. Run `npm run verify:sources` in `Insight Package Store/`.
3. Validate offline-required Android features against `docs/offline/OFFLINE_CONTRACT.md`.
4. Record intentional outbound traffic triggers during release validation.

## Open Gap

- A current device-level traffic capture record is still pending for release evidence.
- The shared `POST /device/capability` endpoint exists in Node services and Retrofit models, but current audited Android behavior relies on local capability analysis. Wire any remote capability submission only as an explicit opt-in workflow with redaction review.
