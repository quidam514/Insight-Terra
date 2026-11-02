# Module Guide: Data and Package State

## Purpose

The data layer stores local app state, installed package metadata, chat messages, vault source data, and readiness information used by app features.

## Current Status

Partial. Room database version 12 and migrations are present, but the working tree has uncommitted edits to migrations, repositories, and package inspector tests.

## Important Files

| Path | Purpose |
|---|---|
| `core/data/src/main/java/com/vasyl/survivalai/core/data/db/SurvivalDatabase.kt` | Room database definition |
| `core/data/src/main/java/com/vasyl/survivalai/core/data/db/SurvivalDatabaseMigrations.kt` | Migration registry |
| `core/data/src/main/java/com/vasyl/survivalai/core/data/repository/OfflineMapPackInspector.kt` | Map pack inspection and archive handling |
| `core/data/src/main/java/com/vasyl/survivalai/core/data/repository/ChatRepository.kt` | Chat persistence and retrieval |
| `core/data/src/main/java/com/vasyl/survivalai/core/data/repository/VaultRepository.kt` | Knowledge vault source metadata and RAG context formatting |

## Public Interfaces

- Hilt-provided repositories from `core/data`.
- Room DAOs and entities used by feature modules.
- Readiness state consumed by `MainViewModel` and feature screens.

## Internal Flow

1. Package catalog metadata enters through package-store client code.
2. Repository code validates installed files and records pack state.
3. Room stores entities and source metadata.
4. Feature modules observe repository flows for readiness and display state.

## Dependencies

### Internal Dependencies

`core:common`, `core:network`, and feature modules that consume repositories.

### External Dependencies

Room, Kotlin coroutines, Hilt, JSON serialization libraries where configured.

## Data and State

This area owns persistent local records for installed packs, chat state, vault metadata, and migrations. Treat schema changes as high risk.

## Known Failure Modes

- Archive map packs can be detected while rendering remains incomplete.
- ZIM vault support currently confirms source metadata and context formatting, not full article extraction.
- Migration edits can break existing local databases.

## Safe Change Rules

The weak model MAY safely:

- Add repository tests for current behavior.
- Update documentation for verified entity fields.
- Add validation that does not change stored schema.

## Forbidden Changes

The weak model must NOT:

- Change Room schema without a migration and tests.
- Rewrite repository ownership boundaries.
- Mark archive or ZIM work complete without feature-level verification.

## Verification Commands

```powershell
./gradlew :core:data:testDebugUnitTest
./gradlew test
```

## Related Documentation

- `04_FEATURE_INVENTORY.md`
- `10_GAPS_RISKS_TECH_DEBT.md`
