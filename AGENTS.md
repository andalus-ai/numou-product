# Repository guidance

## Mission
Maintain Product as Numou's reusable, channel-neutral product identity and definition capability. Do not turn this repository into ecommerce, POS, inventory, pricing, order, or catalog-channel logic.

## Before changing code
1. Read `README.md` and `docs/PRODUCT-CAPABILITY-CONTRACT.md`.
2. Inspect the actual module/build layout before assuming a module or framework exists.
3. Search for existing domain types and ports before adding new ones. Avoid parallel canonical Product models.
4. Preserve the documented aggregate boundaries and bounded-context naming rules.

## Design rules
- Keep the domain pure Java and independent of Quarkus, Hibernate, Kafka, Jackson, Mutiny, and persistence adapters.
- Keep domain logic in aggregates/value objects; keep orchestration in application handlers; keep persistence and messaging implementations in adapters.
- Reference other aggregates by IDs. Do not create cross-aggregate object graphs.
- Keep tenant resolution, authorization, persistence concerns, and transport metadata outside the pure domain.
- Keep price, promotion, tax, inventory, warehouse, customer, supplier, order, payment, and channel listing behavior in their owning capabilities.
- Use stable IDs and explicit schema/version compatibility for APIs and events.
- Prefer immutable value objects and defensive copies for collections.
- Enforce uniqueness atomically at persistence boundaries; an `existsBy...` check alone is not a concurrency guarantee.
- Never publish integration events before the owning transaction commits. Use an outbox when durable delivery is required.

## Testing
- Add tests for both valid and invalid transitions and boundary conditions.
- Add architecture tests for domain purity and forbidden dependencies.
- Add concurrency/tenant integration tests when persistence is present.
- Run the repository's actual build and tests; report exact commands and outcomes.
- Do not claim CI, compilation, or tests passed unless verified.

## Change management
- Make one coherent milestone per pull request.
- For domain-semantic changes, add/update an ADR in `docs/adr/`.
- Update README and capability contract when public boundaries or supported modules change.
- Avoid broad unrelated refactors and do not silently change lifecycle semantics.
