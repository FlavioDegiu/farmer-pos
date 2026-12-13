# ADR 0006 — Dynamic receipts and explicit reprint confirmation

## Context
FarmerPOS must print the confirmed, persisted order without recalculating prices using a different algorithm. The target is an isolated local network and Android API 21. A TCP write is not evidence that a physical receipt was printed.

## Decision
- Generate receipts from the immutable Order snapshot and the existing BillCalculator.
- Separate receipt formatting, ESC/POS encoding, transport, configuration and application orchestration.
- Offer 32, 42 and 48 character columns. Default to 48 columns and printable ASCII; offer opt-in PC858 using ESC t 19 after hardware validation. Sanitize catalog text so control characters cannot become printer commands. Unsupported glyphs are replaced, not sent verbatim.
- Use private SharedPreferences for small printer configuration and the most recent attempted order fingerprint. Perform synchronous, checked commits on the existing serialized worker. Preserve the existing SQLite schema.
- Record a SHA-256 fingerprint of the original order content before attempting transmission. Require operator confirmation when the next request matches the last attempted content, including after process restart. Do not retry automatically or infer successful physical printing from socket completion.
- Block edits while sending, and keep the committed order unchanged after both success and failure.

## Alternatives considered
A vendor SDK, bitmap-based printing, automatic retries, and a transactional print-job queue were considered. Direct ESC/POS and one explicit operator-controlled attempt meet the current small single-device scope with fewer dependencies.

## Consequences
- No separate billing algorithm or internet service.
- The formatter and print service can be tested on the JVM.
- PC858 selection and column width must be checked against the actual printer; printer clones may differ.
- The stored fingerprint is not a full print history, exactly-once protocol or delivery acknowledgment. It only detects consecutive attempts of the same order content. A failed or interrupted attempt may still have produced paper; the operator must check before retrying.
- Existing TCP connect timeout is not a hard deadline for all socket writes. A blocked write can delay the serialized worker. A bounded transport and durable per-job history/status remain candidates for Phase 8.
- The diagnostics Activity retains its own original endpoint field; normal printing uses the new persisted configuration.

## Validation
Run formatter, settings and service unit tests, including a real local TCP loopback integration test. Validate receipt data, reprint confirmation, connection failure, process restart, and physical paper output on target hardware.
