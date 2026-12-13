# ADR 0007 — Order Lifecycle and Non-destructive Schema Migration

## Status
Accepted; target-device verification pending.

## Context
The original persistent draft must evolve into multiple independent open orders, with historical data preserved. A table may have many terminal orders but only one open order. Printing is not a payment or fiscal operation.

## Decision
- Keep `Order` and monetary rules independent of lifecycle metadata; use `OrderRecord` and `ManagedOrderRepository`.
- Introduce OPEN, CLOSED and CANCELLED. Terminal orders are read-only through the repository. Closing requires a non-empty persisted order; cancelling preserves the original rows. A free table receives a new UUID when a new order is composed.
- Add status, nullable creation and conclusion timestamps, and a nullable per-order print fingerprint via an explicit v1-to-v2 migration. All v1 orders were drafts; preserve them as OPEN, with unknown creation dates. Duplicate open tables abort migration, with no silent archival or deletion.
- Enforce one open order per table using a unique partial index (SQLite 3.8+). Save and state transitions are transactional. Keep existing item snapshots and exact monetary arithmetic.
- Read archive pages by order ID, not joined row count, preserving all items.
- Edit catalog entries in place, preserving IDs; disable products instead of deleting historical references. Parse prices as integer cents without rounding.
- Keep printing and finalizing orders separate, and run DB and printer work on the existing serialized worker. Archive is read-only, with no reprint action in this iteration.

## Consequences
No additional runtime dependency; schema upgrade requires explicit validation on API 21. The default table picker offers 1–12, existing open tables and manual numbers 1–999; no persistent floor plan yet. Archive pagination uses local clock timestamps, not fiscal records. Dialog-based management is lightweight but not a visual floor map. The existing print service now stores the last attempt per order in SQLite, with a fallback to the Phase 6 global marker for previously attempted legacy orders. This is not a complete print history. Backups and device recovery remain required before production.

## Validation
JVM session and price parsing tests; isolated Android tests for migration, rollback on duplicate legacy drafts, unique open table, terminal immutability, cancellation, archive paging, catalog history and reopening. Existing database/printing tests remain applicable.
