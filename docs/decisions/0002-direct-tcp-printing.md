# ADR 0002 — Direct ESC/POS Printing over TCP

## Context

FarmerPOS must generate itemized, non-fiscal restaurant bills using a thermal receipt printer.

Printing should be fast, independent of internet connectivity and should not require an external print server.

## Considered alternatives

1. Android Print Framework.
2. Manufacturer-specific printer SDK.
3. External ESC/POS library.
4. Custom ESC/POS encoder and direct TCP transport.

## Decision

Implement a lightweight ESC/POS encoder and a dedicated TCP transport using standard socket APIs.

Separate printer command encoding from network communication through a transport interface.

Provide a Python-based TCP simulator and automated tests to validate communication without requiring physical hardware.

## Consequences

### Positive

- No manufacturer-specific SDK dependency.
- Direct control over printer commands.
- Small dependency footprint.
- Independent testing of encoding and transport.
- Extensibility to alternative communication methods.

### Negative

- Printer-specific command differences must be handled.
- Character encoding and code pages require validation.
- Successful TCP transmission does not guarantee physical printing.
- Printer status reporting and failure recovery require additional implementation.

## Validation

- ESC/POS encoder unit tests.
- Local TCP transport integration test.
- Android-to-simulator communication test.
- Physical printer compatibility test pending.