# Privacy

## Product Positioning

Insight Terra is intended to be offline-first and privacy-oriented. That claim is only defensible if network-capable dependencies and runtime behavior are audited continuously.

## Current Policy

- Core Android user flows should function without continuous internet access.
- Third-party telemetry, analytics, and crash reporting are not considered implicitly acceptable.
- New dependencies with network capabilities must be justified and reviewed.

## Known Network-Capable Surfaces

- `core/network`
- `Insight Terra Package Store`
- Any map/package catalog integrations
- Android WebView-based library runtime when opening external links

## Audit Procedure

1. Review dependency additions for network capability and data collection behavior.
2. Review Gradle and npm changes through CI plus Dependabot updates.
3. Run `npm audit --audit-level=high` for both the Insight Terra Package Store service and `backend`.
4. Perform representative network capture during Android smoke testing.
5. Document any intentional outbound traffic and its trigger conditions.

## Current Gaps

- No completed device-level network capture has been recorded yet.
- README/privacy positioning should continue to be aligned with proven behavior.
