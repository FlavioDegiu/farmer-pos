# FarmerPOS

An offline-first Android restaurant billing application designed for real-world restaurant operations and resource-constrained hardware.

## Project overview

FarmerPOS aims to simplify restaurant billing by replacing manual calculations with a fast, tablet-optimized interface and direct thermal receipt printing.

The application is designed to operate entirely within an isolated local network, without requiring an internet connection or external backend services.

## Motivation

This project addresses a real operational need in a restaurant: generating accurate, itemized bills quickly while minimizing hardware costs and counter space.

A secondary engineering goal is to extend the useful life of legacy Android hardware through efficient software design.

## Planned features

- Touchscreen-optimized menu navigation
- Automatic bill calculation
- Local menu and price management
- Direct ESC/POS thermal printing over TCP/IP
- Offline operation
- Local order persistence
- Printer error handling
- Order history and recovery
- Database backup and export

## Technology stack

| Component | Technology |
|---|---|
| Language | Kotlin |
| Platform | Android |
| User interface | Android Views and XML |
| Database | SQLite |
| Networking | TCP/IP sockets |
| Printing protocol | ESC/POS |
| Unit testing | JUnit |

## Hardware target

- Samsung Galaxy Tab 4 10.1
- Android 5.0 — API level 21
- Ethernet ESC/POS thermal receipt printer
- Dedicated, isolated Wi-Fi network

Printer compatibility is pending hardware validation.

## Architecture

The project follows a lightweight layered architecture that separates business logic, presentation, data persistence and printer communication.

The billing engine is designed to remain independent of Android-specific APIs, enabling straightforward JVM unit testing.

## Project status

Early development — initial project setup.

Features listed above represent the planned scope and are not yet fully implemented.

## Disclaimer

FarmerPOS generates non-fiscal restaurant bills. It is not a certified fiscal cash register and does not replace legally required fiscal documents.

## Engineering highlights

### Exact monetary arithmetic

All monetary amounts are represented as integer cents through an immutable Money value object. Floating-point arithmetic is deliberately avoided to ensure accurate bill calculations.

### Immutable domain model

Order operations produce new states rather than mutating existing instances. Defensive collection copies protect order data from external modifications.

### Historical price preservation

Each order item stores a snapshot of the product name and unit price, ensuring that subsequent catalog changes do not affect existing bills.

### Hardware-independent testing

The billing engine and ESC/POS encoder are independent of Android framework APIs, enabling fast JVM-based automated tests without requiring an emulator or physical printer.

### Direct hardware communication

The printing infrastructure implements ESC/POS command encoding and TCP socket communication without relying on a manufacturer-specific SDK.

A Python-based printer simulator is provided for development and integration testing.

### Transactional local persistence

FarmerPOS uses native SQLite through SQLiteOpenHelper to provide reliable offline data storage while maintaining Android API 21 compatibility.

Repository interfaces separate business logic from the underlying database implementation.

Order updates are executed within atomic transactions, preventing partial database writes. Historical product names and prices remain independent of subsequent catalog changes.

### Database integrity and fault injection testing

The relational schema enforces foreign key constraints and basic data invariants.

Instrumented tests validate catalog persistence, order recovery, historical price preservation and transaction rollback.

A controlled database failure is injected during testing to verify that unsuccessful order updates preserve the previously committed state.

### Non-destructive schema evolution

The database schema is explicitly versioned. Future schema changes will require dedicated migrations rather than destructive database recreation.

### Tablet-optimized user interface

FarmerPOS provides a landscape-oriented, dual-panel billing interface built with native Android Views and RecyclerView.

The interface prioritizes readability, large touch targets and low resource consumption on legacy Android hardware.

### Asynchronous persistence

Database operations are executed on a dedicated, process-scoped worker thread, preventing blocking I/O operations on the Android main thread.

### Persist-before-render strategy

New order states are published to the user interface only after successful database persistence.

Failed operations preserve the previously confirmed state and require a reload before further modifications.

### Application-level testing

BillingSession coordinates business operations independently of Android-specific APIs.

Fake repository implementations enable JVM-based testing of order modifications, persistence coordination and failure handling.

### Demonstration catalog

An optional demonstration catalog allows developers and reviewers to evaluate the application without access to restaurant production data.

### Dynamic ESC/POS receipt generation

FarmerPOS generates itemized thermal receipts directly from immutable order snapshots.

The receipt formatter reuses the existing billing engine, ensuring consistency between displayed totals and printed amounts.

Configurable receipt widths and automatic text wrapping support different thermal printer configurations.

### Configurable character encoding

The printing module supports printable ASCII and an optional PC858 character profile for Italian accented characters and the euro symbol.

Catalog text is sanitized to prevent control characters from being interpreted as ESC/POS commands.

Physical printer compatibility with PC858 requires hardware validation.

### Duplicate print protection

A SHA-256 fingerprint identifies the content of the most recently attempted order.

The fingerprint is persisted before network transmission. Repeated attempts for unchanged order content require explicit operator confirmation.

Automatic retries are intentionally avoided because successful or interrupted TCP communication does not establish whether a physical receipt has been printed.

### Persistent printer configuration

Printer address, TCP port, receipt width and character encoding are stored locally.

All printing and configuration operations are executed outside the Android main thread.

### End-to-end TCP integration testing

Automated tests validate dynamic receipt generation, monetary formatting, character encoding, reprint confirmation and network failure handling.

A local TCP integration test verifies that the complete generated receipt is transmitted without modification.

### Multi-table order management

FarmerPOS supports multiple independent restaurant orders within a single offline-first Android application.

Each table can have at most one active order, while historical orders remain available for consultation.

Order changes are persisted automatically before the updated state is published to the user interface.

### Explicit order lifecycle

Orders follow a finite-state lifecycle with OPEN, CLOSED and CANCELLED states.

Terminal orders cannot be modified through the repository. Closing or cancelling an order releases its associated table without deleting historical order data.

Receipt printing and order finalization are intentionally independent operations.

### Non-destructive SQLite migration

The database evolves from schema version 1 to version 2 through an explicit, transactional migration.

Existing orders, catalog entries and historical prices are preserved.

A unique partial index enforces the one-active-order-per-table invariant at the database level.

Migration tests validate both successful upgrades and rollback when legacy data violates the new constraint.

### Paginated order archive

Historical orders are loaded in bounded pages to limit memory consumption.

Pagination is applied to order identifiers before loading associated order items, preventing incomplete order reconstruction.

### Local catalog administration

Categories and menu items can be created and updated directly from the tablet.

Exact monetary parsing converts user-entered prices into integer cents without floating-point arithmetic or implicit rounding.

Menu changes do not affect previously recorded order snapshots.

### Per-order reprint protection

The most recent print-attempt fingerprint is persisted independently for each order.

Switching between tables does not reset repeat-attempt detection. Reprinting unchanged order content requires explicit confirmation.

This mechanism reduces accidental duplicate transmissions without claiming exactly-once physical printing.

### Versioned logical backups

FarmerPOS implements a custom versioned backup format containing operational catalog data, active orders, historical orders and per-order print signatures.

Backups include SHA-256 integrity verification and defensive input size limits.

A standalone Python utility verifies backup headers and checksums independently of Android.

### Transactional recovery

Backup restoration validates incoming records and creates a safety snapshot before modifying operational data.

All restored records are inserted within an atomic SQLite transaction. Database constraints, referential integrity and monetary invariants are checked before committing the restored state.

### Bounded printer communication

TCP printing uses a connection timeout and a best-effort overall transmission deadline.

A dedicated watchdog closes stalled sockets without introducing automatic retries that could generate duplicate receipts.

### Performance monitoring

FarmerPOS collects process-local operation counts, failures, recent p95 latency and maximum execution times.

The diagnostics infrastructure supports performance evaluation on resource-constrained Android devices without external telemetry services.

### Stress testing and fault recovery

Automated tests cover backup corruption, transactional rollback, socket deadlines and archive pagination.

An isolated Android stress test exercises 300 historical orders containing 1,500 order items, repeated writes and backup recovery.

### Security-conscious deployment

The application is designed for an isolated local network, uses private application storage and avoids logging operational order contents.

Backup files are unencrypted and must be stored securely outside the source repository.

### Configurable restaurant table layout

FarmerPOS supports persistent, non-sequential table numbering, allowing restaurants to define their own table identifiers and display order.

Open orders remain accessible even when their associated tables are removed from the default configuration.

### Transactional catalog deletion

Menu items and entire categories can be permanently removed from the operational catalog after explicit user confirmation.

Category deletion is performed within an atomic SQLite transaction.

Existing order snapshots preserve historical product names, quantities and prices independently of catalog deletions.

Automated tests cover configuration validation, deletion integrity, transaction rollback and backup compatibility.

## Testing

FarmerPOS separates hardware-independent JVM tests from Android instrumented integration tests.

### JVM unit tests

Run the following command on Windows:

`.\gradlew.bat :app:testDebugUnitTest`

The unit tests cover monetary arithmetic, domain invariants, billing calculations, ESC/POS encoding and TCP communication.

### Android integration tests

Connect an Android device or start an emulator, then run:

`.\gradlew.bat :app:connectedDebugAndroidTest`

The integration tests cover SQLite persistence, referential integrity, order recovery and transaction rollback.

Each database integration test uses an isolated temporary database. Production data is not modified.

### Hardware validation

The target device is a Samsung Galaxy Tab 4 10.1 running Android 5.

Physical printer validation and production performance measurements are tracked separately.

## Development progress

- [x] Android project initialization
- [x] TCP printer simulator
- [x] ESC/POS encoder
- [x] TCP printer transport
- [x] Printer diagnostics screen
- [x] Exact monetary arithmetic
- [x] Menu catalog domain model
- [x] Immutable order management
- [x] Billing engine
- [x] SQLite persistence
- [x] Production user interface
- [x] Dynamic receipt generation
- [x] Persistent printer configuration
- [x] Character encoding profiles
- [x] Duplicate print protection
- [x] End-to-end TCP integration testing
- [ ] Physical printer validation
- [ ] Multi-table management
- [ ] Order lifecycle and archival
- [ ] Database backup and recovery
- [ ] Continuous integration
- [ ] Production deployment
