# Domain model — Chapter 2

Status: planned schema design for the five core business records and their relationships, building on `product-model.md`. Plain Java Product, Order, OrderStatus, and OrderLine classes and associated unit tests are present; database persistence and business endpoints are not. The [API draft](api-design.md#common-input-limits) proposes public ID, field, and unit-price limits. PostgreSQL types and precision will be selected during schema design.

## Current Java behavior

- Order's `calculateTotal()` accumulates each stored OrderLine's `calculatedTotal()` using BigDecimal, so totals use snapshot prices rather than Product catalog prices. The retained multi-line test uses differing catalog and snapshot prices to check both accumulation and price selection. The redundant equal-price total test was removed. On 24 November 2026, the learner reported a successful full run of 49 tests: 19 Product, 14 OrderLine, 15 Order, and 1 startup test. This run was not independently executed by Codex.

- Order starts PLACED. `fulfill()` and `cancel()` only accept PLACED; other transitions throw IllegalStateException and preserve the status. These methods do not change stock or provide concurrency protection.
- OrderLine accepts a BigDecimal unit-price snapshot and a positive integer quantity. It rejects null/negative prices and fractional pennies, normalizes accepted prices to scale 2, and allows zero price. Getters expose both stored values; `calculatedTotal()` multiplies the stored snapshot by the stored quantity.
- OrderLine requires a non-null Product as its first constructor argument, stores that reference, and exposes it through `getProduct()`. Its price snapshot remains a separate constructor argument. Order now holds a list of OrderLines; OrderLine has no back-reference to Order. Database relationships and transactional behavior below remain planned.
- Order requires a non-null, nonempty list containing no null elements. The constructor checks that the list exists, copies it into an `ArrayList`, and then validates the copy's contents. This also accepts valid lists created with `List.of(...)`. `getLines()` returns a separate copy. Both copies retain references to the same OrderLine objects.
- On 23 November 2026, the learner reported a successful full Maven test run of 39 tests (19 Product, 7 Order, 12 OrderLine, 1 startup).
- Product-association work added `rejectsNullProduct()` and `storesProduct()`, bringing OrderLineTest to 14 tests. The learner subsequently reported a successful full run of 41 tests. Both product-reference practice exercises produced their expected output according to the learner.
- On 24 November 2026, source inspection confirmed 13 Order tests covering transitions, constructor guards, line storage, and constructor/getter defensive copies. The learner reported BUILD SUCCESS for the full suite with 47 tests and zero failures or errors: 19 Product, 14 OrderLine, 13 Order, and 1 startup test. Codex did not independently run these tests. Both list exercises and both list-copy exercises produced their expected output according to the learner. Chapter 2 remains incomplete.

## Records and relationships

On 25 November 2026, Codex ran the full Maven test suite offline. All 47 tests passed (19 Product, 13 OrderLine, 14 Order, and 1 startup), with zero failures, errors, or skips. Two redundant tests were removed. The remaining tests cover the stored snapshot price, totals based on snapshot prices, and line storage through both the defensive copy and `List.of(...)` cases.

```mermaid
erDiagram
    PRODUCT ||--|| INVENTORY : has
    PRODUCT ||--o{ STOCK_MOVEMENT : records
    PRODUCT ||--o{ ORDER_LINE : appears_in
    ORDER ||--|{ ORDER_LINE : contains
    ORDER o|--o{ STOCK_MOVEMENT : causes

    PRODUCT {
        identifier id PK
        string sku UK
        string name
        decimal price
        boolean active
        integer low_stock_threshold
    }
    INVENTORY {
        identifier product_id PK,FK
        integer available_quantity
    }
    STOCK_MOVEMENT {
        identifier id PK
        identifier product_id FK
        identifier order_id FK "optional for manual adjustments"
        integer quantity_change
        string reason
        identifier actor_id
        timestamp occurred_at
    }
    ORDER {
        identifier id PK
        string status
        identifier placed_by
        timestamp created_at
    }
    ORDER_LINE {
        identifier id PK
        identifier order_id FK
        identifier product_id FK
        integer quantity
        decimal unit_price_snapshot
    }
```

`PK` means primary key: the identity of a record. `FK` means foreign key: a reference to another record. `UK` marks the unique SKU. Identifier and decimal types are conceptual here; exact PostgreSQL types will be chosen before migrations.

Each product has exactly one inventory record. A product may have no movements yet, or many; it may appear in many order lines. Each order has at least one line, and each line belongs to exactly one order and one product. An order may cause multiple stock movements. A manual stock receipt has no associated order. Actors will reference accounts once the security/account model is designed; timestamps are UTC.

## Red Book example

| Product field | Value |
| --- | --- |
| SKU | BOOK-RED |
| Name | Red Book |
| Price | 2.50 GBP |
| Active | true |
| Low-stock threshold | 5 |

Starting from 20 available books, receiving 10 creates a +10 movement and raises stock to 30. Placing an order for four creates an order line with quantity 4 and unit-price snapshot 2.50, a -4 movement, and available stock of 26. The line total is 10.00. Changing the catalog price later does not change this order line.

The example assumes the initial 20 books were received earlier. In the proposed implementation, inventory starts at zero and initial stock is received through an audited adjustment, so movement history explains the full balance.

Each product has its own nonnegative integer low-stock threshold; zero is allowed. The agreed low-stock rule is `available_quantity <= low_stock_threshold`, including equality. For this Red Book, quantities of 5 or less count as low stock. The Java Product class validates and stores the threshold; inventory persistence, low-stock reports, and alerts remain planned.

## Order lifecycle

```mermaid
stateDiagram-v2
    [*] --> PLACED: Create order and deduct stock
    PLACED --> FULFILLED: Complete order; no further deduction
    PLACED --> CANCELLED: Restore stock once
```

FULFILLED and CANCELLED are terminal states. A fulfilled order cannot be cancelled; returns are outside scope. A repeated cancellation must not restore stock again. The [API contract](api-design.md#cancel-or-fulfil-order) returns the already cancelled order with HTTP 200.

If the Red Book order above is cancelled, stock returns from 26 to 30 and a +4 cancellation movement is recorded. A second cancellation leaves stock at 30 and creates no second restoration movement. The order and its lines remain in history.

## Transaction and concurrency rules

- Order creation validates every line and commits inventory updates, movements, order, price snapshots, idempotency result, and any outbox events together. Failure rolls all of them back.
- Lock inventory rows in stable product-ID order or use an equivalent safe database strategy. Stock cannot become negative, even when concurrent orders compete for the last unit.
- Cancellation commits its status transition, inventory restoration, movements, and applicable outbox events together. Serialize conflicting transitions so fulfilment/cancellation produces one valid final state.
- Enforce SKU uniqueness, nonnegative inventory, positive line quantities, foreign keys, and valid statuses in PostgreSQL as well as appropriate service validation. Creating an order with at least one line requires transactional service validation.
- Order placement and manual stock adjustments use separate idempotency keys for each staff account and operation. Database uniqueness within that scope coordinates concurrent retries. A successful operation establishes a retry window of 96 hours. When the key expires, it can be reused for a new request and the existing order or movement stays in history.
- Repeated valid order requests with the same unexpired key match by combined quantities per product. Repeated valid stock adjustments match by product ID, quantity change, and reason. Matching retries return the saved result. Changing any value used in the comparison results in a conflict. A manual adjustment commits its inventory change, movement, and saved result together.
- Archive products instead of deleting records referenced by history.

The diagram covers core business data only. Account roles, state-transition audit history, idempotency, outbox events, and local notifications need additional records as the complete schema is developed. The [order contract](api-design.md#place-order) validates submitted quantities, then combines quantities per product before stock validation and persistence. Submitted and combined quantities must fit the allowed range.

## API contract and implementation

The [OpenAPI contract](openapi.json) records endpoint inputs, outputs, permissions, and failure responses. The [architecture decision](decisions/001-architecture.md) records how the planned application and database work together. The Java Product class implements input validation, exact-penny price normalization, threshold storage, and repeatable archiving that preserves its other fields. The database constraints, transactional operations, migrations, and business endpoints described here remain unimplemented.

Exercise: trace an order containing a Red Book and a Blue Pen through this diagram. Explain which records change if the pen has insufficient stock. The expected invariant is that the whole order fails without changing either product's stock.
