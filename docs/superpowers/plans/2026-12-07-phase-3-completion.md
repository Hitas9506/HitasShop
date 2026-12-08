# Phase 3 Completion Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans. Steps use checkbox syntax.

**Goal:** Hoàn thiện 4 task còn thiếu của giai đoạn 3: Firestore idempotent commits, import atomicity, rules/reports hardening, seed retry UX. Sau đó chạy full verification để bàn giao giai đoạn tiếp theo.

**Architecture:** Giữ domain/repository hiện tại. Thêm transaction guard cho sale/purchase commit; gộp import operations thành single batch; mở rộng rules với field validation; thêm range pagination và edge-case tests; expose seed failed state + retry action.

**Tech Stack:** Kotlin, Coroutines, Firebase Firestore (transactions, batched writes), Hilt, JUnit, kotlinx-coroutines-test.

**Spec:** `docs/backend/phase-3-review.md`

## Global Constraints

- Không thay đổi domain semantics nếu chưa có test.
- Multi-document writes phải atomic hoặc idempotent.
- Không nuốt backend error mà không expose state.
- Collection paths chỉ lấy từ `StorePaths`.
- Mỗi task phải có test riêng.
- Không chỉnh UI ngoài wiring state bắt buộc.
- Không thêm backend server mới (cloud functions).

## Review Focus

1. Transaction rollback khi commit sale/purchase lỗi giữa chừng.
2. Import batch atomic: partial failure rollback toàn bộ.
3. Rules từ chối mutation immutable fields (invoice.createdAt, number, lines, total).
4. Report range: empty, reversed, pagination limit.
5. Seed retry tự chạy lại sau failed.

---

## Task 1 — Firestore Idempotent Invoice Commits (Transaction)

**Files:**
- Modify: `app/src/main/java/com/example/hitasshop/data/firestore/FirestoreRepositories.kt:151-248`
- Test: `app/src/test/java/com/example/hitasshop/data/firestore/FirestoreRepositoriesTest.kt` (new)

**Interfaces:**
- Consumes: `StorePaths`, `SaleOutcome.Ok`, `PurchaseOutcome.Ok`, `StockEffect`, `Mappers`
- Produces: `commit(ok)` returns normally or throws on conflict; no duplicate stock/debt effects.

### Steps

- [ ] **Step 1: Write failing test for transactional sale commit idempotency**
  - Test file: `FirestoreRepositoriesTest.kt`
  - Setup: Mock Firestore emulator or use in-memory mock with transaction verification
  - Assert: commit same invoice twice → second commit no-op, no duplicate stock/movement/balance writes

- [ ] **Step 2: Run test to verify it fails** (no transaction guard yet)

- [ ] **Step 3: Implement `FirestoreSaleRepository.commit` using `runTransaction`**
  - File: `FirestoreRepositories.kt` lines 151-190
  - Inside transaction:
    1. Read invoice doc by `ok.invoice.number`
    2. If exists → return early (idempotent)
    3. Read all affected product docs
    4. Compute new stock values
    5. Write invoice + product updates + movements + customer balance in single transaction
  - Use `Transaction.set()`, `Transaction.update()`, `Transaction.delete()`

- [ ] **Step 4: Implement `FirestorePurchaseRepository.commit` similarly**
  - File: `FirestoreRepositories.kt` lines 209-242
  - Transaction reads invoice doc by `ok.invoice.number`
  - Idempotent guard + atomic write

- [ ] **Step 5: Run tests to verify pass**

- [ ] **Step 6: Verify existing InMemoryStore tests still pass** (no behavior change)

---

## Task 2 — Import Atomicity (Single Batch)

**Files:**
- Modify: `app/src/main/java/com/example/hitasshop/feature/importer/PriceImportViewModel.kt:101-115`
- Modify: `app/src/main/java/com/example/hitasshop/feature/importer/StockImportViewModel.kt:48-57`
- Modify: `app/src/main/java/com/example/hitasshop/data/firestore/FirestoreRepositories.kt:72-78, 85-108`
- Test: `app/src/test/java/com/example/hitasshop/feature/importer/ImportAtomicityTest.kt` (new)

**Interfaces:**
- Consumes: `CostUpdate`, `PriceImportPlanner.ImportPlan`, `StockImportPlanner.StockPlan`, `ProductRepository`
- Produces: `apply()` returns count or throws; all-or-nothing semantics.

### Steps

- [ ] **Step 1: Write failing test for atomic price import**
  - Test: import 3 products, make 2nd product update fail → all 3 rolled back

- [ ] **Step 2: Run test to verify it fails**

- [ ] **Step 3: Refactor `FirestoreProductRepository.updateCosts` to return batch ops instead of committing**
  - New method: `prepareCostUpdates(updates: List<CostUpdate>): WriteBatch`
  - Or: add `commitCostUpdates(updates, batch)` that adds to existing batch

- [ ] **Step 4: Refactor `FirestoreProductRepository.linkSupplierCode` to accept batch**
  - New overload: `linkSupplierCode(productId, supplierId, code, batch: WriteBatch)`

- [ ] **Step 5: Update `PriceImportViewModel.apply()` to use single batch**
  - Create batch, add all cost updates, all linkSupplierCode, commit once
  - If any validation error in plan (unmatched/skipped), don't commit

- [ ] **Step 6: Refactor `FirestoreProductRepository.adjustStock` to accept batch**
  - New: `prepareAdjustStock(productId, deltaBase, deltaValue, note, batch)`

- [ ] **Step 7: Update `StockImportViewModel.apply()` to use single batch**
  - Batch: all `upsert` new products + all `adjustStock` adjustments
  - Commit once at end

- [ ] **Step 8: Run import atomicity tests to verify pass**

- [ ] **Step 9: Verify existing import planner tests still pass**

---

## Task 3 — Firestore Rules Hardening + Emulator Tests

**Files:**
- Modify: `firestore.rules`
- Create: `firestore.rules.test.js` (or emulator test config)
- Update: `docs/backend/firestore-security.md`

**Interfaces:**
- Consumes: Current rules, plan requirements
- Produces: Rules with field validation, emulator test results.

### Steps

- [ ] **Step 1: Write rules with field-level validation**
  - Invoice: `allow create: if ...; allow update: if request.resource.data.diff(resource.data).affectedKeys().hasOnly(['paid', 'debt'])`
  - Movement: `allow create: if request.auth != null && isCommitBoundary()` (custom function)
  - Member check unchanged

- [ ] **Step 2: Add Firebase Emulator rules test suite**
  - Test: unauthenticated denied
  - Test: non-member denied
  - Test: member read/write allowed
  - Test: invoice mutation blocked (createdAt, number, lines, total)
  - Test: direct movement write blocked
  - Test: commit path allowed (via helper function or specific path)

- [ ] **Step 3: Run emulator tests**

- [ ] **Step 4: Update security doc with test results and migration notes**

---

## Task 4 — Reports Production Boundary

**Files:**
- Modify: `app/src/main/java/com/example/hitasshop/domain/Report.kt:17-39`
- Modify: `app/src/main/java/com/example/hitasshop/data/firestore/FirestoreRepositories.kt:197-200, 244-247`
- Test: `app/src/test/java/com/example/hitasshop/domain/ReportTest.kt` (add tests)
- Test: `app/src/test/java/com/example/hitasshop/data/firestore/ReportRepositoryTest.kt` (new)

**Interfaces:**
- Consumes: `LocalDate`, `YearMonth`, `ZoneId`, `Instant`
- Produces: `dayRange`, `monthRange` with validated contract; repository with limit/pagination.

### Steps

- [ ] **Step 1: Add edge-case tests to `ReportTest.kt`**
  - Empty range (from == to) → zero invoices
  - Reversed range (from > to) → throw or return empty
  - Leap year Feb 29 handling

- [ ] **Step 2: Run new tests to verify fail (before implementation)**

- [ ] **Step 3: Add validation to `dayRange`/`monthRange`**
  - Throw `IllegalArgumentException` if from >= to
  - Or: return empty range contract (from == to)

- [ ] **Step 4: Add pagination to repository queries**
  - `observeSalesBetween`: add `.limit(MAX_REPORT_ITEMS)` default 1000
  - Expose `observeSalesBetweenPaged(from, to, limit, offset)` for future UI

- [ ] **Step 5: Run all report tests pass**

---

## Task 5 — Seed Retry UX

**Files:**
- Modify: `app/src/main/java/com/example/hitasshop/feature/Navigation.kt:54-75`
- Modify: `app/src/main/java/com/example/hitasshop/data/firestore/StarterProductSeeder.kt` (optional: add retry method)
- Test: `app/src/test/java/com/example/hitasshop/feature/StoreSeedViewModelTest.kt` (new)

**Interfaces:**
- Consumes: `StarterProductSeeder.Result`, `ViewModel`
- Produces: State exposes `Failed` with retry action that re-runs seed.

### Steps

- [ ] **Step 1: Write failing ViewModel test**
  - Seed fails → state `Completed(Failed)`
  - Call `retry()` → state `Loading` → then `Completed(Added/NothingToAdd/Failed)`

- [ ] **Step 2: Run test to verify fail**

- [ ] **Step 3: Update `StoreSeedViewModel.seed()` to allow re-run from any state**
  - Remove guard for `Completed` state; always transition to `Loading`
  - Or: add explicit `retry()` that calls `seed()` internally

- [ ] **Step 4: Update `retry()` to call `seed()` not just reset state**

- [ ] **Step 5: Run test pass**

---

## Task 6 — Full Verification & Handoff

**Files:** None (verification only)

### Steps

- [ ] **Step 1: Run `./gradlew.bat :app:testDebugUnitTest --rerun-tasks --no-parallel`**
  - Expect: BUILD SUCCESSFUL, all new tests pass

- [ ] **Step 2: Run `./gradlew.bat :app:assembleDebug --no-parallel`**
  - Expect: BUILD SUCCESSFUL, APK generated

- [ ] **Step 3: Run `git diff --check`**
  - Expect: No errors (LF/CRLF warning OK)

- [ ] **Step 4: Verify APK exists at `app/build/outputs/apk/debug/app-debug.apk`**

- [ ] **Step 5: Update `docs/backend/phase-3-review.md` with completion status**
  - Mark all tasks ✅
  - Document any remaining limitations

- [ ] **Step 6: Run Firestore emulator rules tests (if emulator available)**
  - Document pass/fail in security doc

---

## Ruling Log

| Ruling | Reason | Cost if Wrong |
|--------|--------|---------------|
| Use Firestore transactions for invoice commits | Only way to achieve true idempotency without backend; batch doesn't support conditional writes | Transaction contention under high load; but single-store app low concurrency |
| Single batch for import atomicity | Firestore batch max 500 ops; import typically < 100 rows | Large imports (>500) need chunking; defer to next phase |
| Rules validation with helper functions | Emulator supports custom functions; keeps rules DRY | Complex rules harder to debug; test coverage critical |
| Report range throws on invalid | Fail-fast prevents silent wrong data | Callers must handle exception; update ViewModels if needed |
| Seed retry re-runs seed automatically | Simpler UX; user just taps retry | Double-seed risk if network flaky; idempotent seeder handles it |
