# ADR 0010 — Order customization, discounts and receipt identity

## Context
Restaurant operators need to edit individual units of grouped menu items, attach notes, add one-off products, apply discretionary discounts and configure the restaurant receipt header without modifying the catalog.

## Decision
Keep catalog entries independent from immutable order snapshots. Add a note and customized marker to each line. Editing one unit of a grouped line splits it; customized lines are never merged by catalog additions. A free item uses a generated identifier and exists only within an order. Quantity controls on a personalized line affect that variant.

Store one nonnegative fixed discount in integer cents per order. The billing engine computes subtotal minus discount and rejects a discount exceeding the subtotal. Do not silently clamp discounts or model them as negative products. Reject edits that invalidate an existing discount; operators can reduce or remove the discount first.

Migrate schema v2 to v3 transactionally via ADD COLUMN with safe defaults. Keep existing order IDs, lifecycle states, snapshots and print signatures. Extend logical backup format to v2/schema v3 while accepting v1/schema v2 backups with default new fields. Restore validation includes discount bounds. Export notes and discounts in CSV, with discounts represented once per order.

Use a local printer preference for the restaurant header. It is editable both in printer settings and independently through Maintenance. Apply the existing sanitization and ESC/POS wrapping logic. Include notes and discounts in repeat-attempt fingerprints, maintaining unchanged legacy signatures; changing only the header does not override repeat protection.

## Consequences
- Historical and current orders preserve exact unit prices, notes and discounts.
- Free items are not catalog entries; customized rows remain individually editable.
- More rows may be displayed in the billing UI; tablet usability must be tested.
- No percent discounts or combinations in this increment.
- Operational backups do not include local table/printer/header preferences. New backups require an updated app.
- Printing remains non-fiscal, with uncertain physical delivery and no automatic retries.

## Validation
Domain split, merge isolation, exact discounts, receipt output, signature changes, backward-compatible backup decoding, migration, persistence, archive and backup round trip. Device and hardware acceptance remain required.
