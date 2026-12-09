# FinLogix — Backend Development Execution Plan

> **Instructions for Active Segment 2 Agents (Spring Boot 3 Microservices):**
>
> 1. Read `AGENTS.md`, `docs/database-schema.md`, `docs/business-logic.md`, `docs/api-and-state-machines.md`, and `backend/sql/setup.sql` before starting. Treat `docs/backend-jdbc-guide.md` and `backend/_legacy_jdbc_ref/` as **archived Segment 1 reference only**.
> 2. Execute **ONE MS-Phase at a time** and **STOP** for user review after completing it. Never auto-advance to the next phase.
> 3. Follow the multi-module Maven layout (`backend/common` plain JAR + 6 Spring Boot 3 services on ports `8021`–`8026`; ports `8020` and `8027`–`8029` reserved). **Do NOT add `spring-boot-starter-security`.**
> 4. Use Spring Data JPA (`maximum-pool-size: 5`, `open-in-view: false`, `ddl-auto: validate`/`none`), Spring `RestClient` for `/internal/v1/**` (`X-Internal-Service-Key`), and custom stateless JWT (`jjwt`) via `JwtAuthInterceptor` + `ActorContext`.
> 5. Run `mvn test` across the affected modules (and full reactor when verified) and report the exact Maven Surefire summary (`Tests run: X, Failures: 0, Errors: 0, Skipped: 0`). Never accept `Tests run: 0`.
> 6. If PostgreSQL (`finlogix_test`) is unreachable or schema mismatches occur, **STOP and ask** — never disable, `@Disabled`, or skip tests to force a green build.
> 7. Mark `[x]` items complete only after all positive, negative, and edge-case tests for that phase pass.

---

# Segment 1: Plain Java + JDBC + JUnit 5 Monolith (COMPLETED)

---

## Completed Foundation

- [x] Single-warehouse **Victory Sports Emporium** domain finalized (8 sports SKUs, 4 vendors, 4 B2B + 1 Walk-In customer).
- [x] Legacy multi-warehouse, multi-tenant, and Logistics modules removed.
- [x] `frontend/` prototype audited and synced with `frontend/data/seed_data.json` (v2.0.0 UUID schema).
- [x] `backend/src/main/resources/sql/setup.sql` verified for PostgreSQL 13+ (16 tables, 11 indexes, `v_vendor_reliability` view).

---

## Phase 0: Maven Setup, Core Plumbing, Utilities, Enums & Test Harness

**Goal:** Stand up a clean, compiling Maven project with JUnit 5 Surefire discovery, transaction management, shared utilities, all 10 exceptions, all 14 enums, and the rolled-back PostgreSQL test harness.

### Implementation Conventions (Lock Before Writing Domain Code)

- **Display Codes (`po_number`, `order_number`):** If provided in a request DTO, validate non-blank; if omitted/null, auto-generate via `CodeGenerator` (`PO-<YYYY>-<8-char-uppercase-alphanum>`, `SO-<YYYY>-<8-char-uppercase-alphanum>`, max 30 chars, unique).
- **Password Hashing (Pre-Spring Security):** Until Spring Security (`BCrypt`) is introduced, hash non-blank raw passwords in `UserServiceImpl` via `PasswordHashUtils` using standard JDK `java.security.MessageDigest` (SHA-256 hex). Do NOT add external crypto libraries.

### Deliverables

- [x] **Maven & Config:**
  - `backend/pom.xml` (Java 17, `org.postgresql:postgresql`, `org.junit.jupiter:junit-jupiter` ONLY, plus explicit `maven-surefire-plugin` 3.x configured for JUnit 5 discovery).
  - `src/main/resources/db.properties` & `src/test/resources/db-test.properties` (pointing to `finlogix_test`, supporting env/system property overrides).
  - `config/DatabaseConfig.java` & `config/TransactionManager.java` (re-entrant `ThreadLocal<Connection>`).
  - `dao/BaseDao.java` (connection borrowing, null-safe UUID / `BigDecimal` / `OffsetDateTime` / `LocalDate` helpers, PostgreSQL SQLState translation: `23505` -> `DuplicateResourceException`, `23503` -> `ValidationException`, `23514` -> `BusinessRuleException`, other -> `DataAccessException`).
- [x] **Shared Utilities (`com.finlogix.util`):**
  - `MoneyUtils.java` (`scale(2)` `HALF_UP`, intermediate division `scale(6)` `HALF_UP`, safe zero/null helpers).
  - `ValidationUtils.java` (non-blank checks, Indian mobile `^[6-9]\d{9}$`, Indian GSTIN `^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z]{1}[1-9A-Z]{1}Z[0-9A-Z]{1}$`, numeric range helpers).
  - `PasswordHashUtils.java` (pure JDK SHA-256 hex placeholder).
  - `CodeGenerator.java` (`PO-YYYY-...` and `SO-YYYY-...` display code generator).
- [x] **All 10 Custom Exceptions (`com.finlogix.exceptions`):**
  - `FinLogixException`, `ValidationException`, `SelfApprovalForbiddenException`, `ResourceNotFoundException`, `DuplicateResourceException`, `InsufficientStockException`, `InvalidStateTransitionException`, `CreditLimitExceededException`, `BusinessRuleException`, `DataAccessException`.
- [x] **All 14 Domain Enums (`com.finlogix.enums`):**
  1. `RoleCode` (`ROLE_SHOP_OWNER`, `ROLE_ACCOUNTANT`, `ROLE_STOREKEEPER`, `ROLE_PROCUREMENT_CLERK`, `ROLE_SALES_OFFICER`)
  2. `UserStatus` (`ACTIVE`, `SUSPENDED`, `REVOKED`)
  3. `PurchaseOrderStatus` (`PENDING_APPROVAL`, `APPROVED`, `RECEIVED`, `CANCELLED`, `REJECTED`)
  4. `GoodsReceiptIssueTag` (`NONE`, `BROKEN_IN_TRANSIT`, `DEFECTIVE`, `SHORT_SUPPLY`, `WRONG_SPEC`)
  5. `CustomerType` (`B2B`, `WALK_IN`)
  6. `CustomerStatus` (`ACTIVE`, `HOLD`, `INACTIVE`)
  7. `DeliveryMode` (`SHOP_PICKUP`, `LOCAL_DELIVERY`)
  8. `SalesOrderStatus` (`PENDING_APPROVAL`, `AUTO_APPROVED`, `APPROVED`, `COMPLETED`, `REJECTED`, `CANCELLED`)
  9. `ApprovalEntityType` (`PURCHASE_ORDER`, `SALES_ORDER`)
  10. `ApprovalTriggerReason` (`PO_LIMIT_EXCEEDED`, `PRICE_SPIKE`, `RISKY_VENDOR`, `DISCOUNT_CAP_EXCEEDED`)
  11. `ApprovalStatus` (`PENDING`, `APPROVED`, `REJECTED`)
  12. `AlertType` (`PRICE_SPIKE_ALERT`, `LOW_STOCK_ALERT`, `VENDOR_QUALITY_ALERT`, `MARGIN_EROSION_ALERT`)
  13. `AlertStatus` (`OPEN`, `RESOLVED`, `ACKNOWLEDGED`)
  14. `ReliabilityStatus` (`NEW_VENDOR`, `RELIABLE`, `HIGH_RISK`)
- [x] **Test Harness & Smoke Tests:**
  - `support/TestDbSupport.java` (`@BeforeEach` begins transaction, `@AfterEach` unconditionally rolls back).
  - `stub/NoOpTransactionManager.java`.
  - Unit tests for `MoneyUtils`, `ValidationUtils`, `PasswordHashUtils`, `CodeGenerator`, `TransactionManager` re-entrancy, and a `TestDbSupport` PostgreSQL connection smoke test.

---

## Module 1: Access Control Data & Singleton Shop Policy

**Tables:** `roles`, `users`, `user_roles`, `shop_policies`

- [x] **Beans & DTOs:** `Role`, `User`, `ShopPolicy`, request/response DTOs.
- [x] **DAOs + JDBC Impls + Manual Stubs:**
  - `RoleDao` / `JdbcRoleDao` / `InMemoryRoleDao`.
  - `UserDao` / `JdbcUserDao` / `InMemoryUserDao` (handles `users` + `user_roles` assignments).
  - `ShopPolicyDao` / `JdbcShopPolicyDao` / `InMemoryShopPolicyDao` (singleton row where `is_singleton = TRUE`).
- [x] **Services + Constructor-Injected Impls:**
  - `UserService` / `UserServiceImpl` (staff CRUD, email uniqueness, phone validation, role assignment, `actingUserId` audit).
  - `ShopPolicyService` / `ShopPolicyServiceImpl` (read/update singleton policy, strict validation bounds, allow exact `0.00` values, set `updated_by = actingUserId`).
- [x] **JUnit 5 Tests (Positive, Negative, Edge):**
  - `UserDaoTest`, `ShopPolicyDaoTest`, `UserServiceTest`, `ShopPolicyServiceTest`.

---

## Module 2: Products & Single-Shop Stock Ledger

**Tables:** `products`

- [x] **Beans & DTOs:** `Product`, create/update/adjust-stock DTOs.
- [x] **DAO + JDBC Impl + Manual Stub:**
  - `ProductDao` / `JdbcProductDao` / `InMemoryProductDao` including `findBySkuCode`, `findShortfalls` (`is_active = TRUE AND available_qty < reorder_point`), `findByIdForUpdate` (`SELECT * FROM products WHERE product_id = ? FOR UPDATE`), and `adjustStock` (updates `available_qty`, increments `version += 1`).
- [x] **Service + Constructor-Injected Impl:**
  - `ProductService` / `ProductServiceImpl` (unique SKU, non-negative stock/cost/price checks, `adjustStock` throwing `InsufficientStockException` if `available_qty + delta < 0`).
- [x] **JUnit 5 Tests (Positive, Negative, Edge):**
  - `ProductDaoTest`, `ProductServiceTest`.

---

## Module 3: Vendors, Quotes & Shortfall Vendor Comparison

**Tables / Views:** `vendors`, `vendor_product_quotes`, `v_vendor_reliability`

- [x] **Beans & DTOs (Vendors & Quotes):** `Vendor`, `VendorProductQuote`, create/update/upsert DTOs.
- [x] **Beans & DTOs (Shortfall Scorecard):** `VendorReliabilityDto`, `ShortfallItemDto`, `VendorComparisonOptionDto`.
- [x] **DAOs + JDBC Impls + Manual Stubs (Vendors & Quotes):**
  - `VendorDao` / `JdbcVendorDao` / `InMemoryVendorDao`.
  - `VendorProductQuoteDao` / `JdbcVendorProductQuoteDao` / `InMemoryVendorProductQuoteDao` (native PostgreSQL `ON CONFLICT (vendor_id, product_id) DO UPDATE ... RETURNING`).
- [x] **DAO + JDBC Impl + Manual Stub (Reliability View):**
  - `VendorReliabilityDao` / `JdbcVendorReliabilityDao` / `InMemoryVendorReliabilityDao` (queries `v_vendor_reliability` and the Shortfall Vendor Comparison SQL).
- [x] **Services + Constructor-Injected Impls (Vendors & Quotes):**
  - `VendorService` / `VendorServiceImpl` (vendor CRUD with 15-char GSTIN & 10-digit Indian phone validation).
  - `VendorProductQuoteService` / `VendorProductQuoteServiceImpl` (quote create/upsert/lookups for active vendor & product).
- [x] **Service + Constructor-Injected Impl (Shortfall Comparison):**
  - `InventoryShortfallService` / `InventoryShortfallServiceImpl` (active shortfalls + `effective_unit_cost = quoted_unit_price / (1 - defect_rate_pct/100)` with divide-by-zero guard at `100%` defect rate, ranked by `effective_unit_cost ASC` nulls last, tie-break `on_time_rate_pct DESC`, setting `isRecommended` and `requiresOwnerApproval`).
- [x] **JUnit 5 Tests (Vendors & Quotes):**
  - `VendorDaoTest`, `VendorProductQuoteDaoTest`, `VendorServiceTest`, `VendorProductQuoteServiceTest`.
- [x] **JUnit 5 Tests (Reliability & Shortfall):**
  - `VendorReliabilityDaoTest`, `InventoryShortfallServiceTest`.

---

## Module 4: Customers (B2B & Walk-In)

**Tables:** `customers`

- [x] **Beans & DTOs:** `Customer`, create/update DTOs.
- [x] **DAO + JDBC Impl + Manual Stub:**
  - `CustomerDao` / `JdbcCustomerDao` / `InMemoryCustomerDao`.
- [x] **Service + Constructor-Injected Impl:**
  - `CustomerService` / `CustomerServiceImpl`:
    - `B2B`: require non-blank `company_name`, valid unique 15-char `gstin`, valid Indian `phone` (if provided), `credit_limit >= 0.00`.
    - `WALK_IN`: automatically normalize `gstin = null` and `credit_limit = 0.00`.
- [x] **JUnit 5 Tests (Positive, Negative, Edge):**
  - `CustomerDaoTest`, `CustomerServiceTest`.

---

## Module 5: Governance DAOs, Procurement & Goods Receipt (GRN)

**Tables:** `approval_requests`, `financial_alerts`, `purchase_orders`, `purchase_order_items`, `goods_receipts`, `goods_receipt_items`

- [x] **Governance Data Layer (required by Procurement & Sales transactions):**
  - Beans: `ApprovalRequest`, `FinancialAlert`.
  - `ApprovalRequestDao` / `JdbcApprovalRequestDao` / `InMemoryApprovalRequestDao`.
  - `FinancialAlertDao` / `JdbcFinancialAlertDao` / `InMemoryFinancialAlertDao` (including check for existing `OPEN` alert by `product_id` + `alert_type`).
  - DAO tests: `ApprovalRequestDaoTest`, `FinancialAlertDaoTest`.
- [x] **Procurement & GRN Data Layer:**
  - Beans & DTOs: `PurchaseOrder`, `PurchaseOrderItem`, `GoodsReceipt`, `GoodsReceiptItem`, create/cancel/receive DTOs.
  - `PurchaseOrderDao` / `JdbcPurchaseOrderDao` / `InMemoryPurchaseOrderDao` (omit generated `line_total` on `INSERT`/`UPDATE`, read via `RETURNING`/`SELECT`).
  - `GoodsReceiptDao` / `JdbcGoodsReceiptDao` / `InMemoryGoodsReceiptDao` (omit generated `usable_qty` on `INSERT`/`UPDATE`, read via `RETURNING`/`SELECT`).
  - DAO tests: `PurchaseOrderDaoTest`, `GoodsReceiptDaoTest`.
- [x] **Service + Constructor-Injected Impl (`ProcurementService` / `ProcurementServiceImpl`):**
  - `createPurchaseOrder` (transactional): active vendor + valid lines, `baseline_price` defaults to `product.landed_cost`, guardrail evaluation (`RISKY_VENDOR > PRICE_SPIKE > PO_LIMIT_EXCEEDED`), zero tripped -> `APPROVED` (`approved_by = null`); >=1 tripped -> `PENDING_APPROVAL` + exactly ONE `approval_requests` row with `" & "` combined `threshold_text`; insert `OPEN` `PRICE_SPIKE_ALERT` per spiked item.
  - `cancelPurchaseOrder` (transactional): non-blank `cancelReason`, allowed ONLY from `PENDING_APPROVAL`/`APPROVED`, cascades linked `PENDING` approvals to `REJECTED` (`"PO Cancelled: " + cancelReason`).
  - `receivePurchaseOrder` (transactional): allowed ONLY from `APPROVED`, validate `damaged_qty <= received_qty`, `delay_days = MAX(0, actual - expected)`, increment `products.available_qty += usable_qty` and `version += 1`, set PO `RECEIVED`, re-query `v_vendor_reliability`, raise `VENDOR_QUALITY_ALERT` ONLY when `total_damaged > 0 OR (delay_days > 0 AND reliability_status == HIGH_RISK)`.
- [x] **Service Tests (Positive, Negative, Edge):**
  - `ProcurementServiceTest` (covering multi-guardrail precedence, `0.00` limit, `damaged_qty == received_qty`, on-time undamaged `HIGH_RISK` receipt producing zero alert).

---

## Module 6: Sales Orders & Stock Deduction

**Tables:** `sales_orders`, `sales_order_items`

- [x] **Beans & DTOs:** `SalesOrder`, `SalesOrderItem`, create-order DTOs.
- [x] **DAO + JDBC Impl + Manual Stub:**
  - `SalesOrderDao` / `JdbcSalesOrderDao` / `InMemorySalesOrderDao` (omit generated `net_payable` & `line_total` on `INSERT`/`UPDATE`, implement `calculateOpenCustomerExposure` summing `net_payable` where `status NOT IN ('COMPLETED', 'CANCELLED', 'REJECTED')`).
- [x] **Service + Constructor-Injected Impl (`SalesService` / `SalesServiceImpl`):**
  - `createSalesOrder` (transactional): validate `ACTIVE` customer & active products, freeze `unit_cost_snapshot = product.landed_cost`, normalize `WALK_IN` -> `SHOP_PICKUP` + `delivery_charge = 0.00` (skip credit check), normalize `SHOP_PICKUP` -> `delivery_charge = 0.00`, enforce B2B `openExposure + netPayable <= creditLimit` (exact `==` allowed; breach -> `CreditLimitExceededException`), enforce discount gate (`<= max_discount_pct` -> `AUTO_APPROVED`, `>` -> `PENDING_APPROVAL` + `DISCOUNT_CAP_EXCEEDED` approval).
  - `completeSalesOrder` (transactional): allowed ONLY from `AUTO_APPROVED`/`APPROVED`, sort distinct `product_id`s ascending UUID and lock via `findByIdForUpdate`, verify `available_qty >= quantity`, deduct stock & bump `version += 1`, set `COMPLETED`, raise `LOW_STOCK_ALERT` if `available_qty < reorder_point` and no `OPEN` alert exists for that product.
- [x] **JUnit 5 Tests (Positive, Negative, Edge):**
  - `SalesOrderDaoTest`, `SalesServiceTest` (exact credit boundary, exact discount boundary, exact `available_qty == ordered_qty`, duplicate low-stock alert suppression).

---

## Module 7: Approvals & Financial Alerts Services

**Tables:** `approval_requests`, `financial_alerts`, `purchase_orders`, `sales_orders`, `products`

- [x] **Services + Constructor-Injected Impls:**
  - `ApprovalService` / `ApprovalServiceImpl`:
    - `getPendingApprovals` and transactional `processDecision(approvalId, decision, remarks, reviewerUserId)`.
    - Allow ONLY `PENDING` requests and `APPROVED`/`REJECTED` decisions.
    - Enforce strict Maker != Checker (`requested_by != reviewerUserId`) on **BOTH** `APPROVED` and `REJECTED` (`SelfApprovalForbiddenException`).
    - Cascade decision (and `approved_by = reviewerUserId` when `APPROVED`) to `purchase_orders` or `sales_orders`.
  - `FinancialAlertService` / `FinancialAlertServiceImpl`:
    - `getOpenAlerts`, `resolveAlert(alertId, actingUserId)`.
    - `resolvePriceSpikeAndReprice(productId, newSellingPrice, actingUserId)` (transactional: validate `> 0`, update `products.selling_price`, resolve all `OPEN` `PRICE_SPIKE_ALERT` rows for `productId`).
    - Margin-preserving recommended reprice calculation (fallback `0.25` when `base_margin_ratio <= 0`).
    - `simulateSupplyChainShock` (validates `vendor_defect_pct < 100`, computes inflated cost, effective unit cost, eroded margin %, recommended price).
- [x] **JUnit 5 Tests (Positive, Negative, Edge):**
  - `ApprovalServiceTest`, `FinancialAlertServiceTest`.

---

## Module 8: Analytics, End-to-End Integration & Readiness Audit

**Tables:** Cross-table read-only aggregations across all domains

- [x] **Analytics Layer:**
  - DTOs: `AnalyticsSummaryDto`, `CategoryValuationDto`, `SkuUnitEconomicsDto`, `SkuTraceabilityDto`, `VendorSpendDto`, `CustomerCreditAuditDto`.
  - `AnalyticsDao` / `JdbcAnalyticsDao` / `InMemoryAnalyticsDao` (portfolio valuation, category breakdown, discount leakage, vendor spend & damage loss, customer credit audit, SKU traceability).
  - `AnalyticsService` / `AnalyticsServiceImpl` (summary orchestration, traceability, RFC-4180 CSV export with exact required header columns and proper quoting/escaping).
- [x] **Tests & End-to-End Verification:**
  - `AnalyticsDaoTest`, `AnalyticsServiceTest`, `CsvUtilsTest`.
  - `integration/FinLogixEndToEndTest.java` (full rolled-back PostgreSQL lifecycle tests: Shortfall -> Risky PO -> Owner Approval -> Damaged/Late GRN -> Vendor Reliability & Quality Alert; Excess Discount B2B Quote -> Approval -> Sale Completion -> Stock Deduction & Low Stock Alert; Price Spike -> Reprice & Alert Resolution).
  - `FinLogixMasterTestSuite.java` (`@Suite` single-go runner with `junit-platform-suite` executing all 151 tests via `mvn test` and `mvn test -Dtest=FinLogixMasterTestSuite`).
- [x] **Final Spring-Migration Readiness Audit:**
  - Verify zero `new Jdbc*Dao()` instantiations inside `service.impl`.
  - Verify zero Spring, Hibernate/JPA, Lombok, or Mockito dependencies in `pom.xml` or `src/`.
  - Verify zero `double`/`float` used for monetary or percentage fields.
  - Run `mvn clean test` and confirm 100% pass with full non-zero test count.

---

# Segment 2: Spring Boot 3 Microservices Migration

## MS-Phase 0: Multi-Module Parent POM, `backend/common` & 6 Service Skeletons (`8021`–`8026`)

**Goal:** Establish the multi-module Maven reactor under `backend/`, preserve the completed Segment 1 codebase read-only in `backend/_legacy_jdbc_ref/` (with shared DDL at `backend/sql/setup.sql`), implement `backend/common` as a plain shared JAR, and stand up compiling/bootable skeletons for all 6 Spring Boot 3 microservices.

### Deliverables

- [x] **Legacy Preservation & Shared Schema Layout:**
  - Preserve Segment 1 plain-JDBC code read-only under `backend/_legacy_jdbc_ref/` for reference until MS-Phase 4 deletion.
  - Place canonical PostgreSQL schema at `backend/sql/setup.sql`.
- [x] **Multi-Module Parent `backend/pom.xml`:**
  - Java 17, Spring Boot 3.x parent/BOM, `<modules>`: `common`, `auth-policy-service`, `inventory-service`, `procurement-service`, `sales-service`, `governance-service`, `analytics-service`.
  - Explicitly exclude `spring-boot-starter-security`.
- [x] **`backend/common` (Plain Shared JAR — NOT a Spring Boot Fat JAR):**
  - Configure `<packaging>jar</packaging>` with no `spring-boot-maven-plugin` repackaging.
  - Shared 14 domain enums and 10 `FinLogixException` subclasses.
  - Shared utilities (`MoneyUtils`, `ValidationUtils`, `PasswordHashUtils`, `CodeGenerator`, `CsvUtils`).
  - Custom stateless JWT (`jjwt`) token generator/validator, `ActorContext` (carrying `actorId` UUID and roles), `JwtAuthInterceptor`, RBAC role guard annotation/interceptor, and `InternalServiceAuthInterceptor` (verifying `X-Internal-Service-Key` on `/internal/v1/**`).
  - Shared web plumbing: `GlobalExceptionHandler` (`@RestControllerAdvice` mapping all domain exceptions + optimistic lock/validation errors), shared CORS `WebMvcConfigurer`, and shared `/internal/v1/**` DTOs.
- [x] **6 Service Skeletons (Reserved ports `8020` and `8027`–`8029` unused):**
  - `auth-policy-service` (`8021`), `inventory-service` (`8022`), `procurement-service` (`8023`), `sales-service` (`8024`), `governance-service` (`8025`), `analytics-service` (`8026`).
  - Each module includes `pom.xml` (depending on `common`), `@SpringBootApplication` main class, `application.yml` (`spring.datasource.hikari.maximum-pool-size: 5`, `spring.jpa.open-in-view: false`, `spring.jpa.hibernate.ddl-auto: validate` or `none`, JWT & internal key config), and `RestClient` configuration where needed.
- [x] **MS-Phase 0 Tests:**
  - JUnit 5 tests for `backend/common` (`jjwt` token parsing/expiry/invalid signature, `JwtAuthInterceptor`, `InternalServiceAuthInterceptor`, `GlobalExceptionHandler`, shared utilities) and reactor `mvn clean test` passing.

---

## MS-Phase 1: `auth-policy-service` (`8021`) & `inventory-service` (`8022`)

**Goal:** Migrate identity, RBAC policy enforcement, singleton shop policy, and the single-shop product/stock ledger with JPA optimistic + pessimistic locking.

### Deliverables

- [x] **`auth-policy-service` (port `8021`):**
  - JPA entities & Spring Data repositories for `roles`, `users`, `user_roles`, `shop_policies` (`is_singleton = TRUE`).
  - Public endpoints: `POST /api/v1/auth/login`, `GET /api/v1/auth/me`, `GET /api/v1/users`, `POST /api/v1/users`, `PUT /api/v1/users/{userId}`, `GET /api/v1/policy`, `PUT /api/v1/policy`.
  - Derive `actingUserId` / `created_by` / `updated_by` strictly from `ActorContext` (never request bodies); allow exact `0.00` policy values.
  - Internal endpoints (`/internal/v1/**` protected by `X-Internal-Service-Key`): `GET /internal/v1/policy`, `GET /internal/v1/users/{userId}`.
- [x] **`inventory-service` (port `8022`):**
  - JPA entity & repository for `products` with `@Version` on `products.version` and `LockModeType.PESSIMISTIC_WRITE` (`SELECT ... FOR UPDATE`) for stock mutations.
  - Public endpoints: `GET /api/v1/products` (mask `landedCost` for `ROLE_SALES_OFFICER`), `POST /api/v1/products`, `PUT /api/v1/products/{productId}`, `PATCH /api/v1/products/{productId}/stock`, `GET /api/v1/products/shortfalls`.
  - Internal endpoints (`/internal/v1/**` protected by `X-Internal-Service-Key`): `GET /internal/v1/products/{productId}`, `POST /internal/v1/products/batch`, `GET /internal/v1/products/shortfalls`, `POST /internal/v1/products/receive-stock`, `POST /internal/v1/products/deduct-stock` (ordered by `product_id ASC`), `PATCH /internal/v1/products/{productId}/selling-price`.
- [x] **MS-Phase 1 Tests (Positive, Negative, Edge):**
  - Unit tests, MockMvc controller/JWT/RBAC/internal-key tests, and PostgreSQL JPA/locking integration tests (`finlogix_test`) including `0.00` policy thresholds, `InsufficientStockException` boundaries, and `@Version` / `PESSIMISTIC_WRITE` coverage.

---

## MS-Phase 2: `procurement-service` (`8023`)

**Goal:** Migrate vendors, vendor quotes, shortfall vendor comparison, purchase order guardrails, PO cancellation, and GRN receipt with `RestClient` orchestration.

### Deliverables

- [x] **JPA Persistence (`procurement-service`, port `8023`):**
  - Entities & repositories for `vendors`, `vendor_product_quotes` (native PostgreSQL `ON CONFLICT (vendor_id, product_id) DO UPDATE`), `purchase_orders`, `purchase_order_items` (`line_total` marked `insertable = false, updatable = false`), `goods_receipts`, `goods_receipt_items` (`usable_qty` marked `insertable = false, updatable = false`), and native queries on `v_vendor_reliability`.
- [x] **`RestClient` Collaborators (`X-Internal-Service-Key`):**
  - `auth-policy-service` (`GET /internal/v1/policy`), `inventory-service` (`GET /internal/v1/products/{productId}`, `POST /internal/v1/products/batch`, `GET /internal/v1/products/shortfalls`, `POST /internal/v1/products/receive-stock`), `governance-service` (`POST /internal/v1/approvals`, `POST /internal/v1/approvals/cancel-by-entity`, `POST /internal/v1/alerts`).
- [x] **Public & Internal Endpoints:**
  - Public: `GET /api/v1/products/{productId}/vendor-comparison` (and shortfall comparison with `100%` defect divide-by-zero guard), `GET/POST/PUT /api/v1/vendors/**`, `PUT /api/v1/vendors/{vendorId}/quotes`, `GET/POST /api/v1/purchase-orders`, `POST /api/v1/purchase-orders/{poId}/cancel`, `POST /api/v1/purchase-orders/{poId}/receive`.
  - Derive `created_by` / `received_by` from `ActorContext`; enforce guardrail precedence `RISKY_VENDOR > PRICE_SPIKE > PO_LIMIT_EXCEEDED`, single approval request per PO, `PRICE_SPIKE_ALERT` emission, `usable_qty = received_qty - damaged_qty`, and conditional `VENDOR_QUALITY_ALERT`.
  - Internal (`/internal/v1/**` protected by `X-Internal-Service-Key`): `POST /internal/v1/purchase-orders/{poId}/decision`.
- [x] **MS-Phase 2 Tests (Positive, Negative, Edge):**
  - Unit, MockMvc, `RestClient` (`MockRestServiceServer`), and PostgreSQL JPA integration tests covering multi-guardrail precedence, `0.00` PO limit, `damaged_qty == received_qty`, and on-time undamaged `HIGH_RISK` receipt producing zero alert.

---

## MS-Phase 3: `sales-service` (`8024`) & `governance-service` (`8025`)

**Goal:** Migrate customer management, sales billing/stock deduction, approval queue with Maker != Checker governance, and financial alert / shock simulation workflows.

### Deliverables

- [x] **`sales-service` (port `8024`):**
  - JPA entities & repositories for `customers`, `sales_orders` (`net_payable` marked `insertable = false, updatable = false`), `sales_order_items` (`line_total` marked `insertable = false, updatable = false`), and `calculateOpenCustomerExposure`.
  - `RestClient` calls (`X-Internal-Service-Key`) to `auth-policy-service` (`/internal/v1/policy`), `inventory-service` (`/internal/v1/products/batch`, `/internal/v1/products/deduct-stock`), and `governance-service` (`/internal/v1/approvals`, `/internal/v1/alerts`).
  - Public endpoints: `GET/POST/PUT /api/v1/customers/**` (`B2B` & `WALK_IN` normalization), `GET/POST /api/v1/sales-orders`, `POST /api/v1/sales-orders/{orderId}/complete`.
  - Internal endpoint (`/internal/v1/**`): `POST /internal/v1/sales-orders/{orderId}/decision`.
- [x] **`governance-service` (port `8025`):**
  - JPA entities & repositories for `approval_requests` and `financial_alerts`.
  - `RestClient` calls (`X-Internal-Service-Key`) to `procurement-service` (`/internal/v1/purchase-orders/{poId}/decision`), `sales-service` (`/internal/v1/sales-orders/{orderId}/decision`), and `inventory-service` (`GET /internal/v1/products/{productId}`, `PATCH /internal/v1/products/{productId}/selling-price`).
  - Public endpoints: `GET /api/v1/approvals`, `POST /api/v1/approvals/{approvalId}/decision` (strict Maker != Checker `requested_by != actorId` on BOTH `APPROVED` and `REJECTED`), `GET /api/v1/finance/alerts`, `POST /api/v1/finance/alerts/{alertId}/resolve`, `POST /api/v1/finance/products/{productId}/reprice`, `POST /api/v1/finance/shock-simulation`.
  - Internal endpoints (`/internal/v1/**`): `POST /internal/v1/approvals`, `POST /internal/v1/approvals/cancel-by-entity`, `POST /internal/v1/alerts` (including `LOW_STOCK_ALERT` open-alert deduplication).
- [x] **MS-Phase 3 Tests (Positive, Negative, Edge):**
  - Unit, MockMvc, `RestClient`, and PostgreSQL integration tests covering exact credit/discount/stock boundaries, Maker != Checker `403`, duplicate low-stock alert suppression, and shock simulation edge cases.

---

## MS-Phase 4: `analytics-service` (`8026`), Legacy Cleanup & CI/Containerization

**Goal:** Deliver read-only analytics & CSV export, verify cross-service end-to-end flows, remove `_legacy_jdbc_ref/`, and update container/CI definitions for the multi-module microservices build.

### Deliverables

- [x] **`analytics-service` (port `8026`):**
  - Read-only native SQL queries executed via its own JPA/DB connection (`EntityManager` / `@Query(nativeQuery = true)`, `maximum-pool-size: 5`, `open-in-view: false`).
  - Public endpoints: `GET /api/v1/analytics/summary`, `GET /api/v1/analytics/products/{productId}/traceability`, `GET /api/v1/analytics/export/csv` (RFC-4180 CSV via `CsvUtils`).
  - Positive, negative, and edge-case tests against `finlogix_test`.
- [x] **Cross-Service Integration & Security Verification:**
  - End-to-end verification of full domain lifecycles across `8021`–`8026`, JWT authentication & RBAC enforcement, `ActorContext` identity isolation, and `X-Internal-Service-Key` rejection on missing/invalid headers.
- [x] **Legacy Removal:**
  - Delete `backend/_legacy_jdbc_ref/` once full parity and multi-module `mvn clean test` pass 100%.
- [x] **Multi-Module `Containerfile` & `Jenkinsfile`:**
  - Update `Containerfile` for multi-module Spring Boot 3 service packaging (`common` + `8021`–`8026`) and `backend/sql/setup.sql`.
  - Update `Jenkinsfile` for multi-module Maven build/test across `common` and all 6 services, `backend/sql/setup.sql` schema bootstrap, and container packaging.
