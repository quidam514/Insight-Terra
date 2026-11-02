# ZIM RAG Metadata Ingestion Design

## Current Status Notice

Status date: 2026-05-14. This design remains accurate for metadata-only ZIM awareness. It does not describe an implemented article extraction or vector search pipeline.

## Context

Insight Terra supports Knowledge Vault package installs for Kiwix ZIM archives and exposes installed vault sources to Agent chat through `VaultRepository.buildRagContext`. Current code validates standalone `.zim` files, accepts split-ZIM extensions in install helpers, and lists installed packages in the Agent context. It does not extract ZIM article text or maintain a vector index.

The immediate issue is metadata-ingestion reliability and context honesty. Split ZIM downloads are present in the package catalog, but validation checks the checksum pointer against only the selected first part length. Split archives can therefore be rejected even when all parts are installed.

## Goals

- Reliably install valid standalone and split ZIM Knowledge Vault packages.
- Keep installed package cleanup consistent for split archive sets.
- Make Agent RAG context clearly expose installed ZIM package metadata.
- Avoid implying article-level retrieval or vector ingestion exists.
- Add focused tests around split validation and Agent context wording.

## Non-Goals

- No ZIM article extraction in this change.
- No vector database or embedding pipeline in this change.
- No new package-store catalog format changes.

## Design

`ZimArchiveValidator` will validate a resolved archive set rather than only a single file length. For standalone `.zim`, behavior remains the same. For split ZIM sets, the validator will resolve sibling parts via existing `resolveInstalledZimArchiveFiles`, validate the header from the first part, and compare checksum position against the aggregate byte length across all parts.

`PacksRepository` will keep using the existing install destinations and archive-set resolver. Its validation calls will rely on the archive-set-aware validator, so `.zimaa/.zimab` package-store downloads and zipped split sets are accepted when structurally valid. Existing deletion logic already resolves installed ZIM archive files and removes all parts, so tests will cover that behavior indirectly where practical.

`VaultRepository.buildRagContext` will continue to include Knowledge Vault packages in the Agent prompt, but the wording will be explicit: the package is installed as an offline ZIM source and available as package metadata; article-level retrieval is not implemented yet. This prevents the Agent from claiming it searched article contents while still providing context awareness about available offline sources.

## Testing

- Add `ZimArchiveValidatorTest` coverage for split archive aggregate-size validation.
- Add a negative split test for missing sibling parts or invalid aggregate checksum position.
- Add `VaultRepository` or focused logic coverage verifying the Agent RAG context says installed ZIM package metadata is available and article-level retrieval is unavailable.

## Risks

- Split-ZIM structural validation remains header-level validation, not full ZIM parsing.
- Agent responses still depend on prompt following; context wording reduces but cannot fully prevent overclaiming.
- Real article retrieval requires a later ZIM reader/search implementation.
