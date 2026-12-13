# ADR 0009 — Catalog deletion and configurable table numbers

## Status
Accepted — device validation pending.

## Decision
Allow explicit hard deletion of catalog items and categories after confirmation. Delete category children and parent in one transaction, respecting the existing RESTRICT foreign key. Never delete or rewrite historical order snapshots; even open orders retain existing line items and unit prices. Temporary unavailability remains available as a separate operation.

Store an ordered list of positive integer table numbers in local SharedPreferences. Preserve custom order, reject duplicates and cap configuration at 200 entries. The legacy 1–12 defaults apply only until configuration is saved. Unconfigured open tables remain visible, and one-off table numbers can still be selected. On cold start use the first configured number. Finishing an out-of-list order returns to the first configured table. No table numbers on existing orders are rewritten.

## Consequences
No schema change, new dependency or backup format change. Table configuration is device-local and excluded from .fpos backups; document the list separately for replacement devices. Restore of a previous backup may reintroduce deleted catalog entries. Existing order snapshots are retained by design. A deleted item can still have its quantity changed in an already-open order. The demo catalog can be reloaded explicitly when the entire catalog is empty.

## Validation
JVM parser and selection tests; Android deletion, rollback, preferences and backup round-trip tests. Test on API 21 before release.
