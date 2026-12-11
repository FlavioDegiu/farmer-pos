# ADR 0003 — Exact Monetary Representation

## Context

FarmerPOS handles monetary values when calculating restaurant bills.

Incorrect rounding, inconsistent calculations or arithmetic overflow could result in inaccurate bills.

The application currently targets a single currency (EUR) with two decimal places and must remain compatible with Android API level 21.

## Considered alternatives

1. Floating-point arithmetic using Float or Double.
2. Decimal arithmetic using BigDecimal.
3. Integer arithmetic using Long values representing cents.

## Decision

Represent monetary amounts using an immutable Money value object backed by a Long value in cents.

Provide explicit validation and checked arithmetic operations to prevent negative values and arithmetic overflow.

Order items preserve the original product name and unit price at insertion time.

Order totals are derived from individual line totals rather than stored as redundant mutable values.

## Consequences

### Positive

- Exact arithmetic for cent-based amounts.
- Straightforward SQLite persistence.
- No floating-point rounding errors.
- Explicit domain invariants.
- Independent JVM unit testing.
- Historical prices remain unaffected by catalog changes.

### Negative

- Limited to the supported currency precision.
- Percentage-based discounts require explicit rounding rules.
- Refunds and negative adjustments require additional domain modeling.

## Validation

- Monetary arithmetic tests.
- Overflow and invalid input tests.
- Historical price preservation tests.
- Complete restaurant bill calculation tests.
- Order immutability tests.