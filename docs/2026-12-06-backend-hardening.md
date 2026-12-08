# Giai đoạn 3: Production Hardening Backend Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Backend HitasShop an toàn khi Firestore có dữ liệu thật: bấm lặp, thử lại sau lỗi mạng, hai máy cùng ghi, hoặc offline rồi đồng bộ đều không làm sai tồn kho, công nợ, doanh thu.

**Architecture:** Giữ domain và interface repository hiện có, UI đóng băng. Tính đúng đắn đi qua ba lớp: (1) khóa idempotency ổn định theo từng giỏ hàng, (2) Firestore Security Rules ép "chỉ tạo, không sửa" cho hóa đơn, phiếu thu trả, biến động kho nên một lần ghi lặp bị server từ chối nguyên batch, (3) kết quả có kiểu (`CommitResult`, `SeedResult`, `ImportCommitResult`, `AssistantFailure`) thay cho nuốt lỗi. Vẫn dùng `WriteBatch`, không dùng transaction cho đường bán/nhập.

**Tech Stack:** Kotlin, Coroutines, Firebase Firestore, Hilt, JUnit4, kotlinx-coroutines-test, `@firebase/rules-unit-testing` (Node, chỉ cho test rules), Firebase Emulator.

**Spec:** "HitasShop — Giai đoạn 2 Review & Giai đoạn 3 Plan" (2026-12-06, mục "Review giai đoạn 2" và "Mục tiêu giai đoạn 3"). Người thực thi đọc thêm `2026-12-05-store-manager.md` (Task 1-17), `2026-12-06-assistant.md` (Task 18-25), `2026-12-06-slip-invoice.md` (Task 26-34) để biết hàm có sẵn. Plan viết theo tài liệu, chưa đối chiếu code thật: tên nào lệch thì theo code thật và ghi vào Extension Log.

## Global Constraints

Từ review giai đoạn 2 (nguyên văn):
- Không thay đổi domain semantics nếu chưa có test.
- Multi-document writes phải atomic hoặc idempotent.
- Không nuốt backend error mà không expose state.
- Collection paths chỉ lấy từ StorePaths.
- Mỗi task phải có test riêng.
- Không chỉnh UI ngoài wiring state bắt buộc.
- Không tiếp tục chỉnh Liquid Glass/navigation. Không thay đổi Firestore schema lớn nếu chưa migration plan. Không thêm backend server mới.

Từ giai đoạn 1-2 (nguyên văn giá trị):
- Bật lưu offline của Firestore. Cửa hàng mất mạng vẫn bán được. Trợ lý hỏng hoặc mất mạng không được ảnh hưởng bán hàng, nhập hàng, công nợ.
- Ghi hóa đơn bằng `WriteBatch` + `FieldValue.increment`, không dùng transaction, vì transaction Firestore thất bại khi offline.
- Số lượng `Long` đơn vị nhỏ nhất, tiền `Long` đồng VND. Mọi document có `schemaVersion: Int` (hiện là 1). Dữ liệu dưới `stores/{storeId}/...`.
- Trợ lý chỉ đọc. Lệnh Gradle trên máy dev chạy bằng `./gradlew.bat`.

## Quyết định của plan (người dùng có thể đổi)

Điểm lệch so với review:

| Review nói | Plan làm | Lý do |
|---|---|---|
| Task 1: "transaction guard" cho hóa đơn | Giữ `WriteBatch`. Chống lặp bằng (a) số hóa đơn ổn định theo giỏ, (b) rules cho `sales`/`purchases`/`movements`/`payments` chỉ `create`, (c) kiểm tra cache trước khi ghi | Transaction thất bại khi offline, vi phạm ràng buộc giai đoạn 1 |
| Task 3 (rules) làm sau Task 1 | Rules làm **trước** (Task 1 của plan này) | Idempotency server-side dựa vào rules |
| Chỉ nói hóa đơn | Thêm phiếu thu trả (`payments`) | `record` đọc số dư rồi ghi: bấm lặp trừ nợ hai lần |
| Không nói | Task 3: sửa hồ sơ hàng/khách bằng bản cũ ghi đè tồn/nợ | `upsert` ghi cả trường tồn và số dư |
| Task 4: tránh tải toàn bộ lịch sử | Thêm: "Hôm nay" của Dashboard tự đổi khi qua nửa đêm | Máy bán hàng mở cả ngày |
| Task 5: "batch write atomic" | Chặn import vượt 450 writes thay vì tách batch | Giới hạn 500 writes mỗi batch của Firestore; tách là commit một phần |
| Task 2: seed | Seed đọc từ server bằng transaction, offline thì `Failed` | Đọc cache khi offline cho kết quả rỗng giả |

Quy ước mới:
- **Khóa idempotency = số hóa đơn** (`SaleInvoice.number`, `PurchaseInvoice.number`), sinh **một lần** khi giỏ có dòng đầu tiên, giữ qua các lần submit lỗi, xóa sau khi lưu xong hoặc xóa giỏ. Phiếu thu trả có `paymentId` tương tự.
- Document id của biến động kho: bán/nhập `"{number}_{productId}"`, điều chỉnh từ import `"imp-{importId}-{rowNumber}"`. Trường dùng trong rules: `type` ∈ {`SALE`,`PURCHASE`,`ADJUSTMENT`}, `refId`, `productId`. Nếu `Mappers.kt` thật đặt tên khác, đổi theo mapper thật, sửa rules cho khớp, ghi Extension Log.
- `CommitResult.Queued` nghĩa là ghi đã nằm trong hàng đợi cục bộ nhưng server chưa xác nhận sau `COMMIT_ACK_TIMEOUT_MS = 3000`. Giao diện coi như đã lưu.
- Import không tách batch: tối đa `ImportValidator.MAX_ATOMIC_WRITES = 450`.
- Trợ lý: tối đa 2 lần thử lại, chờ 500 ms rồi 1500 ms, chỉ cho lỗi tạm thời. Không hoàn lượt khi có câu trả lời, hoàn lượt khi không có câu trả lời vì lỗi hạ tầng hoặc bị hủy.
- `.vscode/` thêm vào `.gitignore`.

## Review Focus

Các tình huống review ngầm hiểu nhưng không nói, xếp theo khả năng gặp. Mỗi dòng có test ở task chủ.

1. Bấm Bán hai lần, hoặc bấm lại sau lỗi mạng, sinh hai hóa đơn khác số (khóa không ổn định) → bán đôi. Task 2.
2. Sửa tên hàng hoặc khách bằng bản đã đọc từ trước ghi đè tồn kho hoặc số nợ vừa thay đổi. Task 3.
3. Máy mở qua nửa đêm: "Hôm nay" vẫn là ngày cũ; hóa đơn đúng 00:00 phải thuộc ngày mới. Task 5.
4. Bán nhiều mặt hàng (8 hàng khác nhau) trong một batch vượt giới hạn số lần truy cập tài liệu của rules, bán thất bại dù dữ liệu đúng. Task 1, 2.
5. Seed khi offline đọc cache rỗng rồi báo thành công giả, hoặc ghi đè hàng người dùng đã sửa. Task 4.

## Mốc độc lập

M12 = Task 1-3 (rules, commit idempotent, chống ghi đè) là mốc phải xong trước khi có dữ liệu thật. M13 = Task 4-5 (seed, báo cáo). M14 = Task 6-7 (import, trợ lý). M15 = Task 8 (bàn giao). Mỗi task dừng được ở task đó.

## Cấu trúc file

```
firestore.rules, firebase.json
firebase/rules-tests/{package.json, rules.test.js}
docs/backend/{firestore-security.md, phase3-verification.md}
app/src/main/java/com/example/hitasshop/
  domain/repo/Repositories.kt            # CommitResult, updateDetails/updateProfile, createMissing, ImportRepository
  domain/DateRange.kt
  domain/import/ImportValidator.kt       # ImportBlocker, ImportCommitResult
  domain/assistant/{AssistantFailure.kt, ChatAgent.kt, DailyQuota.kt}
  data/firestore/FirestoreRepositories.kt, data/firestore/FirestoreImportRepository.kt
  data/ai/FailureMapper.kt, data/ai/FirebaseAiModelGateway.kt
  feature/seed/{StarterCatalog.kt, StarterProductSeeder.kt, StoreSeedViewModel.kt}
```

---

### Task 1: Firestore Rules chặt hơn

**Files:**
- Modify: `firestore.rules`, `firebase.json` (thêm `emulators.firestore.port = 8080`, rules trỏ `firestore.rules`)
- Create: `firebase/rules-tests/package.json` (devDependencies `@firebase/rules-unit-testing`, `jest`), `firebase/rules-tests/rules.test.js`, `docs/backend/firestore-security.md`
- Test: `firebase/rules-tests/rules.test.js`, `app/src/test/java/com/example/hitasshop/core/StorePathsRulesTest.kt`

**Interfaces:**
- Consumes: `StorePaths` (GĐ1 Task 1)
- Produces: quy ước movement ở "Quyết định của plan". Rules: không client nào ghi được `members`; `sales`, `purchases`, `payments`, `movements` chỉ `create`; `customers`/`suppliers` không cho `balance < 0`; mọi collection ngoài danh sách bị từ chối.

- [ ] **Step 1: Write the failing tests**

```js
// rules.test.js (chạy từ thư mục gốc repo)
const fs = require('fs');
const { initializeTestEnvironment, assertSucceeds, assertFails } = require('@firebase/rules-unit-testing');
let env;
beforeAll(async () => {
  env = await initializeTestEnvironment({ projectId: 'hitas-rules',
    firestore: { rules: fs.readFileSync('firestore.rules', 'utf8'), host: '127.0.0.1', port: 8080 } });
  await env.withSecurityRulesDisabled(c => c.firestore().doc('stores/family/members/u1').set({}));
});
afterAll(() => env.cleanup());
const member = () => env.authenticatedContext('u1').firestore();
const stranger = () => env.authenticatedContext('u2').firestore();
const anon = () => env.unauthenticatedContext().firestore();
const S = 'stores/family';
const sale = n => ({ number: n, total: 1000, schemaVersion: 1 });
const move = (type, refId, productId) => ({ type, refId, productId, schemaVersion: 1 });

test('unauthenticated and non-member are denied, member can read', async () => {
  await assertFails(anon().doc(`${S}/products/p1`).get());
  await assertFails(stranger().doc(`${S}/products/p1`).get());
  await assertSucceeds(member().doc(`${S}/products/p1`).get());
});
test('no client can write members, unknown collections are denied', async () => {
  await assertFails(member().doc(`${S}/members/u3`).set({}));
  await assertFails(member().doc(`${S}/secrets/x`).get());
});
test('invoice is create-only and its id must equal its number', async () => {
  await assertSucceeds(member().doc(`${S}/sales/HD1`).set(sale('HD1')));
  await assertFails(member().doc(`${S}/sales/HD1`).set(sale('HD1')));          // lần ghi thứ hai là update
  await assertFails(member().doc(`${S}/sales/HD1`).delete());
  await assertFails(member().doc(`${S}/sales/HD2`).set(sale('HD9')));
});
test('sale movement is only allowed in the same batch as its invoice', async () => {
  await assertFails(member().doc(`${S}/movements/HD3_p1`).set(move('SALE', 'HD3', 'p1')));
  const b = member().batch();
  b.set(member().doc(`${S}/sales/HD3`), sale('HD3'));
  b.set(member().doc(`${S}/movements/HD3_p1`), move('SALE', 'HD3', 'p1'));
  await assertSucceeds(b.commit());
  await assertFails(member().doc(`${S}/movements/HD3_p1`).set(move('SALE', 'HD3', 'p1')));
});
test('adjustment movement can be created alone but never changed', async () => {
  await assertSucceeds(member().doc(`${S}/movements/imp-1-2`).set(move('ADJUSTMENT', 'imp-1', 'p1')));
  await assertFails(member().doc(`${S}/movements/imp-1-2`).set(move('ADJUSTMENT', 'imp-1', 'p1')));
});
test('negative party balance is rejected', async () => {
  await assertFails(member().doc(`${S}/customers/c1`).set({ name: 'A', balance: -1, schemaVersion: 1 }));
  await assertSucceeds(member().doc(`${S}/customers/c1`).set({ name: 'A', balance: 0, schemaVersion: 1 }));
});
test('a sale touching 8 different products stays under the rules access-call limit', async () => {
  const b = member().batch();
  b.set(member().doc(`${S}/sales/HD8`), sale('HD8'));
  for (let i = 1; i <= 8; i++) {
    b.set(member().doc(`${S}/products/q${i}`), { name: `q${i}`, schemaVersion: 1 });
    b.set(member().doc(`${S}/movements/HD8_q${i}`), move('SALE', 'HD8', `q${i}`));
  }
  b.set(member().doc(`${S}/customers/c8`), { name: 'B', balance: 5, schemaVersion: 1 });
  await assertSucceeds(b.commit());
});
```

```kotlin
class StorePathsRulesTest {
    @Test fun `every store collection has an explicit rule`() {
        val rules = File("../firestore.rules").readText(); val p = StorePaths("x")
        listOf(p.products, p.customers, p.suppliers, p.sales, p.purchases, p.payments, p.movements, p.members)
            .map { it.substringAfterLast('/') }.forEach { assertTrue(it, rules.contains("match /$it/")) }
    }
}
```

- [ ] **Step 2: Run to verify it fails**

Run: `firebase emulators:exec --only firestore "npm --prefix firebase/rules-tests test"` và `./gradlew.bat :app:testDebugUnitTest --tests "*StorePathsRulesTest"`
Expected: FAIL (rules hiện cho member ghi mọi thứ; Kotlin test fail vì rules dùng wildcard `{document=**}`).

- [ ] **Step 3: Rewrite `firestore.rules`**

Thay wildcard bằng danh sách tường minh. Cấu trúc bắt buộc (điền `products`, `customers`, `suppliers`, `purchases`, `payments` theo mẫu):

```
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    function isMember(s) {
      return request.auth != null
        && exists(/databases/$(database)/documents/stores/$(s)/members/$(request.auth.uid));
    }
    function p(s, col, id) { return /databases/$(database)/documents/stores/$(s)/$(col)/$(id); }
    match /stores/{s} {
      match /members/{uid} { allow read: if isMember(s); allow write: if false; }
      match /products/{id} { allow read, write: if isMember(s); }
      match /customers/{id} {
        allow read: if isMember(s);
        allow create, update: if isMember(s) && request.resource.data.balance >= 0;
        allow delete: if false;
      }                                                   // suppliers: y hệt
      match /sales/{n} {
        allow read: if isMember(s);
        allow create: if isMember(s) && request.resource.data.number == n;
        allow update, delete: if false;
      }                                                   // purchases: y hệt
      match /payments/{id} {
        allow read: if isMember(s);
        allow create: if isMember(s) && request.resource.data.amount > 0;
        allow update, delete: if false;
      }
      match /movements/{id} {
        allow read: if isMember(s);
        allow create: if isMember(s) && (
          request.resource.data.type == 'ADJUSTMENT'
          || (request.resource.data.type == 'SALE' && !exists(p(s, 'sales', request.resource.data.refId))
              && existsAfter(p(s, 'sales', request.resource.data.refId)))
          || (request.resource.data.type == 'PURCHASE' && !exists(p(s, 'purchases', request.resource.data.refId))
              && existsAfter(p(s, 'purchases', request.resource.data.refId))));
        allow update, delete: if false;
      }
    }
  }
}
```

Nếu test "8 hàng" vượt giới hạn truy cập (rules báo quá số lần gọi `exists`), bỏ hai nhánh `SALE`/`PURCHASE` về `request.resource.data.type in ['SALE','PURCHASE']` (vẫn create-only), ghi giới hạn này vào `docs/backend/firestore-security.md` và Extension Log. `docs/backend/firestore-security.md` ghi ma trận quyền (vai trò × collection × thao tác), quy ước movement và cách deploy: `firebase deploy --only firestore:rules` cùng lúc với bản app mới.

- [ ] **Step 4: Run to verify it passes**

Run: như Step 2.
Expected: PASS (7 test JS, 1 test Kotlin). Nếu không có Firebase Emulator trên máy: ghi rõ trong `docs/backend/firestore-security.md` mục "Giới hạn", không đánh dấu task xong.

- [ ] **Step 5: Commit**

```bash
git add firestore.rules firebase.json firebase docs/backend app/src/test && git commit -m "feat(rules): explicit collections, create-only ledgers, member-managed only in console"
```

---

### Task 2: Commit hóa đơn và thu trả idempotent

**Files:**
- Modify: `domain/repo/Repositories.kt`, `data/memory/InMemoryStore.kt`, `data/firestore/FirestoreRepositories.kt`, `feature/sale/SaleViewModel.kt`, `feature/purchase/PurchaseViewModel.kt`, `feature/parties/PartyDetailViewModel.kt`
- Test: `data/memory/InMemoryStoreTest.kt`, `feature/sale/SaleViewModelTest.kt`, `feature/purchase/PurchaseViewModelTest.kt`, `feature/parties/PartiesViewModelTest.kt`, `app/src/androidTest/.../FirestoreRepositoriesTest.kt` (emulator có nạp `firestore.rules` mới)

**Interfaces:**
- Consumes: `SaleOutcome.Ok`, `PurchaseOutcome.Ok`, `LedgerResult`, `InvoiceNumber.generate` (GĐ1 Task 5-7), rules Task 1
- Produces:

```kotlin
sealed interface CommitResult {
    object Committed : CommitResult; object AlreadyCommitted : CommitResult; object Queued : CommitResult
    data class Failed(val cause: Throwable) : CommitResult
}
// SaleRepository.commit(ok: SaleOutcome.Ok): CommitResult;  PurchaseRepository.commit(ok: PurchaseOutcome.Ok): CommitResult
// PaymentRepository.record(type: PartyType, partyId: String, amount: Long, note: String, now: Instant, paymentId: String): LedgerResult
// InMemoryStore: val movements: List<StockMovement>     (thêm nếu chưa có, dùng kiểu StockMovement của Mappers)
const val COMMIT_ACK_TIMEOUT_MS = 3000L
```

Quy tắc: `commit` thấy hóa đơn cùng số đã tồn tại thì không ghi gì và trả `AlreadyCommitted`. `record` thấy `paymentId` đã tồn tại thì không ghi và trả `LedgerResult.Ok(số dư hiện tại)`. Firestore: (1) `get(Source.CACHE)` của hóa đơn, có thì `AlreadyCommitted`, lỗi cache bỏ qua; (2) `batch.commit()` bọc `withTimeoutOrNull(COMMIT_ACK_TIMEOUT_MS)`, hết hạn trả `Queued`; (3) `PERMISSION_DENIED` thì đọc lại hóa đơn từ server, có thì `AlreadyCommitted`, không thì `Failed(cause)`; (4) lỗi khác `Failed`. `CancellationException` không được nuốt. Movement ghi theo id `"{number}_{productId}"`. ViewModel: số hóa đơn (và `paymentId`) sinh lười một lần, giữ qua lần submit lỗi, xóa sau `Saved`/`clear`; `submit()` đang chạy thì lần gọi thứ hai trả `SubmitResult.Failed("Đang lưu hóa đơn")` mà không gọi repository.

- [ ] **Step 1: Write the failing tests**

```kotlin
// InMemoryStoreTest (thêm)
@Test fun `committing the same sale twice applies stock, debt and movement once`() = runTest {
    val s = seeded(); val ok = saleOk(s, "HD1", qtyBase = 1000, paid = 30_000)
    assertEquals(CommitResult.Committed, s.commit(ok))
    assertEquals(CommitResult.AlreadyCommitted, s.commit(ok))
    assertEquals(1500L, s.get("p1")!!.stockBase); assertEquals(200_000L, s.getCustomer("c1")!!.balance)
    assertEquals(1, s.movements.count { it.refId == "HD1" })
}
@Test fun `committing the same purchase twice applies stock and supplier debt once`() = runTest {
    val s = seeded(); val ok = purchaseOk(s, "NH1", qtyBase = 1000, unitCost = 240_000, paid = 0)
    s.commit(ok); assertEquals(CommitResult.AlreadyCommitted, s.commit(ok))
    assertEquals(3500L, s.get("p1")!!.stockBase); assertEquals(240_000L, s.getSupplier("s1")!!.balance)
}
@Test fun `recording the same payment id twice lowers the balance once`() = runTest {
    val s = seeded().also { it.upsert(Customer("c1", "Anh Ba", balance = 100_000)) }
    assertEquals(LedgerResult.Ok(40_000), s.record(PartyType.CUSTOMER, "c1", 60_000, "", now, "pay-1"))
    assertEquals(LedgerResult.Ok(40_000), s.record(PartyType.CUSTOMER, "c1", 60_000, "", now, "pay-1"))
    assertEquals(40_000L, s.getCustomer("c1")!!.balance)
}
// SaleViewModelTest (thêm; FlakySales bọc SaleRepository, lần commit đầu trả CommitResult.Failed(IOException()), ghi lại mọi number)
@Test fun `a failed submit keeps the invoice number so the retry cannot double sell`() = runTest {
    val s = seeded(); val flaky = FlakySales(s); val v = SaleViewModel(s, s, flaky, clock, Random(1))
    v.addLine("p1", "roll", "1")
    assertTrue(v.submit() is SubmitResult.Failed); assertTrue(v.submit() is SubmitResult.Saved)
    assertEquals(1, flaky.numbers.distinct().size); assertEquals(1500L, s.get("p1")!!.stockBase)
}
@Test fun `a second submit while the first is running does not reach the repository`() = runTest {
    val gate = CompletableDeferred<Unit>(); val gated = GatedSales(seeded(), gate); val v = vm(gated)
    v.addLine("p1", "roll", "1"); val first = async { v.submit() }; runCurrent()
    assertTrue(v.submit() is SubmitResult.Failed); gate.complete(Unit); first.await()
    assertEquals(1, gated.calls)
}
// PurchaseViewModelTest (thêm): hai test tương tự với FlakyPurchases.
// PartiesViewModelTest (thêm): spy PaymentRepository ném IOException lần đầu; pay("40000","") ném, lần hai thành công; hai lần dùng cùng paymentId.
```

```kotlin
// FirestoreRepositoriesTest (emulator, nạp firestore.rules mới)
@Test fun `duplicate sale commit leaves one movement and one stock decrement`() = runBlocking {
    products.upsert(Fixtures.wire()); val ok = saleOk("HD-A", qtyBase = 1000)
    assertEquals(CommitResult.Committed, sales.commit(ok)); assertEquals(CommitResult.AlreadyCommitted, sales.commit(ok))
    assertEquals(1500L, products.get("p1")!!.stockBase)
    assertEquals(1, db.collection(paths.movements).whereEqualTo("refId", "HD-A").get().await().size())
}
@Test fun `duplicate purchase commit and duplicate payment id are applied once`() { /* tương tự, số dư nhà cung cấp và khách */ }
@Test fun `a sale of 8 different products commits under the real rules`() { /* 8 hàng, assert Committed và tồn từng hàng */ }
@Test fun `offline commit returns Queued, a second commit is AlreadyCommitted, stock drops once after reconnect`() { /* disableNetwork, commit, commit, enableNetwork, waitForPendingWrites, assert */ }
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew.bat :app:testDebugUnitTest --tests "*InMemoryStoreTest" --tests "*SaleViewModelTest" --tests "*PurchaseViewModelTest" --tests "*PartiesViewModelTest"`
Expected: FAIL, `CommitResult` chưa định nghĩa.

- [ ] **Step 3: Implement** theo "Produces" và "Quy tắc" ở trên. Sửa mọi nơi gọi `record(...)` truyền thêm `paymentId`. `SubmitResult.Saved` cho cả `Committed`, `Queued`, `AlreadyCommitted`; `CommitResult.Failed` thành `SubmitResult.Failed(message)`.

- [ ] **Step 4: Run to verify it passes**

Run: như Step 2, rồi `firebase emulators:start --only firestore` (cửa sổ riêng) và `./gradlew.bat :app:connectedDebugAndroidTest --tests "*FirestoreRepositoriesTest"`
Expected: PASS. Nếu test "8 hàng" fail do rules, áp dụng phương án dự phòng ở Task 1 Step 3 rồi chạy lại cả hai bộ test.

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat(data): idempotent sale, purchase and payment commits with stable keys"
```

---

### Task 3: Sửa hồ sơ không ghi đè tồn kho và số dư

**Files:**
- Modify: `domain/repo/Repositories.kt`, `data/memory/InMemoryStore.kt`, `data/firestore/FirestoreRepositories.kt`, `feature/catalog/ProductEditViewModel.kt`, `feature/parties/` (màn sửa khách và nhà cung cấp gọi hàm mới)
- Test: `data/memory/InMemoryStoreTest.kt`, `feature/catalog/ProductEditViewModelTest.kt`, `FirestoreRepositoriesTest.kt`

**Interfaces:**
- Produces:
  - `ProductRepository.updateDetails(product: Product)`: ghi `name`, `category`, `units`, `purchaseUnitId`, `specs`, `prices`, `schemaVersion`. Không đụng `stockBase`, `stockValue`, `currentCost`, `aliases`, `supplierCodes`. Firestore dùng `update` với đúng các trường đó.
  - `CustomerRepository.updateProfile(c: Customer)`: ghi `name`, `phone`, `defaultTier`, không đụng `balance`.
  - `SupplierRepository.updateProfile(s: Supplier)`: ghi `name`, `phone`, không đụng `balance`, `importMapping`.
  - `upsert` giữ nguyên, chỉ dùng để tạo mới và seed test.

Bước đầu tiên của task là kiểm chứng: nếu code thật của `ProductEditViewModel.save()` đã chỉ ghi trường hồ sơ thì chỉ thêm test và bỏ phần Implement tương ứng.

- [ ] **Step 1: Write the failing tests**

```kotlin
// InMemoryStoreTest (thêm)
@Test fun `updateDetails keeps stock and cost changed after the profile was read`() = runTest {
    val s = seeded(); val stale = s.get("p1")!!
    s.commit(saleOk(s, "HD1", qtyBase = 1000))
    s.updateDetails(stale.copy(name = "Dây điện 2.5 mm"))
    val now = s.get("p1")!!
    assertEquals("Dây điện 2.5 mm", now.name); assertEquals(1500L, now.stockBase)
}
@Test fun `updateProfile keeps balance`() = runTest {
    val s = seeded(); val stale = s.getCustomer("c1")!!
    s.commit(saleOk(s, "HD1", qtyBase = 1000, paid = 30_000))
    s.updateProfile(stale.copy(phone = "0909"))
    assertEquals(200_000L, s.getCustomer("c1")!!.balance); assertEquals("0909", s.getCustomer("c1")!!.phone)
}
// ProductEditViewModelTest (thêm): spy ProductRepository; sửa hàng có sẵn gọi updateDetails và không gọi upsert; tạo mới gọi upsert.
// FirestoreRepositoriesTest (thêm, emulator): cùng hai kịch bản trên với dữ liệu Firestore thật.
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew.bat :app:testDebugUnitTest --tests "*InMemoryStoreTest" --tests "*ProductEditViewModelTest"`
Expected: FAIL.

- [ ] **Step 3: Implement** ba hàm mới ở hai kho dữ liệu; `ProductEditViewModel.save()` và màn sửa khách, nhà cung cấp gọi hàm mới khi sửa bản ghi có sẵn.

- [ ] **Step 4: Run to verify it passes**

Run: như Step 2, rồi emulator `--tests "*FirestoreRepositoriesTest"`.
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "fix(catalog): profile edits never overwrite stock, cost or balances"
```

---

### Task 4: Seed có trạng thái và retry

**Files:**
- Create: `feature/seed/StarterCatalog.kt` (chuyển danh sách starter hiện có vào `StarterCatalog.products: List<Product>`, giữ nguyên id)
- Modify: `feature/seed/StarterProductSeeder.kt`, `feature/seed/StoreSeedViewModel.kt` (tạo nếu chưa có), `feature/Navigation.kt` (chỉ nối `start()` sau đăng nhập), `domain/repo/Repositories.kt`, `data/memory/InMemoryStore.kt`, `data/firestore/FirestoreRepositories.kt`
- Test: `feature/seed/StarterProductSeederTest.kt`, `feature/seed/StoreSeedViewModelTest.kt`, `FirestoreRepositoriesTest.kt`

**Interfaces:**
- Produces:

```kotlin
sealed interface SeedResult { data class Added(val count: Int) : SeedResult; data object NothingToAdd : SeedResult; data class Failed(val cause: Throwable) : SeedResult }
// ProductRepository.createMissing(products: List<Product>): Int   // chỉ tạo hàng chưa có id; trả số hàng đã tạo; ném exception khi lỗi
class StarterProductSeeder(repo: ProductRepository, val starter: List<Product> = StarterCatalog.products) { suspend fun seed(): SeedResult }
sealed interface SeedState { object Idle : SeedState; object Running : SeedState; data class Done(val result: SeedResult) : SeedState }
class StoreSeedViewModel(seeder: StarterProductSeeder) : ViewModel { val seedState: StateFlow<SeedState>; fun start(); fun retry() }
```

Quy tắc: `createMissing` Firestore dùng `runTransaction` theo từng nhóm tối đa 400 hàng, đọc từng document từ server, chỉ `set` hàng chưa có (offline thì transaction thất bại, đúng ý). `seed()` bọc lỗi thành `Failed`, `CancellationException` ném lại. `start()` chỉ chạy khi `Idle`; `retry()` chỉ chạy khi `Done(Failed)`; cả hai không chạy chồng khi `Running`.

- [ ] **Step 1: Write the failing tests**

```kotlin
class StarterProductSeederTest {
    private val starter = listOf(Fixtures.wire(), Fixtures.wire().copy(id = "p2", name = "Công tắc"), Fixtures.wire().copy(id = "p3", name = "Ổ cắm"))
    @Test fun `empty store gets every starter product`() = runTest {
        val s = InMemoryStore(); assertEquals(SeedResult.Added(3), StarterProductSeeder(s, starter).seed())
    }
    @Test fun `partial store only adds the missing ones and keeps edited ones`() = runTest {
        val s = InMemoryStore().also { it.upsert(starter[0].copy(name = "Tên đã sửa", stockBase = 7)) }
        assertEquals(SeedResult.Added(2), StarterProductSeeder(s, starter).seed())
        assertEquals("Tên đã sửa", s.get("p1")!!.name); assertEquals(7L, s.get("p1")!!.stockBase)
    }
    @Test fun `second run adds nothing`() = runTest {
        val s = InMemoryStore(); val seeder = StarterProductSeeder(s, starter); seeder.seed()
        assertEquals(SeedResult.NothingToAdd, seeder.seed())
    }
    @Test fun `a failure is returned and a retry succeeds`() = runTest {
        val flaky = FailOnceProducts(InMemoryStore(), IOException("offline"))
        val seeder = StarterProductSeeder(flaky, starter)
        assertTrue(seeder.seed() is SeedResult.Failed); assertEquals(SeedResult.Added(3), seeder.seed())
    }
}
class StoreSeedViewModelTest {
    @Test fun `start runs once and retry only runs after a failure`() = runTest {
        val flaky = FailOnceProducts(InMemoryStore(), IOException()); val vm = StoreSeedViewModel(StarterProductSeeder(flaky, starter))
        vm.start(); advanceUntilIdle(); assertTrue((vm.seedState.value as SeedState.Done).result is SeedResult.Failed)
        vm.start(); advanceUntilIdle(); assertEquals(1, flaky.calls)               // start không chạy lại
        vm.retry(); advanceUntilIdle(); assertEquals(SeedResult.Added(3), (vm.seedState.value as SeedState.Done).result)
        vm.retry(); advanceUntilIdle(); assertEquals(2, flaky.calls)               // retry khi đã thành công là no-op
    }
}
// FirestoreRepositoriesTest (thêm, emulator): createMissing khi disableNetwork ném exception, không trả 0 giả.
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew.bat :app:testDebugUnitTest --tests "*StarterProductSeederTest" --tests "*StoreSeedViewModelTest"`
Expected: FAIL.

- [ ] **Step 3: Implement** theo Interfaces. `Navigation.kt` chỉ gọi `seedViewModel.start()` một lần sau `AuthState.SignedIn`, không thêm UI.

- [ ] **Step 4: Run to verify it passes**

Run: như Step 2, rồi emulator `--tests "*FirestoreRepositoriesTest"`.
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat(seed): typed seed result, server-checked create-missing and explicit retry"
```

---

### Task 5: Báo cáo có khoảng ngày xác định

**Files:**
- Create: `domain/DateRange.kt`
- Modify: `domain/Report.kt` (`dayRange`, `monthRange` ủy quyền cho `DateRange`, giữ chữ ký), `feature/dashboard/DashboardViewModel.kt`, `domain/assistant/AssistantTools.kt` (`sales_summary` dùng `DateRange.ofDays`), `data/firestore/FirestoreRepositories.kt` (kiểm tra truy vấn `observeSalesBetween`)
- Test: `domain/DateRangeTest.kt`, `data/memory/InMemoryStoreTest.kt`, `feature/dashboard/DashboardViewModelTest.kt`, `domain/assistant/ToolExecutorTest.kt` (giữ xanh), `FirestoreRepositoriesTest.kt`

**Interfaces:**
- Consumes: `SaleRepository.observeSalesBetween(from: Instant, to: Instant)` (tên theo bản đã cài; tham số `to` là **loại trừ**)
- Produces:

```kotlin
data class DateRange(val from: Instant, val toExclusive: Instant) {
    companion object {
        const val MAX_DAYS = 366L
        fun ofDays(from: LocalDate, toInclusive: LocalDate, zone: ZoneId): Result<DateRange>   // failure.message tiếng Việt
        fun ofMonth(ym: YearMonth, zone: ZoneId): DateRange
    }
}
```

Quy tắc: `from > toInclusive` → failure "Ngày bắt đầu sau ngày kết thúc"; quá `MAX_DAYS` ngày → failure "Khoảng ngày quá 366 ngày"; một ngày là `[00:00 hôm đó, 00:00 hôm sau)` theo múi giờ cửa hàng. `DashboardViewModel.today` và `thisMonth` truy vấn đúng khoảng của mình (không `observeAll` hóa đơn) và `today` tính lại khi qua nửa đêm: `flow { while (true) { emit(LocalDate.now(clock.withZone(zone))); delay(thời gian tới 00:00 kế tiếp) } }` rồi `flatMapLatest`.

- [ ] **Step 1: Write the failing tests**

```kotlin
class DateRangeTest {
    private val z = ZoneId.of("Asia/Ho_Chi_Minh")
    @Test fun `one day is start inclusive and end exclusive in the store zone`() {
        val r = DateRange.ofDays(LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 5), z).getOrThrow()
        assertEquals(Instant.parse("2026-12-04T17:00:00Z"), r.from); assertEquals(Instant.parse("2026-12-05T17:00:00Z"), r.toExclusive)
    }
    @Test fun `reversed range fails`() { assertTrue(DateRange.ofDays(LocalDate.of(2026, 12, 6), LocalDate.of(2026, 12, 5), z).isFailure) }
    @Test fun `366 days pass and 367 fail`() {
        val a = LocalDate.of(2026, 1, 1)
        assertTrue(DateRange.ofDays(a, a.plusDays(365), z).isSuccess); assertTrue(DateRange.ofDays(a, a.plusDays(366), z).isFailure)
    }
    @Test fun `month range`() {
        val r = DateRange.ofMonth(YearMonth.of(2026, 12), z)
        assertEquals(Instant.parse("2026-11-30T17:00:00Z"), r.from); assertEquals(Instant.parse("2026-12-31T17:00:00Z"), r.toExclusive)
    }
}
// InMemoryStoreTest (thêm; cùng test chạy lại ở FirestoreRepositoriesTest trên emulator)
@Test fun `sale at from is included, sale at toExclusive is excluded, one millisecond before is included`() = runTest {
    val r = DateRange.ofDays(day, day, z).getOrThrow()
    val s = seeded(); listOf("a" to r.from, "b" to r.toExclusive.minusMillis(1), "c" to r.toExclusive).forEach { (n, at) -> s.commit(saleOk(s, n, 100, at = at)) }
    assertEquals(setOf("a", "b"), s.observeSalesBetween(r.from, r.toExclusive).first().map { it.number }.toSet())
}
// DashboardViewModelTest (thêm)
@Test fun `today follows the clock past midnight`() = runTest {
    val clock = TestClock(Instant.parse("2026-12-05T16:59:30Z"), testScheduler)   // 23:59:30 giờ VN, trôi theo thời gian ảo
    val s = seeded(); s.commit(saleOk(s, "HD1", 100, at = Instant.parse("2026-12-05T16:59:00Z")))
    val vm = DashboardViewModel(s, s, clock, z); val seen = mutableListOf<Int>()
    backgroundScope.launch { vm.today.collect { seen += it.invoiceCount } }       // TestClock: Clock có instant() = start + testScheduler.currentTime
    advanceTimeBy(1_000); assertEquals(1, seen.last())
    advanceTimeBy(60_000); assertEquals(0, seen.last())                           // sang ngày 6, hóa đơn ngày 5 không còn tính
}
@Test fun `dashboard asks only for today and this month`() = runTest { /* spy SaleRepository ghi các khoảng đã truy vấn: đúng [00:00, 00:00 kế tiếp) của ngày và tháng */ }
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew.bat :app:testDebugUnitTest --tests "*DateRangeTest" --tests "*InMemoryStoreTest" --tests "*DashboardViewModelTest"`
Expected: FAIL.

- [ ] **Step 3: Implement** `DateRange`, ủy quyền trong `Report`, sửa `DashboardViewModel` và `sales_summary`. Firestore: `observeSalesBetween` dùng `whereGreaterThanOrEqualTo("createdAt", from)` và `whereLessThan("createdAt", to)` với `Timestamp`, nếu code hiện tại khác thì sửa cho khớp.

- [ ] **Step 4: Run to verify it passes**

Run: như Step 2 cộng `--tests "*ToolExecutorTest" --tests "*ReportTest"`, rồi emulator `--tests "*FirestoreRepositoriesTest"`.
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat(report): deterministic date ranges, bounded queries, dashboard follows midnight"
```

---

### Task 6: Import nguyên tử

**Files:**
- Create: `domain/import/ImportValidator.kt`, `data/firestore/FirestoreImportRepository.kt`
- Modify: `domain/repo/Repositories.kt` (thêm `ImportRepository`), `data/memory/InMemoryStore.kt` (cài `ImportRepository`), `feature/importer/PriceImportViewModel.kt`, `feature/importer/StockImportViewModel.kt`, `di/DataModule.kt`
- Test: `domain/import/ImportValidatorTest.kt`, `feature/importer/PriceImportViewModelTest.kt`, `feature/importer/StockImportViewModelTest.kt`, `FirestoreRepositoriesTest.kt`

**Interfaces:**
- Consumes: `ParseResult`, `ImportPlan`, `PriceChange`, `ColumnMapping`, `StockPlan`, `StockColumns` (GĐ1 Task 16-17), `Product`
- Produces:

```kotlin
sealed interface ImportBlocker {
    object EmptySheet : ImportBlocker; object NothingApproved : ImportBlocker
    data class BadMapping(val reason: String) : ImportBlocker
    data class TooManyWrites(val count: Int, val max: Int) : ImportBlocker
    data class DuplicateTarget(val productId: String, val rows: List<Int>) : ImportBlocker
    data class StaleProduct(val productId: String) : ImportBlocker
}
sealed interface ImportCommitResult {
    data class Applied(val count: Int) : ImportCommitResult
    data class Blocked(val blockers: List<ImportBlocker>) : ImportCommitResult
    data class Failed(val cause: Throwable) : ImportCommitResult
}
object ImportValidator {
    const val MAX_ATOMIC_WRITES = 450
    fun priceBlockers(parsed: ParseResult, approved: List<PriceChange>, mapping: ColumnMapping, widestRow: Int, current: Map<String, Product>): List<ImportBlocker>
    fun stockBlockers(plan: StockPlan, columns: StockColumns, widestRow: Int): List<ImportBlocker>
}
interface ImportRepository {
    suspend fun applyPriceImport(supplierId: String, mapping: ColumnMapping, approved: List<PriceChange>): ImportCommitResult
    suspend fun applyStockImport(importId: String, plan: StockPlan): ImportCommitResult
}
```

Quy tắc blockers: `EmptySheet` khi `parsed.rows` rỗng và `parsed.skipped` rỗng (không có dòng dữ liệu); `BadMapping` khi cột âm, trùng nhau, hoặc `>= widestRow`; `NothingApproved` khi `approved` rỗng; `DuplicateTarget` khi hai dòng khác nhau của file cùng trỏ một `productId`; `StaleProduct` khi `current[productId]?.currentCost != change.oldCost` hoặc hàng không còn; `TooManyWrites`: giá = `approved.size + 1`, tồn = `2 × (adjustments + newProducts)`. Dòng bị `skipped` không phải blocker, vẫn hiện để người dùng xem. `applyPriceImport` ghi **một** `WriteBatch`: mỗi hàng một `update` (`currentCost` và `supplierCodes.{supplierId}` gộp một lần ghi) cộng một `update` `Supplier.importMapping`; hàng không tồn tại thì batch thất bại toàn bộ. `applyStockImport` ghi một batch: hàng mới `set`, hàng có sẵn `update` bằng `increment`, mỗi dòng một movement `ADJUSTMENT` id `"imp-{importId}-{rowNumber}"` (nên bấm lặp bị rules từ chối cả batch). ViewModel sinh `importId` một lần mỗi lần mở file. Xóa `ProductRepository.updateCosts`/`linkSupplierCode` nếu `grep` không còn nơi gọi khác. `apply()` trả `ImportCommitResult`, không trả `ApplyResult` cũ.

- [ ] **Step 1: Write the failing tests**

```kotlin
class ImportValidatorTest {
    private val m = ColumnMapping(1, 0, 1, 2, null); private val wire = Fixtures.wire()
    private fun change(row: Int, old: Cost? = wire.currentCost) = PriceChange(wire, ImportRow(row, "D25", "x", 220_000, ""), Cost("roll", 220_000), old, emptyList(), MatchKey.SUPPLIER_CODE)
    @Test fun `empty sheet and nothing approved`() {
        assertEquals(listOf(ImportBlocker.EmptySheet), ImportValidator.priceBlockers(ParseResult(emptyList(), emptyList()), emptyList(), m, 3, emptyMap()).take(1))
        assertTrue(ImportBlocker.NothingApproved in ImportValidator.priceBlockers(ParseResult(listOf(ImportRow(2, "D25", "x", 1, "")), emptyList()), emptyList(), m, 3, mapOf("p1" to wire)))
    }
    @Test fun `bad mapping is rejected`() {
        assertTrue(ImportValidator.priceBlockers(parsedOk, listOf(change(2)), m.copy(priceCol = 0), 3, current).any { it is ImportBlocker.BadMapping })
        assertTrue(ImportValidator.priceBlockers(parsedOk, listOf(change(2)), m.copy(priceCol = 9), 3, current).any { it is ImportBlocker.BadMapping })
    }
    @Test fun `two rows hitting one product are a duplicate target`() {
        assertEquals(listOf(ImportBlocker.DuplicateTarget("p1", listOf(3, 4))), ImportValidator.priceBlockers(parsedOk, listOf(change(3), change(4)), m, 3, current))
    }
    @Test fun `product changed after the preview is stale`() {
        val moved = wire.copy(currentCost = Cost("roll", 240_000))
        assertEquals(listOf(ImportBlocker.StaleProduct("p1")), ImportValidator.priceBlockers(parsedOk, listOf(change(3)), m, 3, mapOf("p1" to moved)))
    }
    @Test fun `more than 450 writes is blocked`() {
        val many = (1..450).map { change(it + 1) }
        assertTrue(ImportValidator.priceBlockers(parsedOk, many, m, 3, current).any { it is ImportBlocker.TooManyWrites })
    }
}
// PriceImportViewModelTest (thêm)
@Test fun `a blocker leaves the store untouched and invalid rows alone do not block`() = runTest { /* file có dòng giá "liên hệ" + 1 dòng hợp lệ: Applied(1), dòng lỗi nằm trong skipped; file rỗng: Blocked([EmptySheet]) và currentCost không đổi */ }
@Test fun `applying twice with the same import id changes stock once`() = runTest { /* StockImportViewModel.apply() hai lần: tồn tăng một lần (InMemory trả Applied rồi Blocked hoặc Applied(0) không ghi) */ }
// FirestoreRepositoriesTest (thêm, emulator)
@Test fun `one missing product fails the whole price import batch`() = runBlocking {
    products.upsert(Fixtures.wire())
    val r = imports.applyPriceImport("s1", mapping, listOf(changeFor("p1"), changeFor("ghost")))
    assertTrue(r is ImportCommitResult.Failed); assertEquals(Cost("roll", 200_000), products.get("p1")!!.currentCost)
}
@Test fun `stock import applied twice with one id changes stock once`() { /* movement id trùng bị rules từ chối cả batch lần hai */ }
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew.bat :app:testDebugUnitTest --tests "*ImportValidatorTest" --tests "*PriceImportViewModelTest" --tests "*StockImportViewModelTest"`
Expected: FAIL.

- [ ] **Step 3: Implement** `ImportValidator`, hai `ImportRepository`, nối ViewModel (`widestRow` lấy từ `XlsxReader.read`). ViewModel gọi validator trước, có blocker thì trả `Blocked` và không gọi repository; trước khi áp giá, đọc lại sản phẩm hiện tại để kiểm `StaleProduct`.

- [ ] **Step 4: Run to verify it passes**

Run: như Step 2 cộng `--tests "*PriceImportPlannerTest" --tests "*PriceListParserTest" --tests "*StockImportPlannerTest"`, rồi emulator `--tests "*FirestoreRepositoriesTest"`.
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat(import): validate before commit, single-batch atomic apply, idempotent stock import"
```

---

### Task 7: Độ tin cậy của trợ lý

**Files:**
- Create: `domain/assistant/AssistantFailure.kt`, `data/ai/FailureMapper.kt`
- Modify: `domain/assistant/ChatAgent.kt`, `domain/assistant/DailyQuota.kt`, `data/ai/FirebaseAiModelGateway.kt`, `data/ai/AssistantConfig.kt`, `feature/assistant/AssistantViewModel.kt`
- Test: `domain/assistant/ChatAgentTest.kt`, `domain/assistant/DailyQuotaTest.kt`, `feature/assistant/AssistantViewModelTest.kt`, `data/ai/FailureMapperTest.kt`

**Interfaces:**
- Consumes: `ModelGateway`, `ChatAgent`, `AgentAnswer`, `DailyQuota` (GĐ2 Task 21-22)
- Produces:

```kotlin
sealed interface AssistantFailure {
    object Offline : AssistantFailure; object Timeout : AssistantFailure; object RateLimited : AssistantFailure
    data class Server(val code: Int?) : AssistantFailure; object Unauthorized : AssistantFailure
    object InvalidResponse : AssistantFailure; data class Unknown(val message: String?) : AssistantFailure
}
val AssistantFailure.isTransient: Boolean            // Timeout, RateLimited, Server
class ModelException(val failure: AssistantFailure, cause: Throwable? = null) : Exception(cause)
object RetryPolicy { const val MAX_RETRIES = 2; val BACKOFF_MS = listOf(500L, 1500L) }
// AgentAnswer(text, sources, usedFallback, val failure: AssistantFailure? = null)
// ChatItem.Assistant(..., val failure: AssistantFailure? = null);  AssistantUiState(..., val lastFailure: AssistantFailure? = null)
// DailyQuota.refund()                              // giảm bộ đếm của ngày hiện tại, không âm
// AssistantConfig.REQUEST_TIMEOUT_MS = 30_000L
// object FailureMapper { fun map(t: Throwable): AssistantFailure }
```

Quy tắc: `FirebaseAiModelGateway.generate` bọc `withTimeout(REQUEST_TIMEOUT_MS)` và đổi mọi exception (trừ `CancellationException` ngoài timeout) thành `Result.failure(ModelException(FailureMapper.map(e), e))`. `FailureMapper`: `UnknownHostException`/`ConnectException` → `Offline`; `SocketTimeoutException`/`TimeoutCancellationException` → `Timeout`; các lớp ngoại lệ của Firebase AI SDK ánh xạ theo tên lớp thật trong SDK đã cài (lỗi hạn mức → `RateLimited`, 5xx → `Server`, App Check hoặc quyền → `Unauthorized`, phản hồi hỏng → `InvalidResponse`); còn lại → `Unknown`. `ChatAgent` thử lại **từng lần gọi gateway** (không thử lại cả vòng công cụ) khi `failure.isTransient`, tối đa `MAX_RETRIES` lần với `delay(BACKOFF_MS[i])`; `Offline` không thử lại. Một lần `ask` chỉ trừ một lượt. Hết lần thử hoặc lỗi không tạm thời thì đường lui như GĐ2, `AgentAnswer.failure` điền loại lỗi. Hoàn lượt (`quota.refund()`) khi không có câu trả lời vì `Offline`, `Timeout`, `RateLimited`, `Server`, hoặc bị hủy. `AssistantViewModel.clear()` hủy request đang chạy, không để câu trả lời muộn chèn vào cuộc trò chuyện đã xóa; hủy không tạo `ChatItem` lỗi.

- [ ] **Step 1: Write the failing tests**

```kotlin
// ChatAgentTest (thêm; FakeGateway nhận Result<ModelReply>, lỗi là Result.failure(ModelException(...)))
private fun fail(f: AssistantFailure) = Result.failure<ModelReply>(ModelException(f))
@Test fun `transient failures are retried with backoff then succeed`() = runTest {
    val gw = FakeGateway(fail(AssistantFailure.Timeout), fail(AssistantFailure.Timeout), Result.success(ModelReply.Text("ok")))
    val a = agent(gw).ask("chào", null, emptyList())
    assertEquals("ok", a.text); assertEquals(3, gw.calls); assertEquals(2_000L, currentTime)       // 500 + 1500
}
@Test fun `three transient failures fall back with the failure attached`() = runTest {
    val gw = FakeGateway(fail(AssistantFailure.RateLimited)); val a = agent(gw).ask("dây điện 2.5", null, emptyList())
    assertEquals(3, gw.calls); assertTrue(a.usedFallback); assertEquals(AssistantFailure.RateLimited, a.failure)
}
@Test fun `offline and unauthorized are not retried`() = runTest {
    listOf(AssistantFailure.Offline, AssistantFailure.Unauthorized).forEach { f ->
        val gw = FakeGateway(fail(f)); agent(gw).ask("x", null, emptyList()); assertEquals(1, gw.calls) }
    assertEquals(0L, currentTime)
}
@Test fun `exhausted quota never reaches the gateway`() = runTest { /* limit = 0 → gw.calls == 0, text bắt đầu bằng QUOTA_TEXT */ }
@Test fun `no answer because of infrastructure refunds the quota, a real answer does not`() = runTest {
    val quota = DailyQuota(FakeQuotaStore(), clock, zone, 5)
    agentWith(quota, FakeGateway(fail(AssistantFailure.Offline))).ask("x", null, emptyList()); assertEquals(5, quota.remaining())
    agentWith(quota, FakeGateway(Result.success(ModelReply.Text("ok")))).ask("x", null, emptyList()); assertEquals(4, quota.remaining())
}
// DailyQuotaTest (thêm): refund không đưa bộ đếm xuống dưới 0.
// FailureMapperTest
@Test fun `maps java exceptions and defaults to unknown`() {
    assertEquals(AssistantFailure.Offline, FailureMapper.map(UnknownHostException()))
    assertEquals(AssistantFailure.Timeout, FailureMapper.map(SocketTimeoutException()))
    assertTrue(FailureMapper.map(IllegalStateException("boom")) is AssistantFailure.Unknown)
}
// AssistantViewModelTest (thêm)
@Test fun `clear while loading cancels the request and no late answer appears`() = runTest {
    val gate = CompletableDeferred<Unit>(); val gw = FakeGateway(ok("x")).apply { before = { gate.await() } }; val v = vm(gw)
    v.send("a", null); runCurrent(); v.clear(); gate.complete(Unit); advanceUntilIdle()
    assertTrue(v.state.value.items.isEmpty()); assertFalse(v.state.value.loading)
}
@Test fun `cancellation does not create an error item and keeps the typed failure for real errors`() = runTest {
    val v = vm(FakeGateway(fail(AssistantFailure.Timeout))); v.send("dây điện", null); advanceUntilIdle()
    assertEquals(AssistantFailure.Timeout, (v.state.value.items.last() as ChatItem.Assistant).failure)
    assertEquals(AssistantFailure.Timeout, v.state.value.lastFailure)
}
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew.bat :app:testDebugUnitTest --tests "*ChatAgentTest" --tests "*DailyQuotaTest" --tests "*FailureMapperTest" --tests "*AssistantViewModelTest"`
Expected: FAIL.

- [ ] **Step 3: Implement** theo Interfaces. `CancellationException` trong `ChatAgent` hoàn lượt rồi ném lại.

- [ ] **Step 4: Run to verify it passes**

Run: như Step 2.
Expected: PASS. Nếu quét phiếu (Task 31 của plan phiếu) đã làm: cho `FirebaseSlipExtractor` dùng cùng `FailureMapper` và `withTimeout`, thêm 1 test cho `SlipScanner`; chưa làm thì bỏ qua.

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat(assistant): typed failures, bounded retry with backoff, quota refund and cancellation"
```

---

### Task 8: Xác minh và bàn giao

**Files:**
- Modify: `.gitignore` (thêm `.vscode/`)
- Create: `docs/backend/phase3-verification.md`

**Interfaces:** không có.

- [ ] **Step 1: Run the full unit suite sequentially**

Run: `./gradlew.bat :app:testDebugUnitTest --rerun-tasks`
Expected: `BUILD SUCCESSFUL`, 0 test fail. Ghi số task thực thi và số test.

- [ ] **Step 2: Run rules and emulator suites**

Run: `firebase emulators:exec --only firestore "npm --prefix firebase/rules-tests test"` và (emulator đang chạy, máy hoặc thiết bị ảo sẵn sàng) `./gradlew.bat :app:connectedDebugAndroidTest --tests "*FirestoreRepositoriesTest"`
Expected: PASS cả hai. Máy không chạy được emulator: ghi rõ "chưa chạy" cùng lý do vào báo cáo, không ghi là đạt.

- [ ] **Step 3: Build the APK after the tests**

Run: `./gradlew.bat :app:assembleDebug`
Expected: `BUILD SUCCESSFUL`, và `app/build/outputs/apk/debug/app-debug.apk` tồn tại (ghi kích thước và thời gian sửa).

- [ ] **Step 4: Check the diff and workspace**

Run: `git diff --check` (Expected: không có output) rồi thêm `.vscode/` vào `.gitignore` và `git status --short` (Expected: `.vscode/` không còn untracked).

- [ ] **Step 5: Write `docs/backend/phase3-verification.md` and commit**

Nội dung bắt buộc, mỗi mục có bằng chứng (lệnh, kết quả, số liệu):
1. Kết quả Step 1-4.
2. Ma trận rules (từ `rules.test.js`) và kết quả test "8 hàng": rules nào được giữ (có hay không có liên kết movement với hóa đơn).
3. Bằng chứng idempotency: tên các test emulator đã pass (bán lặp, nhập lặp, thu trả lặp, offline `Queued` rồi `AlreadyCommitted`).
4. Seed: kết quả `createMissing` khi offline.
5. Cảnh báo còn lại (SDK XML mismatch, icon deprecated, điều kiện UI luôn true) ghi là ngoài phạm vi.
6. Giới hạn đã biết: `StaleProduct` kiểm tra trước khi ghi nên còn khe hở rất nhỏ giữa kiểm tra và ghi; `Queued` không báo được nếu server từ chối sau đó (rules chặn bản lặp nhưng người dùng không được báo); import tối đa 450 writes; seed chạy lại mỗi lần đăng nhập nên hàng starter bị xóa tay sẽ được tạo lại (hiện app chưa có chức năng xóa hàng).
7. Ghi chú migration: không đổi schema; phải deploy `firestore.rules` cùng lúc với bản app mới (`firebase deploy --only firestore:rules`); bản app cũ ghi movement thiếu `type`/`refId` sẽ bị rules mới từ chối.
8. Dòng "Chưa chạy hoặc chụp giao diện trên thiết bị" nếu đúng như vậy.

```bash
git add -A && git commit -m "docs(backend): phase 3 verification report and workspace cleanup"
```

**Handoff gate:** chỉ bàn giao khi báo cáo có bằng chứng cho: unit tests, APK, idempotency, seed retry, ma trận rules.

---

## Ngoài phạm vi

UI/navigation, màn hình báo trạng thái seed hay import, phân quyền theo vai trò, trả hàng, hủy hóa đơn (rules hiện chặn mọi sửa hóa đơn, nên cần plan riêng khi làm), App Check cho Firestore, các cảnh báo build.

## Extension Log

| Ngày | Thay đổi | Lý do |
|---|---|---|
| 2026-12-06 | Bản đầu tiên của plan giai đoạn 3 | Review giai đoạn 2 |
| 2026-12-06 | Rules làm trước (Task 1), thay "transaction guard" bằng create-only + khóa ổn định | Transaction thất bại khi offline |
| 2026-12-06 | Thêm Task 3 (chống ghi đè), phiếu thu trả idempotent, Dashboard qua nửa đêm, giới hạn 450 writes cho import | Rủi ro review không nêu |
