# Insight Terra Package Store Local Assets

This folder is only for local development or self-hosted direct-download assets.

The current local file-backed entries are:

- `Insight_Terra_Companion_Q4.gguf`
- `SmolVLM-500M-Instruct.gguf`
- `wikipedia_en_all_mini_2026-03.zim`
- `field_guides_collection.zim`

Map source entries currently point to official upstream catalogs instead of local files:

- Geofabrik regional / country extracts
- BBBike custom city / area extracts
- OpenStreetMap planet dump

If you move downloadable assets to free cloud storage later, keep the manifest entry here but set `sourceUrl` in `../shared/package-store/catalog/packManifest.ts` to the final hosted file URL.
