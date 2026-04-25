# Insight Package Store Local Assets

This folder is reserved for optional local `direct_download` assets.

Current repository state:

- no large direct-download binaries are committed here
- generated map overlays may appear under `_generated_map_overlays/`

When using local files for development:

1. place assets in this directory
2. update `shared/package-store/catalog/packManifest.mts` entries to match
3. keep large production binaries on external object storage and reference them via `sourceUrl`
