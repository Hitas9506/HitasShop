# Firestore Security Review

## Current policy

`firestore.rules` permits reads/writes under `stores/{storeId}` only when:

1. `request.auth != null`
2. A membership document exists at `stores/{storeId}/members/{request.auth.uid}`

## Phase 3 limitation

Field-level immutable invoice validation and movement-write separation are not enabled in this phase because sale/purchase commits currently use client-authenticated Firestore writes through repository batches. Tightening those fields without a migration and trusted-server boundary could break existing commits.

## Required next migration

- Move sale/purchase commit authorization to a trusted callable/backend boundary, or add explicit claims/field validation compatible with current client writes.
- Add Firebase Rules Emulator tests for unauthenticated, non-member, member read/write, invoice mutation, and movement writes.
- Deploy rules only after emulator coverage passes.
