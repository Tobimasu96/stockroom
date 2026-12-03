# Product model — Chapter 2, first increment

Status: a plain Java Product class and unit tests are implemented. Database persistence and product endpoints are not implemented yet.

A product describes something the retailer sells. For example, a notebook is a product; the number of notebooks currently in the warehouse is inventory.

## Product fields

| Field | Meaning | Rule or design status |
| --- | --- | --- |
| id | Internal database identity used to reference a product | Planned; not yet present in the Java class. Generation strategy and exact type to be chosen with the schema |
| sku | Stock keeping unit, a retailer's product code, such as NOTEBOOK-A5 | Required and nonblank; uniqueness, including archived products, remains to be enforced through persistence |
| name | Human-readable label, such as A5 Notebook | Required and nonblank; maximum length to be defined in the API contract |
| price | Current selling price in the retailer's single currency | GBP stored as BigDecimal at scale 2. Required and nonnegative; zero is allowed. Values must represent exact pennies, with no rounding. |
| active | Whether the product remains available for new business operations | Initially true; archive() sets it to false. Repeated calls leave it false and preserve other fields. Enforcement in business operations is planned |
| lowStockThreshold | Stock level used by the low-stock report and alerts | Each product has its own nonnegative integer threshold. Zero is allowed. Stock is low when available quantity is less than or equal to its threshold. Reporting and alerts are planned |

The Product constructor accepts SKU, name, price, and low-stock threshold. It rejects null or blank SKUs/names, null or negative prices, fractional pennies, and negative thresholds. Prices such as 4.5, 4.50, and 4.500 are stored as 4.50; 4.501 is rejected without rounding. GBP is the agreed currency; the class does not store a separate currency field. The [API draft](api-design.md#create-product) also specifies SKU format, field lengths, and value limits for public requests. The [update contract](api-design.md#update-a-product) keeps the SKU fixed. Persistence constraints will be defined when designing the schema.

## Example

| Field | Example value |
| --- | --- |
| id | 101 (illustrative API ID) |
| sku | NOTEBOOK-A5 |
| name | A5 Notebook |
| price | 4.50 GBP |
| active | true |
| lowStockThreshold | 5 |

The ID identifies the database record; the SKU identifies the item in the retailer's catalog. Different products may have the same name, but must have different SKUs.

## Inventory and history

Available quantity belongs to inventory, linked to the product. This separates catalog changes (name or price) from stock operations (receiving goods or placing orders). The existing diagram in `domain-model.md` describes the core relationships and proposes starting inventory at zero, with initial stock received through an audited adjustment. These inventory operations are not implemented yet. Stock uses whole units and must never become negative.

Archiving preserves a product so historical order lines can still reference it. Historical orders retain their own price snapshots even when the product's catalogue price changes. The [archive draft](api-design.md#archive-a-product) preserves stock quantities and keeps archived products readable. It rejects product edits and new orders for archived products. Existing orders can still be read and cancelled under the usual order state rules. The [stock adjustment draft](api-design.md#receive-or-adjust-stock) lets staff correct recorded quantities for archived products and reserves new deliveries for active products.

ADMIN manages product writes. The [permissions matrix](api-design.md#permissions-for-drafted-endpoints) lists access for each operation. The [OpenAPI contract](openapi.json) describes HTTP request and response DTOs.

## Persistence design

Use the [domain model](domain-model.md) and [architecture decision](decisions/001-architecture.md) when defining the database tables, relationships, and constraints.

## Small exercise

Describe one product you might sell using SKU, name, price, active, and lowStockThreshold. Then decide whether a second product may share its name and whether it may share its SKU. Explain where you would put its current quantity in the warehouse.

Official reading for the next schema step: [PostgreSQL tables](https://www.postgresql.org/docs/current/tutorial-table.html) and [constraints](https://www.postgresql.org/docs/current/ddl-constraints.html).
