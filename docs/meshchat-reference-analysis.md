# Insight Mesh Reference Analysis

Date: 2026-04-22

## Active Donor

Insight Mesh now treats `Temp/Repos/IM/bitchat-android-main` as the sole active donor repo.

All other repos previously staged under `Temp/Repos/IM` were moved into:

- `Temp/Repos/IM/processing`

This keeps the donor review path explicit and prevents cross-repo drift while donor features are being adapted into the app.

## Donor Features Targeted

The donor areas being adapted into Insight Mesh are:

- BLE mesh runtime hardening
- richer thread types:
  - direct peer threads
  - named channels
  - geohash/location threads
- route-aware protocol metadata
- crypto/key-management scaffolding
- optional internet relay reachability
- donor-style diagnostics and topology concepts

## Donor Features Landed In This Session

- mesh conversations can now represent:
  - `DIRECT`
  - `CHANNEL`
  - `GEOHASH`
- conversations are no longer hard-bound to a peer row
- conversation persistence now carries donor-aligned thread metadata:
  - `conversationType`
  - `threadKey`
  - `transportHint`
  - `securityMode`
- mesh envelopes now carry donor-aligned metadata:
  - thread type
  - thread key
  - transport scope
  - security mode
  - route hop list
- presentation summaries now map non-peer threads correctly
- IM UI now exposes creation/opening of:
  - named channel threads
  - geohash threads

## Donor Areas Still In Progress

- multi-device field validation of the service-owned BLE runtime
- broader relay/session health diagnostics and topology visualization
- stronger remote key exchange and trust UX beyond the current signed-and-learned model

## Donor Behaviors Adopted In The Hardening Pass

- restore relay thread subscriptions from persisted local conversations on startup
- never downgrade direct relay traffic into plaintext public events when the private key path is unavailable
- bounded relay resend bookkeeping with per-relay acknowledgement removal
- non-nearby relay peer updates that can resume queued outbound delivery without polluting BLE-nearby state
- TTL-safe route forwarding and nearby-only peer presentation

## Donor Behaviors Intentionally Rejected For Now

- donor-specific UI surfaces and device-manager style screens because Insight Terra keeps IM controls inside its existing mesh screens and settings flow
- Tor-specific transport lanes because Insight Terra currently keeps IM focused on BLE plus optional relay reachability
- file and media transfer flows because Insight Terra does not yet have an attachment transport contract in the IM domain

## Architecture Notes

- Insight Terra remains the source of truth.
- Donor behavior is being pulled into existing app-owned models, repositories, and UI instead of importing donor app structure wholesale.
- BLE remains the offline-first baseline transport.
- The expanded thread model is being established first so later donor features have a valid persistence and presentation substrate.
