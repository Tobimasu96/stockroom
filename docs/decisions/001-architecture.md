# 001 Stockroom application architecture

## Status

Accepted for the Stockroom design.

## Context

Stockroom manages products, inventory, and orders. An order can affect several products at once. If one line fails or two orders compete for the same units, Stockroom needs a way to protect inventory and keep the order, its prices, and its stock changes consistent.

## Decision

Build one Java and Spring Boot application with PostgreSQL. Organize the application by feature, with controller, service, and repository boundaries where needed. Controllers handle HTTP requests and DTOs. Services enforce business rules and own transaction boundaries. Repositories access PostgreSQL. Flyway manages database migrations.

Place an order and update its inventory in one PostgreSQL transaction. Commit the order, price snapshots, stock movements, inventory changes, idempotency result, and applicable outbox events together. Use database constraints and transactional concurrency control to protect stock and coordinate retries. Process committed outbox events with a scheduled worker in the same application.

## Consequences

The service can validate every order line and roll back all changes if any line fails. One application and one database also keep the local environment small. The feature boundaries matter because these features share a deployment. Integration tests against PostgreSQL will verify database constraints, rollback, and concurrent order behavior.

The [architecture diagrams](../architecture.md) show the request flow and transaction boundary. The [domain model](../domain-model.md) describes the relationships and stock invariants.
