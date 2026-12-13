# ADR 0005 — Persist Before Rendering Confirmed Order State

## Context
FarmerPOS runs on a single legacy Android tablet. Billing operations must remain responsive and must not silently display uncommitted changes as saved data.

## Decision
Use a process-scoped single-thread executor for billing database work, and publish new immutable order states only after repository persistence succeeds. Disable edits during each operation. On failure, retain the last confirmed state and require a reload before further edits. Preserve the selected category in the Activity instance state, while recovering the draft itself from SQLite.

Use native XML layouts and RecyclerView for the tablet UI. This phase intentionally supports only one persistent draft and an opt-in sample catalog.

## Consequences
- Database I/O does not run on the main thread.
- Operations are serialized and a recreated Activity queues its load after pending writes.
- UI state does not advance when a write fails.
- Each tap requires a committed write; rapid input throughput must be measured on the target tablet.
- A process termination can interrupt an uncommitted operation; the last committed state is recoverable, subject to storage reliability.
- Printing and multi-table lifecycle remain outside this phase.

## Validation
JVM tests exercise application logic with fake repositories. Existing SQLite integration tests cover transactional writes. Device testing is required for UI responsiveness, restart recovery and layout usability.
