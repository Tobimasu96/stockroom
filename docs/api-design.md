# API examples — Chapter 2

Status: proposed contract for review. These endpoints are not implemented. GBP is the agreed single currency. The [OpenAPI contract](openapi.json) describes the operations below. This document records the rules and worked examples behind it.

## Common behavior

- Base path: `/api/v1`.
- JSON request/response DTOs, never persistence entities or password hashes.
- Session authentication; cookie-authenticated writes require a valid CSRF token. Examples omit login/cookie/CSRF details until Chapter 4.
- Monetary values use Java `BigDecimal` and GBP. The server normalizes accepted unit prices to two decimal places without rounding. Line and order totals are calculated from the stored unit prices and quantities.
- Error responses follow the [shared error format](#shared-error-format).

## Shared error format

Each documented API error returns a JSON object with `Content-Type: application/json`. The HTTP status describes the broad outcome. The body describes the specific problem.

| Property | Required | Meaning |
| --- | --- | --- |
| `code` | Yes | Stable string for the problem. Clients can use it to choose how to handle the error. |
| `message` | Yes | String that explains the problem to the user. The wording can change. |
| `field` | When the error points to a specific request value | String naming the JSON field, URL parameter, or request header to fix. Use a zero-based index for a field in an array, such as `lines[1].quantity`. Omit `field` for an error that applies to the request as a whole. |

For example, an invalid second order quantity has a [field path in its response](examples/invalid-order-quantity-response.json). Reusing an idempotency key with different order details produces a [request-wide conflict](examples/idempotency-key-conflict-response.json). Each response describes one problem, even when several inputs could fail validation.

## Common input limits

- Resource IDs in the URL or JSON must be integers from `1` to `2,147,483,647`. URL IDs use decimal digits. An invalid ID returns `400 Bad Request` with code `INVALID_ID`. A valid ID with no matching resource follows the endpoint's `404` rule.
- JSON request bodies have a limit of **64 KiB (65,536 bytes)**. This limits how much JSON the server reads in a single request. A larger body returns `413 Content Too Large` with code `REQUEST_TOO_LARGE`. The order endpoint also checks the number of entries in `lines`.

### JSON request errors

Endpoints that take a JSON body expect a JSON object sent with `Content-Type: application/json`. Use the shared error format for the cases below.

| Situation | HTTP status | Code |
| --- | --- | --- |
| Required body is missing or empty, or the JSON has the wrong top-level shape | `400 Bad Request` | `INVALID_REQUEST_BODY` |
| A supplied body lacks `Content-Type` or declares a media type other than `application/json` | `415 Unsupported Media Type` | `UNSUPPORTED_MEDIA_TYPE` |
| Body declares JSON but has invalid JSON syntax | `400 Bad Request` | `MALFORMED_JSON` |
| A field is outside the set accepted by the operation | `400 Bad Request` | `UNKNOWN_FIELD` |

For a media type error, use `Content-Type` as the `field`. For an unknown field, use its name or path, such as `lines[0].price` when a client supplies its own price on the first order line. Recognized fields follow their endpoint's validation rules.

## Permissions for drafted endpoints

This proposal treats `ADMIN`, `STAFF`, and `VIEWER` as separate grants. `ADMIN` manages products. `STAFF` can look up products, adjust stock, and handle orders. `STAFF` and `VIEWER` can read the low-stock report.

| Operation | Endpoint | ADMIN | STAFF | VIEWER |
| --- | --- | --- | --- | --- |
| Create a product | `POST /api/v1/products` | Allowed | Denied | Denied |
| Look up a product | `GET /api/v1/products/{productId}` | Allowed | Allowed | Denied |
| List products | `GET /api/v1/products` | Allowed | Allowed | Denied |
| Update a product | `PATCH /api/v1/products/{productId}` | Allowed | Denied | Denied |
| Archive a product | `POST /api/v1/products/{productId}/archive` | Allowed | Denied | Denied |
| Adjust stock | `POST /api/v1/products/{productId}/stock-adjustments` | Denied | Allowed | Denied |
| Place an order | `POST /api/v1/orders` | Denied | Allowed | Denied |
| Look up an order | `GET /api/v1/orders/{orderId}` | Denied | Allowed | Denied |
| List orders | `GET /api/v1/orders` | Denied | Allowed | Denied |
| Cancel an order | `POST /api/v1/orders/{orderId}/cancellation` | Denied | Allowed | Denied |
| Fulfil an order | `POST /api/v1/orders/{orderId}/fulfilment` | Denied | Allowed | Denied |
| Read the low-stock report | `GET /api/v1/reports/low-stock` | Denied | Allowed | Allowed |

| Situation | HTTP status | Code |
| --- | --- | --- |
| Session is missing or expired | `401 Unauthorized` | `AUTHENTICATION_REQUIRED` |
| Signed-in account lacks permission for the operation | `403 Forbidden` | `INSUFFICIENT_ROLE` |
| An otherwise permitted cookie-authenticated write lacks a valid CSRF token | `403 Forbidden` | `INVALID_CSRF_TOKEN` |

Chapter 4 will implement and verify these security responses.

## Create product

`POST /api/v1/products`

```json
{
  "sku": "BOOK-RED",
  "name": "Red Book",
  "price": 2.50,
  "lowStockThreshold": 5
}
```

The [Red Notebook request](examples/create-product-request.json) is a reusable JSON body for this endpoint. Use it to try product creation once the endpoint is implemented in Chapter 3.

The proposed contract requires all four fields on creation. Each invalid value returns `400 Bad Request` with the code below and the field name.

| Field | Accepted values | Error code |
| --- | --- | --- |
| `sku` | 1 to 64 ASCII characters. Starts with an uppercase letter or digit. The remaining characters can also include hyphens and underscores. Store the submitted SKU as written. | `INVALID_SKU` |
| `name` | 1 to 120 Unicode code points with at least one non-whitespace character. | `INVALID_PRODUCT_NAME` |
| `price` | JSON number from `0.00` to `999,999.99` GBP, inclusive, representing a whole number of pennies. This limit applies to a unit price. | `INVALID_PRICE` |
| `lowStockThreshold` | Integer from `0` to `2,147,483,647`. | `INVALID_LOW_STOCK_THRESHOLD` |

The SKU must be unique across active and archived products.

A price of `4.500` is accepted and stored as `4.50`.

Success: `201 Created`, `Location: /api/v1/products/101`, and:

```json
{
  "id": 101,
  "sku": "BOOK-RED",
  "name": "Red Book",
  "price": 2.50,
  "active": true,
  "lowStockThreshold": 5
}
```

Proposed initialization: create the product and its zero-quantity inventory record atomically. Initial goods are received via audited stock adjustments. Duplicate SKU returns 409; invalid fields return 400. JSON numeric formatting does not guarantee trailing zeros; 2.5 and 2.50 represent the same monetary value.

### Fractional penny error

If the request above sends `"price": 4.501`, the proposed response is `400 Bad Request` with this JSON body.

```json
{
  "code": "INVALID_PRICE",
  "field": "price",
  "message": "Price must be a whole number of pennies."
}
```

### Duplicate SKU error

If a product already uses `BOOK-RED`, the proposed response to another create request with that SKU is `409 Conflict`. Archived products still reserve their SKUs.

```json
{
  "code": "DUPLICATE_SKU",
  "field": "sku",
  "message": "A product with this SKU already exists."
}
```

## Look up a product

`GET /api/v1/products/{productId}` takes the product ID from the URL. For example, `GET /api/v1/products/101` looks up the Red Book. Send the request with an empty body.

The proposed success response is `200 OK` with the current product in the same JSON shape as the [create product response](#create-product). An archived product is still readable by `ADMIN` and `STAFF` and returns `"active": false`.

An ID in the wrong format returns `400 Bad Request`. A valid ID with no matching product returns `404 Not Found` with code `PRODUCT_NOT_FOUND`. The session and role checks follow the [permissions table](#permissions-for-drafted-endpoints).

## List products

`GET /api/v1/products?page=1&size=2` requests the second page with up to two products. Supply `page` and `size` as URL query parameters and send an empty request body.

| Parameter | Allowed values | Default |
| --- | --- | --- |
| `page` | Integer from `0` to `2,147,483,647`. Page `0` is the first page. | `0` |
| `size` | Integer from `1` to `100`. | `20` |
| `active` | `true` selects active products. `false` selects archived products. | Both when omitted |

`GET /api/v1/products?active=false&page=0&size=2` asks for the first page of archived products. The server selects products that match `active`, sorts those products by ascending ID, then takes the requested page. `hasNext` is based on the matching products.

A `200 OK` response contains `items` (an array of products in the [product lookup shape](#look-up-a-product)), the requested `page` and `size` after defaults are applied, and the boolean `hasNext`. A request with no matching products or a page beyond the results returns an empty `items` array and `hasNext: false`.

With five products ordered by ID from `101` through `105`, `GET /api/v1/products?page=2&size=2` returns a [last page with one product](examples/product-list-last-page-response.json). The response keeps `size: 2` because it reports the requested page size. `hasNext: false` indicates that this page contains the final result.

Invalid `page` or `size` values return `400 Bad Request` with code `INVALID_PAGINATION`. An `active` value other than `true` or `false` returns `400 Bad Request` with code `INVALID_ACTIVE_FILTER`. The session and role checks follow the [permissions table](#permissions-for-drafted-endpoints).

## Update a product

`PATCH /api/v1/products/{productId}` takes the product ID from the URL and the changes from a JSON object. For example, send the [price update request](examples/update-product-price-request.json) to `PATCH /api/v1/products/105` to set the Red Notebook's price to `4.75`.

The proposed editable fields are `name`, `price`, and `lowStockThreshold`. Include at least one of them. Each supplied value follows the [create product validation rules](#create-product). Omitted fields keep their current values. The SKU stays fixed, and archiving has a separate operation. All supplied changes apply together after validation.

Success returns `200 OK` with the updated product in the [product lookup shape](#look-up-a-product). Existing order lines retain their stored prices.

An empty update object returns `400 Bad Request` with `INVALID_REQUEST_BODY`. An unsupported field follows the [unknown field rule](#json-request-errors). Supplying `null` for an editable field returns its [field validation code](#create-product), as does supplying a [price with fractional pennies](#fractional-penny-error). A malformed ID returns `400`, and a valid ID with no matching product returns `404` with code `PRODUCT_NOT_FOUND`. Session and role checks follow the [permissions table](#permissions-for-drafted-endpoints).

An update to an archived product returns `409 Conflict` with code `PRODUCT_ARCHIVED`.

## Archive a product

`POST /api/v1/products/{productId}/archive` takes the product ID from the URL and has an empty request body. For example, `POST /api/v1/products/105/archive` archives the Red Notebook.

Success returns `200 OK` with the [product representation](#look-up-a-product) and `"active": false`. Repeating the request for an already archived product also returns `200 OK` with `"active": false`. Archiving preserves the product, its SKU, its other details, its stock quantity, and its order history.

A malformed ID returns `400 Bad Request`. A valid ID with no matching product returns `404 Not Found` with code `PRODUCT_NOT_FOUND`. Session and role checks follow the [permissions table](#permissions-for-drafted-endpoints).

Archived products stay readable. They are unavailable for new orders. Existing orders remain readable, and cancelling an eligible existing order still restores stock to the archived product.

## Receive or adjust stock

`POST /api/v1/products/101/stock-adjustments`

Header: `Idempotency-Key: red-book-stock-receipt-001`

```json
{
  "quantityChange": 10,
  "reason": "STOCK_RECEIVED"
}
```

Success: proposed `201 Created` with the created movement:

```json
{
  "id": 501,
  "productId": 101,
  "quantityChange": 10,
  "reason": "STOCK_RECEIVED",
  "actorId": 7,
  "occurredAt": "2026-10-02T10:00:00Z"
}
```

The server derives the actor and UTC timestamp. The inventory update, movement creation, and saved retry result share a transaction. The draft offers two reasons for a manual stock adjustment.

| Reason | Quantity change | Allowed products |
| --- | --- | --- |
| `STOCK_RECEIVED` | Integer from `1` to `2,147,483,647` for a new delivery | Active products |
| `STOCK_CORRECTION` | Nonzero integer from `-2,147,483,647` to `2,147,483,647`, to match a stock count | Active and archived products |

A correction changes the recorded inventory and keeps the product's current active or archived state. If the archived Red Notebook shows `3` units and staff count `2` on the shelf, send this [stock correction request](examples/archived-stock-correction-request.json) to `POST /api/v1/products/105/stock-adjustments` to record the difference.

An unsupported reason or an invalid quantity change returns `400 Bad Request` with code `INVALID_STOCK_ADJUSTMENT`. A valid ID with no matching product returns `404 Not Found` with code `PRODUCT_NOT_FOUND`. Receiving a new delivery for an archived product returns `409 Conflict` with code `PRODUCT_ARCHIVED`. An adjustment that would leave inventory below zero returns `409 Conflict` with code `INSUFFICIENT_STOCK`. One that would raise inventory above `2,147,483,647` returns `409` with code `STOCK_LIMIT_EXCEEDED`.

### Stock adjustment retries

Send exactly one `Idempotency-Key` header using the [same format as order placement](#place-order). A missing, repeated, or invalid header returns `400 Bad Request` with code `INVALID_IDEMPOTENCY_KEY` and field `Idempotency-Key`. Stockroom scopes the key to the signed-in staff account and the stock adjustment operation, separately from the same account's order keys.

Use the same [four-day retry window](#retry-window), measured from the first successful save. Within that window, a matching retry has the same product ID, `quantityChange`, and `reason`. It returns the original `201 Created` response and movement, including when matching requests arrive concurrently. Reusing an unexpired key with a different product ID, quantity change, or reason returns `409 Conflict` with code `IDEMPOTENCY_KEY_CONFLICT`. At or after expiry, the server treats the submission as a new stock adjustment request.

## Place order

`POST /api/v1/orders`

Header: `Idempotency-Key: red-book-order-001`

Send exactly one `Idempotency-Key` header. Its value must contain 1 to 128 characters drawn from ASCII letters (`A`–`Z`, `a`–`z`), digits (`0`–`9`), hyphens (`-`), and underscores (`_`). Keys are case sensitive, so `Order-001` and `order-001` identify different requests within the same staff account.

```json
{
  "lines": [
    { "productId": 101, "quantity": 4 }
  ]
}
```

The proposed request must include a `lines` array with **1 to 200 entries**. This allows an order to cover all 150 products in the example catalogue while keeping the maximum request workload predictable. Count the entries as submitted, before any handling of duplicate product IDs or stock lookups. Each entry supplies a product ID and a positive integer quantity. An order for two units of each of 150 products uses 150 lines and requests 300 units.

Validate every submitted quantity before combining lines. If the same product ID appears more than once, add its quantities and keep one order line for that product. List the combined lines in the order their product IDs first appeared. Both submitted and combined quantities must fit the range `1` to `2,147,483,647`.

The [duplicate-lines request](examples/place-order-duplicate-lines-request.json) asks for `2` and `3` units of the Red Book on separate lines. Stockroom checks stock for the combined `5` units and saves one line with one unit price snapshot on success. If only `4` units are available, the whole request fails with `409 Conflict` and code `INSUFFICIENT_STOCK`.

The server looks up and snapshots current prices. Success: proposed `201 Created`, `Location: /api/v1/orders/1001`, and:

```json
{
  "id": 1001,
  "status": "PLACED",
  "currency": "GBP",
  "createdAt": "2026-10-02T10:05:00Z",
  "lines": [
    {
      "productId": 101,
      "quantity": 4,
      "unitPrice": 2.50,
      "lineTotal": 10.00
    }
  ],
  "total": 10.00
}
```

Ten available books become six. Order, lines, price snapshots, stock, movements, idempotency result, and applicable outbox events commit together or all roll back.

| Situation | Proposed response |
| --- | --- |
| Missing `lines`, a value other than an array, or a count outside 1 to 200 | 400 with code `INVALID_ORDER_LINES` and field `lines` |
| Submitted quantity is noninteger or outside the allowed range | 400 with code `INVALID_QUANTITY` and a field path such as `lines[1].quantity` |
| Combined quantity exceeds the allowed range | 400 with code `INVALID_QUANTITY` and field `lines` |
| Missing, repeated, or invalid `Idempotency-Key` header | 400 with code `INVALID_IDEMPOTENCY_KEY` and field `Idempotency-Key` |
| Referenced product missing | 404 with code `PRODUCT_NOT_FOUND` |
| Insufficient stock | 409 with code `INSUFFICIENT_STOCK` |
| Archived product | 409 with code `PRODUCT_ARCHIVED` |
| Same account and unexpired key with the same combined quantity for every product, including concurrent retries | Original order; proposed replay status 201 |
| Same account and unexpired key with a different product or combined quantity | 409 with code `IDEMPOTENCY_KEY_CONFLICT` |
| Same account and key at or after expiry | Processed as a new order request |

If the second order line has a quantity of `0`, the proposed response is `400 Bad Request` with the [invalid quantity response body](examples/invalid-order-quantity-response.json). The field path `lines[1].quantity` points to the quantity in the second item because array positions start at zero.

If the second order line references product `999` and that product does not exist, the proposed response is `404 Not Found` with the [missing product response body](examples/order-product-not-found-response.json). The field path `lines[1].productId` points to the product ID in the second item.

If the second line requests two units of product `102` and only one is available, the proposed response is `409 Conflict` with the [insufficient stock response body](examples/insufficient-stock-response.json). The entire order fails and stock levels stay the same for every product in the request.

If the client uses `red-book-order-001` to order four books and sends the same key with a quantity of five before it expires, the proposed response is `409 Conflict` with the [idempotency key conflict response body](examples/idempotency-key-conflict-response.json). The original order and stock levels stay as they were after the first request.

### Compare requests that reuse a key

Stockroom looks up a key using the signed-in staff account's ID and the `Idempotency-Key` header together. Two staff accounts can each use `order-001` for separate orders. Signing in again as the same staff account still allows a retry to find that account's original order.

Validate the submitted order lines and combine duplicate product IDs before comparing requests. Two valid requests match when they contain the same product IDs with the same combined quantity for each. This comparison treats split lines and reordered lines as equivalent.

For example, after a successful order using the [duplicate-lines request](examples/place-order-duplicate-lines-request.json), a retry before expiry with the same key and one line for `5` units of product `101` returns the original `201 Created` response and `Location`. Stock is deducted once. Reusing the unexpired key for `6` units returns `409 Conflict`.

### Retry window

The key expires **four days (96 hours)** after the order is successfully saved. Retries leave the original expiry time in place. An order saved Friday at `10:00 UTC` can be replayed until Tuesday at `10:00 UTC`, exclusive. Starting at that exact time the server treats the key as available for a new order. The existing order remains in order history.

Clients keep the key and request details so they can retry after a connection failure. After expiry, check order history before resending a request whose outcome is uncertain, since resending could place a second order.

## Look up an order

`GET /api/v1/orders/{orderId}` takes the order ID from the URL and has an empty request body. For example, `GET /api/v1/orders/1001` follows the `Location` returned when the order was placed.

Success returns `200 OK` in the [place order response shape](#place-order), with the order's current status. Each line still shows its stored unit price, including when the product's catalogue price changes or the product is archived. Line totals and the order total use those stored prices.

A malformed ID returns `400 Bad Request`. A valid ID with no matching order returns `404 Not Found` with code `ORDER_NOT_FOUND`. Session and role checks follow the [permissions table](#permissions-for-drafted-endpoints).

## List orders

`GET /api/v1/orders?status=PLACED&page=0&size=20` requests the first page of orders that are still placed. The request uses URL query parameters and has an empty body. The optional `status` filter accepts `PLACED`, `FULFILLED`, or `CANCELLED`. Omit it to see orders in all three states.

The list filters by status first, sorts by `createdAt` from newest to oldest and then by descending order ID when timestamps match, and takes the requested page. `page`, `size`, and `hasNext` follow the [product list rules](#list-products), including the same defaults and size limit. An empty result returns `200 OK` with an empty `items` array and `hasNext: false`.

Each item contains `id`, `status`, `createdAt`, `currency`, and the order `total` calculated from stored prices. Use [order lookup](#look-up-an-order) for the individual lines. Invalid `status` returns `400 Bad Request` with code `INVALID_ORDER_STATUS`. Invalid `page` or `size` returns `400` with code `INVALID_PAGINATION`. Session and role checks follow the [permissions table](#permissions-for-drafted-endpoints).

## Cancel or fulfil order

- `POST /api/v1/orders/1001/cancellation` has no request body.
- `POST /api/v1/orders/1001/fulfilment` has no request body.

The proposed success response is `200 OK` with the [order representation](#look-up-an-order) and its updated status. Only `PLACED` may transition to `CANCELLED` or `FULFILLED`. Cancelling restores every line's stock once and records movements. Fulfilling completes the order using the stock already deducted at placement. Repeating a successful cancellation or fulfilment returns `200 OK` with the order in that same final state.

A malformed order ID returns `400 Bad Request`. A valid ID with no matching order returns `404 Not Found` with code `ORDER_NOT_FOUND`. Trying to fulfil a cancelled order or cancel a fulfilled order returns `409 Conflict` with code `INVALID_ORDER_TRANSITION`. See the [cancelled order fulfilment error](examples/invalid-order-transition-response.json) for an example.

Serialize concurrent fulfilment/cancellation so only one valid terminal state wins. Status, stock changes, and audit history are transactional.

## Low-stock report

`GET /api/v1/reports/low-stock` returns active products whose `availableQuantity` is less than or equal to their own `lowStockThreshold`. For example, an active Red Notebook with a threshold of `5` appears when `5` units are available. The report sorts by available quantity from lowest to highest and then by ascending product ID when quantities match.

The request body is empty. The optional `page` and `size` parameters follow the [product list rules](#list-products). Success returns `200 OK` with `items`, `page`, `size`, and `hasNext`. Each item contains `productId`, `sku`, `name`, `availableQuantity`, and `lowStockThreshold`. When the requested page has no matches, `items` is empty and `hasNext` is `false`.

Invalid `page` or `size` values return `400 Bad Request` with code `INVALID_PAGINATION`. Session and role checks follow the [permissions table](#permissions-for-drafted-endpoints).

## Contract maintenance

Keep the OpenAPI contract aligned with these examples, input limits, permissions, and error codes as endpoints are implemented.

Official learning resource: [MDN HTTP overview](https://developer.mozilla.org/en-US/docs/Web/HTTP/Overview). Exercise: compare the create-product and create-order payloads; explain why the order request should not accept a client-selected unit price.
