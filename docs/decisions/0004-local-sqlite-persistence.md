# ADR 0004 — Local SQLite Persistence

## Context

FarmerPOS must preserve menu information and restaurant orders across application restarts while remaining fully operational without internet connectivity.

The target device runs Android API level 21 and has limited hardware resources.

Order persistence must prevent partial updates and preserve historical product prices.

## Considered alternatives

1. SharedPreferences or JSON files.
2. Room persistence library.
3. Remote database with a backend service.
4. Native SQLite through SQLiteOpenHelper.

## Decision

Use native SQLite through SQLiteOpenHelper with a lightweight repository abstraction.

The relational schema contains categories, menu items, orders and order items.

Monetary values are stored as integer cents.

Order items preserve historical product names and prices independently of the current menu catalog.

Order updates are performed inside a single database transaction.

The implementation avoids modern SQLite UPSERT syntax to maintain compatibility with the target Android version.

Database schema changes must use explicit, non-destructive migrations.

## Consequences

### Positive

- Fully offline persistence.
- Compatibility with legacy Android devices.
- No additional production persistence dependencies.
- Referential integrity through foreign keys.
- Atomic order updates.
- Historical price preservation.
- Separation between business logic and storage implementation.

### Negative

- Manual SQL queries and object mapping.
- Manual database migrations.
- Additional effort required for integration testing.
- Full order replacement may require optimization for substantially larger workloads.
- Backup and recovery procedures remain necessary.

## Validation

- Catalog persistence tests.
- Foreign key constraint tests.
- Database reopening and order recovery tests.
- Historical price preservation tests.
- Transaction rollback through injected database failures.
- Instrumented tests on Android API level 21.

## Future considerations

- Database backup and export.
- Explicit order lifecycle.
- Migration testing.
- Performance measurements on the target device.
- Pagination for large order histories.