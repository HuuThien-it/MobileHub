# MobileHub – Thiện FR-05–FR-11 · DR05 implementation on Salespoint 10.1.0

Baseline: `integration/review-2026-12-28`, `e62d7ffbedf94a9afba990a6dc47ac495eae4671` (PR #24 and #32 ancestors). Design source: Drive G08-DES v0.8 SP11/DR05, UML-04P2, 04C1/04C2, 06B, 11 TH-DR05 v0.3.1. **Design SP11 ≠ implementation/runtime SP10.1.0**; SP11 remains NOT RUN. POM, StoreLock, account, catalog, HistoryService/HistoryController and history UI unchanged.

## Gap → solution
| Decision | Baseline gap | Implementation |
|---|---|---|
| DEC-02 | Server role access existed; CartService did not check role on its direct methods | STAFF required by cart mutation, quote, confirmation; MANAGER required by receipt; existing security and catalog retained. |
| DEC-04 | Quote had only id, lines and total; requestId = quoteId was the only association | Cart UUID/revision, server quote contains stable account ID, session, cart ID/revision, immutable lines including SKU, price/name/qty/total. Controller accepts independent quoteId/requestId; old form fallback remains. Never accepts client-supplied prices or quote lines. Recheck product and actual inventory inside shared lock. Inactive items removed on cart view and quote invalidated. |
| DEC-05/F04 | Sale request persisted fingerprint, but Quote consumption and actor/session binding were not separate. Receipt replay re-read current stock. | Existing SaleRequest and StockReceipt act as committed request registries for SALE and REPLENISH separately. Unique stable actor ID + requestId, unique SaleRequest.quoteId, same key/same verified payload replays old result; other key for consumed Quote rejected. StockReceipt has independent receipt ID, request ID, resultingQuantity at commit. No second database lock; existing StoreLock acquired before domain reads/writes. |
| F06 | Salespoint OrderLine stored name/price/quantity but no SKU | Insert-only OrderLineSnapshot stores all five historical fields keyed by actual Salespoint OrderLine.getId(), plus orderId/productId. Complete order, listener, snapshots and SaleRequest in one transaction; DB PK prevents duplicates and snapshot reader checks exact coverage. |
| Response/cleanup | Session clear by quote ID only; generic DB failure message could imply rollback | Pending original command retained in same session before DB call. Unknown transaction result: lookup committed key in new read transaction, otherwise retry same command. No new HTTP sale while unresolved. Successful cleanup uses cart identity/revision after commit only; replay never clears new cart. If cleanup fails, committed order still returned; consumed quote kept for unchanged cart. |

## Contracts for Nhân (FR-12, ownership remains with Nhân)

- In `vn.edu.qnu.mobilehub.sales.snapshot`: `OrderLineSnapshot` immutable entity, `OrderLineSnapshotRepository.findByOrderId(String orderId)` read-only lookup, `OrderLineSnapshotReader.readCompleted(Order order)` validated immutable DTO list.
- Reader is **not** an authorization endpoint. In HistoryService, **first** resolve authenticated actor and check MANAGER/STAFF ownership and COMPLETED as currently done. Load order and call reader within the existing read-only transaction. Return `Line(lineId, productId, sku, name, unitPrice, quantity, subtotal)`. Prices are integer VND at sale time; subtotal is quantity × unit price (SP10.1 OrderLine.getPrice() is line total, not unit price).
- Reader checks exact line ID coverage (no missing or excess rows), compares names/product IDs/quantity/line totals against saved Salespoint OrderLine, and returns a clear BusinessException for missing/inconsistent snapshot, including legacy COMPLETED orders. It never queries the current catalog. No fallback to current SKU, name, price, or generated values. HistoryService/list/detail and history templates **not wired to this contract yet**: Nhân to integrate and review legacy handling; do not claim FR-12 snapshot UI accepted.
- Mlô: unchanged ProductService / MobileProduct / StoreLock. Continue using same DB guard for create/update/discontinue/reactivate and create unique zero inventory item only when adding product. Missing inventory in sale/receipt is an explicit data error.
- Existing Nhân/Mlô regression **fixture call sites only** adapted to new actor/session/cart API so all prior assertions run; no change to their production code or assertions. Review these call sites together.

## Data & migration

Use H2 file-copy/isolated QA database only. The current configuration uses Hibernate ddl-auto=update. New table and nullable columns preserve existing rows; no data backfill. For MySQL 8, `database/migrations/20270102-sales-integrity-mysql.sql` is a **manual, unexecuted** additive proposal for the exact prior schema (including FK and integrity checks); verify physical schema and backup before DBA applies it. Do not apply twice if Hibernate already created it; use schema inspection. The baseline physical dump and ERD remain historical evidence, not new schema. Fresh Hibernate-created schema uses PK/unique constraints and writer/reader invariant checks; explicit MySQL migration adds FKs/check.

Legacy COMPLETED orders lack snapshot: report error via reader, retain full saved order and receipt metadata. SaleRequest rows from old versions cannot verify session/cart binding; fail closed on replay instead of inventing binding. StockReceipt rows without resultingQuantity fail closed on replay; never return today's stock as yesterday's result. Existing receipt IDs were also their request IDs; their display continues unchanged. New receipt ID and request ID are separate; two distinct actors can use the same request key, and SALE/REPLENISH registries are separate operations. New records use stable account ID (actor username also retained for display and legacy detection). Session is represented by a SHA-256 fingerprint at rest, not raw session token.

Stop writers before migration and use read-only diagnostics in proposed SQL. Only backfill from separately reviewed contemporaneous evidence of exact line identity and value; otherwise preserve legacy gap. Never infer missing SKU from today's Catalog. No group/production DB change. Keep SP 10.1.0, Java 21, Spring Boot 3.5.6.

## Behavioral boundaries
- Checkout confirmation uses server-side quote stored in session; no quote reconstructed from client. UI uses quote ID as the default initial request key for compatibility; endpoints/service support distinct request keys as required by F04. A consumed Quote with a different key is rejected (not recorded as a second order); repeat the original key for original result. Simulation failures do not commit a request record. Transaction unknown is conservative; known business rejection has its own error, unknown persistence/commit exceptions do not assert rollback.
- HTTP session is single-process as in original modular monolith. Quote/cart and pending commands are session state, not durable cross-session storage. Loss/expiry of session is not authorization to replay a previous session; admin reconciliation may be required. No distributed session support or real payment introduced.
- Shared pessimistic database lock is still only StoreLock/StoreMutex. Session monitor protects cart state only. Salespoint InventoryOrderEventListener remains the sole stock decrement path.
- No MySQL runtime evidence unless explicitly recorded from isolated MySQL test. SP11 runtime NOT RUN.

## Verified evidence (02 Jan 2027, ICT)

Exact command, with full Temurin 21.0.13.1+2 JDK and Maven wrapper 3.9.9:

    ./mvnw -B clean verify

- Detached baseline e62d7ffbedf94a9afba990a6dc47ac495eae4671: 35 tests, 0 failures, 0 errors, 0 skipped, BUILD SUCCESS (H2 2.3.232). Original checkpoint CI: https://github.com/HuuThien-it/MobileHub/actions/runs/53171785289.
- Candidate: 52 tests, 0 failures, 0 errors, 0 skipped, BUILD SUCCESS (H2 2.3.232). 17 new SalesIntegrityTest cases; prior 35 cases still pass. Actual DB CHECK violations test snapshot, sale-request and receipt rollback; concurrency and session/role cases use isolated test DB.
- Additional packaged-JAR migration smoke (not counted among 52): started baseline on a new isolated H2 file with synthetic demo accounts, performed HTTP product creation, replenishment and sale; shut down, started candidate with the same file and performed a second receipt and sale. H2 SQL readback: 2 COMPLETED orders, 1 legacy sale/receipt preserved, 1 new bound sale/receipt, 0 fabricated legacy snapshots; new snapshot MIG-SMOKE-01 / Synthetic migration device / 20000 VND / 1 / 20000 VND. PASS, H2 only. No existing team database accessed.
- MySQL concurrency/transaction and manual MySQL DDL: NOT RUN (no isolated instance available). SP11 runtime: NOT RUN.

## Follow-up UI/UX handoff — 02/01/2027

Integration `1fb2a3d` includes Nhân's PR #35; the canonical snapshot reader is now wired to authorized history detail and the historical SKU in `order.html`. The preceding baseline description remains historical. Integration H2 CI 56/56 PASS: https://github.com/HuuThien-it/MobileHub/actions/runs/53238679007. Isolated MySQL 8.0.46 verification of the pre-#35 `ad39e7e` source (58/58; manual and Hibernate upgrade PASS) is recorded at https://github.com/HuuThien-it/MobileHub/actions/runs/53233774880. Final candidate runs should be recorded separately.

- F04-04: quote identity is tied to the session cart state. Repeated views/no-op updates reuse the same quote; meaningful catalog or context changes invalidate the previous revision before a new quote. Empty carts have no quote. The existing transaction guard, replay and pending result logic remain unchanged.
- F05: the controller distinguishes a committed replay from a new receipt. The history table displays the immutable resulting stock and explicitly labels legacy unknown values. Current stock and historical resulting stock remain separate. No backfill and no schema changes.
- The UI/UX verification checklist is separate from the automated regression and must run on an exact approved candidate. Do not apply the proposed SQL to a group/production database without approval.
