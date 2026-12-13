# ADR 0008 — Logical Backup, Transactional Restore and Print Deadlines

## Status
Accepted; Android API 21 and hardware acceptance pending.

## Context
FarmerPOS runs offline on a single legacy tablet. Its operational SQLite database must survive process failures and support a deliberate recovery procedure. A stalled printer socket must not monopolize the serialized worker indefinitely.

## Decision
- Export the four schema-v2 tables as a versioned, typed logical stream (`FPOS`, format 1), including per-order print signatures.
- Stage export and import data in private storage. Use the Android Storage Access Framework for user-selected destinations and inputs. No broad storage permissions are required.
- Check the header, row counts, field types, length bounds, domain invariants and SHA-256 trailer. Restore only predefined rows via ContentValues, never execute SQL from imported files.
- Before changing live rows, write a private safety snapshot, sync its contents and atomically replace the previous safety file in the same directory. Replace table contents inside a single SQLite transaction; enforce foreign keys and partial unique index, validate line positions, full order totals and non-empty closed orders. Roll back on failure. Reload UI after success or require reload after failure.
- Export a separate UTF-8 semicolon CSV of line items, including status and empty orders. Quote fields and neutralize common spreadsheet formula prefixes.
- Use a socket watchdog with a default 6-second connect/write deadline and 3-second connect timeout. Close a stalled socket from a separate daemon thread. Do not retry automatically; delivery remains uncertain.
- Collect process-local operation counts, failures, recent p95 and session maximum duration. Log operation names, durations and exception classes, not payloads or customer data.

## Alternatives
Raw SQLite file copy (requires journal/checkpoint coordination); SQL dump (would require parsing untrusted SQL); remote backup (incompatible with offline requirement); SO_TIMEOUT alone (read timeout, not a write deadline).

## Trade-offs and limitations
- Logical backups are unencrypted and SHA-256 detects corruption, not authenticity. Use only trusted backups and store external copies securely.
- Format v1 is explicitly bound to schema v2; no automatic conversion from earlier formats. Limit: 128 MiB per file, 500,000 rows per table, 64 KiB per text field. Staging and rollback need available disk space.
- Restore replaces all data rather than merging; it requires a readable existing database to create a safety snapshot. A physically corrupted database may need recovery on a fresh installation/device. The private safety copy is overwritten by a subsequent restore and lost on uninstall; export it externally if needed. No directory-fsync/power-loss guarantee is claimed.
- Printer preferences and the phase-6 legacy SharedPreferences marker are excluded. Restoring an older backup can remove more recent print markers; reconcile physical receipts before retrying.
- The socket deadline is best-effort under normal thread scheduling and numeric IPv4 endpoints. DNS resolution (legacy diagnostics), OS scheduling, and physical printing are not bounded by the watchdog.
- CSV is a consultation export, not a fiscal report, payment ledger or backup. Formula neutralization mitigates common prefixes but is not a guarantee across spreadsheet software.
- Metrics include queue and worker time, not UI rendering. Recent p95 covers at most 256 samples per operation type. No persistent telemetry is collected.

## Validation
JVM codec, CSV and TCP deadline tests; isolated Android restore, rollback and stress tests; manual document-provider export/restore, physical printer and API 21 acceptance. See `docs/testing/phase8-acceptance.md`.
