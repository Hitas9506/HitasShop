# Store Manager (Quản lý bán hàng) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** App Android (Kotlin) cho cửa hàng gia đình: tồn kho theo đơn vị quy đổi (cuộn/mét), hóa đơn bán và nhập, công nợ hai chiều, doanh thu, ba mức giá, nạp bảng giá Excel nhà cung cấp.

**Architecture:** Ba lớp tách bạch. `domain` là Kotlin thuần (tiền, số lượng, giá vốn, định giá, dựng hóa đơn) và test bằng JUnit không cần Android. `data` cài các interface repository bằng Firestore (và bản in-memory để test và chạy demo). `feature` là giao diện Compose + ViewModel chỉ biết interface. Mọi logic tính tiền nằm ở `domain`, repository chỉ ghi kết quả.

**Tech Stack:** Kotlin, Jetpack Compose, Hilt, Firebase (Firestore, Auth email), JUnit4, kotlinx-coroutines-test, kxml2 (chỉ cho test).

**Spec:** [Thiết kế app quản lý bán hàng (Android + Firebase)](https://claude.ai/artifact/J6GpCGLjh1JkMpKVJmGt2x) (đã duyệt, giai đoạn 1). Người thực thi đọc cả spec và plan.

## Global Constraints

Từ spec (nguyên văn giá trị):
- Android, ngôn ngữ **Kotlin**, backend **Firebase** (Firestore + Firebase Auth đăng nhập email), không có server riêng.
- Bật lưu offline của Firestore. Cửa hàng mất mạng vẫn bán được.
- Số lượng là `Long`, tính bằng **đơn vị nhỏ nhất** (ví dụ cm). Không dùng `Double`/`Float` cho số lượng hay tiền.
- Tiền là `Long` đồng VND.
- Ba mức giá: `RETAIL` (lẻ), `CONTRACTOR` (thợ), `WALK_IN` (vãng lai).
- Giá bán theo bộ ba (hàng, đơn vị, mức khách), mỗi giá là `FIXED` hoặc `MARKUP_BP` (giá vốn cộng phần trăm lời, tính bằng basis point: 2500 = 25%).
- Giá vốn **bình quân** dùng tính lời gộp. Mỗi dòng hóa đơn bán ghi giá vốn lúc bán.
- Người bán sửa giá từng dòng ngay trên hóa đơn, chỉ áp dụng lần bán đó. Dòng hóa đơn ghi cả giá niêm yết và giá bán thực tế. Giá thấp hơn giá vốn thì cảnh báo nhưng vẫn cho bán.
- Công nợ hai chiều. Trả nợ ghi theo từng khách hoặc nhà cung cấp, không gán vào hóa đơn, cho trả từng phần.
- Bán thiếu kho thì chặn. Offline đồng bộ làm kho âm thì đánh dấu để kiểm tra.
- Hóa đơn xem trên app và chia sẻ dạng ảnh hoặc PDF. Không in nhiệt.
- Nạp bảng giá Excel: so với hàng hiện có, hiện bảng giá cũ và mới, người dùng duyệt rồi mới áp dụng. Quy cột lưu theo từng nhà cung cấp.
- Giai đoạn 1 không làm: phân quyền, trả hàng, chiết khấu cả hóa đơn, tự lấy giá từ web, quét ảnh hoặc PDF bảng giá, in nhiệt, bán online, chatbot (giai đoạn 2).

Quyết định của plan (spec để người xây quyết, người dùng có thể đổi):
- Package gốc `com.example.hitasshop`, `minSdk 26` (dùng `java.time`), giao diện tiếng Việt.
- **Giá bán theo phần trăm tính trên giá nhập hiện hành** (`Product.currentCost`, cập nhật khi nhập hàng hoặc duyệt bảng giá nhà cung cấp), không tính trên giá vốn bình quân. Lý do: để "giá cập nhật theo thị trường" đúng ý. Giá vốn bình quân chỉ dùng cho lời gộp.
- Làm tròn giá theo phần trăm đến 100 đồng (`PriceResolver.ROUNDING`).
- Ghi hóa đơn bằng `WriteBatch` + `FieldValue.increment`, không dùng transaction, vì transaction Firestore thất bại khi offline.
- Đọc `.xlsx` tự viết bằng `java.util.zip` + `XmlPullParser`, không thêm thư viện Excel nặng.
- Mọi dữ liệu nằm dưới `stores/{storeId}/...`, `storeId` là hằng số cấu hình.
- Phiên bản thư viện: lấy bản ổn định mới nhất qua version catalog và Firebase BoM, không ghim số cụ thể trong plan.

## Review Focus

Các tình huống spec ngầm hiểu nhưng không nói. Mỗi dòng có test ở task chủ.

1. Nhập số lượng kiểu Việt `1,5` (dấu phẩy) phải ra 150 cm, và `0,005` mét (không ra số nguyên cm) phải bị từ chối. Task 2.
2. Một giỏ có hai dòng cùng một hàng (1 cuộn + 3 mét) mà tổng vượt kho dù từng dòng thì đủ: phải bị chặn. Task 5.
3. Khách vãng lai (không chọn khách) mà trả thiếu: phải bị từ chối, không ghi nợ cho ai. Task 5.
4. Bán đúng hết số tồn còn lại: giá trị kho về đúng 0, không dư lẻ do làm tròn. Task 3.
5. File Excel có dòng tiêu đề phía trên, ô trống giữa hàng, giá viết kiểu `230.000` hoặc `230.000đ`: nạp không sai giá, dòng lỗi được báo chứ không im lặng bỏ. Task 15, 16.

## Cách mở rộng plan này

- **Mốc độc lập.** Mỗi task kết thúc bằng thứ chạy và test được. Làm đến task nào dừng được ở task đó. Mốc: M1 = Task 1-6 (lõi), M2 = Task 7-9 (dữ liệu + danh mục hàng), M3 = Task 10-12 (nhập, bán, công nợ), M4 = Task 13-14 (báo cáo, chia sẻ hóa đơn), M5 = Task 15-17 (nạp Excel).
- **Chỉ qua interface.** `feature` chỉ phụ thuộc interface trong `domain.repo`. Thêm nguồn dữ liệu (ví dụ chatbot giai đoạn 2) chỉ cần đọc các interface này, không đụng code giai đoạn 1.
- **Thêm trường vào model:** thêm có giá trị mặc định, mapper Firestore bỏ qua trường lạ và dùng mặc định khi thiếu trường, nên dữ liệu cũ vẫn đọc được. Mọi document có `schemaVersion: Int` (hiện là 1).
- **Nhiều cửa hàng sau này:** không cần đổi dữ liệu, chỉ đổi `storeId` lấy từ đâu.
- **Thêm task giữa chừng:** dùng mẫu Task ở dưới, đặt vào mốc phù hợp, ghi một dòng vào mục "Extension Log" cuối file. Đổi quyết định thì sửa mục "Quyết định của plan" và ghi vào log, không sửa ngầm.

---

## Cấu trúc file

```
app/src/main/java/com/example/hitasshop/
  core/StorePaths.kt
  domain/model/Models.kt            # dữ liệu thuần
  domain/Quantities.kt              # parse/format số lượng
  domain/Money.kt                   # LineMath, Costing, StockState
  domain/PriceResolver.kt
  domain/SaleBuilder.kt             # SaleDraft, SaleOutcome, InvoiceNumber
  domain/PurchaseBuilder.kt         # PurchaseDraft, PurchaseOutcome, Ledger
  domain/Report.kt                  # tổng hợp doanh thu
  domain/import/                    # MoneyParser, PriceListParser, PriceImportPlanner, StockImportPlanner
  domain/repo/                      # interface repository
  data/memory/                      # InMemory* (test + demo)
  data/firestore/                   # Firestore* + mapper
  data/excel/XlsxReader.kt
  feature/{auth,catalog,purchase,sale,parties,dashboard,invoice,importer}/
firestore.rules, firebase.json
```

---

### Task 1: Khung dự án, Firebase, đăng nhập, quy tắc bảo mật

**Files:**
- Create: Gradle project (`settings.gradle.kts`, `app/build.gradle.kts`, version catalog), `app/google-services.json` (người dùng tải từ Firebase Console), `StoreManagerApp.kt`, `core/StorePaths.kt`, `feature/auth/AuthViewModel.kt`, `feature/auth/LoginScreen.kt`, `firestore.rules`, `firebase.json`
- Test: `core/StorePathsTest.kt`, `feature/auth/AuthViewModelTest.kt`

**Interfaces:**
- Produces:
  - `class StorePaths(val storeId: String) { val products: String; val customers: String; val suppliers: String; val sales: String; val purchases: String; val payments: String; val movements: String; val members: String }` (mỗi giá trị dạng `"stores/$storeId/<name>"`)
  - `interface AuthGateway { suspend fun signIn(email: String, password: String): Result<Unit>; fun isSignedIn(): Boolean; fun signOut() }`
  - `sealed interface AuthState { object Idle; object Loading; object SignedIn; data class Error(val message: String) }`
  - `class AuthViewModel(gateway: AuthGateway) { val state: StateFlow<AuthState>; fun signIn(email: String, password: String) }`

- [ ] **Step 1: Write the failing tests**

```kotlin
class StorePathsTest {
    @Test fun `paths live under the store`() {
        val p = StorePaths("family")
        assertEquals("stores/family/products", p.products)
        assertEquals("stores/family/members", p.members)
    }
}
class AuthViewModelTest {
    @Test fun `blank email is rejected without calling the gateway`() = runTest {
        val gw = FakeAuthGateway()
        val vm = AuthViewModel(gw)
        vm.signIn("  ", "secret")
        assertTrue(vm.state.value is AuthState.Error)
        assertEquals(0, gw.calls)
    }
    @Test fun `successful sign in moves to SignedIn`() = runTest {
        val vm = AuthViewModel(FakeAuthGateway())
        vm.signIn("a@b.com", "secret")
        assertEquals(AuthState.SignedIn, vm.state.value)
    }
}
```
(`FakeAuthGateway` trong thư mục test, đếm số lần `signIn`, trả `Result.success` mặc định.)

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "com.example.hitasshop.*"`
Expected: FAIL, class chưa định nghĩa.

- [ ] **Step 3: Implement**

Tạo project Android (Compose, Hilt), thêm Firebase BoM, Firestore, Auth. Cài `StorePaths`, `AuthViewModel`, `LoginScreen`, và `FirebaseAuthGateway` dùng `signInWithEmailAndPassword`. Trong `StoreManagerApp` bật rõ ràng bộ nhớ đệm offline bền vững của Firestore. Màn hình đầu: chưa đăng nhập thì hiện `LoginScreen`. Viết `firestore.rules` đúng nội dung dưới và `firebase.json` trỏ tới nó:

```
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    match /stores/{storeId}/{document=**} {
      allow read, write: if request.auth != null
        && exists(/databases/$(database)/documents/stores/$(storeId)/members/$(request.auth.uid));
    }
  }
}
```

- [ ] **Step 4: Run tests, then verify rules by hand**

Run: `./gradlew :app:testDebugUnitTest`
Expected: PASS.
Thủ công: tạo project Firebase, bật Email/Password, thêm tài khoản người nhà, tạo tay document `stores/family/members/<uid>` trong Console, deploy rules. Dùng Rules Playground: user có member đọc được `stores/family/products/x`, user không có member bị từ chối. Chạy app, đăng nhập được.

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat: project scaffold, firebase auth, store paths, security rules"
```

---

### Task 2: Models và số lượng (parse, hiển thị)

**Files:**
- Create: `domain/model/Models.kt`, `domain/Quantities.kt`
- Test: `domain/QuantitiesTest.kt`, `domain/Fixtures.kt` (fixture dùng chung cho test)

**Interfaces:**
- Produces: các model trong `Models.kt` (Step 3), và
  - `object Quantities { fun parse(text: String, factor: Long): Long?; fun format(qtyBase: Long, units: List<UnitDef>): String }`
  - `Fixtures.wire(stockBase: Long = 2500L, stockValue: Long = 500_000L): Product`: sản phẩm `id = "p1"`, tên "Dây điện 2.5", đơn vị `UnitDef("roll","cuộn",1000)`, `UnitDef("m","m",100)`, `UnitDef("cm","cm",1)`, `purchaseUnitId = "roll"`, `currentCost = Cost("roll", 200_000L)`, giá `RETAIL`: `FIXED` cuộn 230_000, `FIXED` m 25_000.

- [ ] **Step 1: Write the failing test**

```kotlin
class QuantitiesTest {
    private val units = Fixtures.wire().units
    @Test fun `parse metres to cm`() { assertEquals(250L, Quantities.parse("2.5", 100)) }
    @Test fun `parse accepts Vietnamese decimal comma`() { assertEquals(150L, Quantities.parse("1,5", 100)) }
    @Test fun `parse whole rolls`() { assertEquals(3000L, Quantities.parse("3", 1000)) }
    @Test fun `parse trims spaces`() { assertEquals(2L, Quantities.parse(" 2 ", 1)) }
    @Test fun `parse rejects fractions of a base unit`() { assertNull(Quantities.parse("0,005", 100)) }
    @Test fun `parse rejects zero negative blank and text`() {
        listOf("0", "-1", "", "abc").forEach { assertNull(it, Quantities.parse(it, 100)) }
    }
    @Test fun `format splits into units largest first`() {
        assertEquals("2 cuộn 4 m 30 cm", Quantities.format(2430, units))
        assertEquals("1 cuộn", Quantities.format(1000, units))
    }
    @Test fun `format zero and negative`() {
        assertEquals("0 cm", Quantities.format(0, units))
        assertEquals("-2 m 50 cm", Quantities.format(-250, units))
    }
    @Test fun `format single unit`() {
        assertEquals("15 cái", Quantities.format(15, listOf(UnitDef("u", "cái", 1))))
    }
}
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "*QuantitiesTest"`
Expected: FAIL, `Quantities` chưa định nghĩa.

- [ ] **Step 3: Implement**

`Models.kt` (đây là các quyết định về tên và kiểu mà task sau dựa vào):

```kotlin
enum class PriceTier { RETAIL, CONTRACTOR, WALK_IN }
enum class PriceKind { FIXED, MARKUP_BP }
enum class PartyType { CUSTOMER, SUPPLIER }
data class UnitDef(val id: String, val name: String, val factor: Long)   // factor = số đơn vị gốc trong 1 đơn vị; đơn vị gốc factor = 1
data class Cost(val unitId: String, val amount: Long)                     // giá của 1 đơn vị unitId
data class PriceRule(val unitId: String, val tier: PriceTier, val kind: PriceKind, val value: Long)
data class Product(
    val id: String, val name: String, val category: String,
    val units: List<UnitDef>, val purchaseUnitId: String,
    val specs: Map<String, String> = emptyMap(),
    val stockBase: Long = 0, val stockValue: Long = 0,
    val currentCost: Cost? = null,
    val prices: List<PriceRule> = emptyList(),
    val supplierCodes: Map<String, String> = emptyMap(),   // supplierId -> mã hàng của nhà đó
)
data class Customer(val id: String, val name: String, val phone: String = "",
                    val defaultTier: PriceTier = PriceTier.RETAIL, val balance: Long = 0)
data class Supplier(val id: String, val name: String, val phone: String = "", val balance: Long = 0,
                    val importMapping: ColumnMapping? = null)
data class ColumnMapping(val headerRows: Int, val codeCol: Int, val nameCol: Int?, val priceCol: Int, val unitCol: Int?)
data class SaleLine(val productId: String, val productName: String, val unitId: String, val unitName: String,
                    val factor: Long, val qtyBase: Long, val listPrice: Long, val unitPrice: Long,
                    val lineTotal: Long, val costTotal: Long)
data class SaleInvoice(val id: String, val number: String, val customerId: String?, val customerName: String,
                       val tier: PriceTier, val lines: List<SaleLine>, val total: Long, val paid: Long,
                       val debt: Long, val createdAt: Instant)
data class PurchaseLine(val productId: String, val productName: String, val unitId: String, val unitName: String,
                        val factor: Long, val qtyBase: Long, val unitCost: Long, val lineTotal: Long)
data class PurchaseInvoice(val id: String, val number: String, val supplierId: String, val supplierName: String,
                           val lines: List<PurchaseLine>, val total: Long, val paid: Long, val debt: Long,
                           val createdAt: Instant)
data class Payment(val id: String, val partyType: PartyType, val partyId: String, val amount: Long,
                   val note: String, val createdAt: Instant)
```

`Quantities.parse`: đổi `,` thành `.`, đọc bằng `BigDecimal`, nhân `factor`, chỉ nhận kết quả nguyên dương, ngoài ra `null`. `Quantities.format`: dấu âm đứng trước, tách theo đơn vị từ factor lớn xuống nhỏ, bỏ phần bằng 0, nếu tất cả bằng 0 thì hiện `0 <tên đơn vị nhỏ nhất>`, các phần cách nhau bằng khoảng trắng.

- [ ] **Step 4: Run to verify it passes**

Run: `./gradlew :app:testDebugUnitTest --tests "*QuantitiesTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat(domain): models and quantity parse/format"
```

---

### Task 3: Tính tiền dòng hàng và giá vốn bình quân

**Files:**
- Create: `domain/Money.kt`
- Test: `domain/MoneyTest.kt`

**Interfaces:**
- Consumes: `Cost`, `Product`, `UnitDef` (Task 2)
- Produces:
  - `object LineMath { fun lineTotal(unitPrice: Long, qtyBase: Long, factor: Long): Long }`: `unitPrice × qtyBase ÷ factor`, làm tròn nửa lên.
  - `data class StockState(val stockBase: Long, val stockValue: Long, val costAmount: Long, val costFactor: Long)`: giá nhập hiện hành = `costAmount` cho `costFactor` đơn vị gốc. Không có giá thì `(0, 1)`.
  - `fun Product.stockState(): StockState`: từ `stockBase`, `stockValue`, `currentCost` và `units` của sản phẩm.
  - `object Costing { fun saleCost(s: StockState, qtyBase: Long): Long; fun afterSale(s: StockState, qtyBase: Long, cost: Long): StockState; fun afterPurchase(s: StockState, qtyBase: Long, lineCost: Long, newCostAmount: Long, newCostFactor: Long): StockState }`

- [ ] **Step 1: Write the failing test**

```kotlin
class MoneyTest {
    @Test fun `line total for metres`() { assertEquals(62_500L, LineMath.lineTotal(25_000, 250, 100)) }
    @Test fun `line total for a whole roll`() { assertEquals(230_000L, LineMath.lineTotal(230_000, 1000, 1000)) }
    @Test fun `line total rounds half up`() { assertEquals(167L, LineMath.lineTotal(333, 1, 2)) }
}
class CostingTest {
    private val s = StockState(1000, 200_000, 200_000, 1000)
    @Test fun `sale cost is proportional to stock value`() { assertEquals(60_000L, Costing.saleCost(s, 300)) }
    @Test fun `selling all remaining stock costs exactly the stock value`() {
        assertEquals(200_000L, Costing.saleCost(s, 1000))
        assertEquals(StockState(0, 0, 200_000, 1000), Costing.afterSale(s, 1000, 200_000))
    }
    @Test fun `selling more than stock uses the current cost`() { assertEquals(300_000L, Costing.saleCost(s, 1500)) }
    @Test fun `stock value never goes negative`() {
        val low = s.copy(stockBase = 100, stockValue = 20_000)
        val after = Costing.afterSale(low, 150, Costing.saleCost(low, 150))
        assertEquals(-50L, after.stockBase)
        assertEquals(0L, after.stockValue)
    }
    @Test fun `purchases average the stock value and refresh current cost`() {
        val first = Costing.afterPurchase(StockState(0, 0, 0, 1), 1000, 200_000, 200_000, 1000)
        val second = Costing.afterPurchase(first, 1000, 240_000, 240_000, 1000)
        assertEquals(StockState(2000, 440_000, 240_000, 1000), second)
    }
    @Test fun `purchase into negative stock restarts value from the purchase`() {
        val neg = StockState(-50, 0, 200_000, 1000)
        assertEquals(StockState(950, 200_000, 200_000, 1000),
            Costing.afterPurchase(neg, 1000, 200_000, 200_000, 1000))
    }
}
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "*MoneyTest" --tests "*CostingTest"`
Expected: FAIL.

- [ ] **Step 3: Implement**

`saleCost`: nếu `stockBase >= qtyBase && stockBase > 0` thì `round(stockValue × qtyBase ÷ stockBase)`, ngược lại `LineMath.lineTotal(costAmount, qtyBase, costFactor)`. `afterSale`: `stockBase - qtyBase`, `stockValue = max(stockValue - cost, 0)`, và bằng 0 khi `stockBase` sau bán bằng 0. `afterPurchase`: `stockValue = max(stockValue, 0) + lineCost`, cộng `qtyBase`, đổi `costAmount/costFactor` sang giá nhập mới.

- [ ] **Step 4: Run to verify it passes**

Run: `./gradlew :app:testDebugUnitTest --tests "*MoneyTest" --tests "*CostingTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat(domain): line math and weighted-average costing"
```

---

### Task 4: Định giá theo mức khách

**Files:**
- Create: `domain/PriceResolver.kt`
- Test: `domain/PriceResolverTest.kt`

**Interfaces:**
- Consumes: `Product`, `PriceRule`, `Cost`, `LineMath` (Task 2, 3)
- Produces: `object PriceResolver { const val ROUNDING: Long = 100; fun costPerUnit(p: Product, unitId: String): Long?; fun price(p: Product, unitId: String, tier: PriceTier): Long? }`
  - `costPerUnit` = `LineMath.lineTotal(cost.amount, unit.factor, costUnit.factor)`, `null` nếu chưa có `currentCost` hoặc đơn vị không tồn tại.
  - `price`: không có rule thì `null`; `FIXED` trả `value`; `MARKUP_BP` trả `costPerUnit × (10000 + value) ÷ 10000` làm tròn tới `ROUNDING`, `null` nếu chưa có giá nhập.

- [ ] **Step 1: Write the failing test**

```kotlin
class PriceResolverTest {
    private fun wire(cost: Long = 200_000) = Fixtures.wire().copy(
        currentCost = Cost("roll", cost),
        prices = listOf(
            PriceRule("m", PriceTier.RETAIL, PriceKind.MARKUP_BP, 2500),
            PriceRule("m", PriceTier.WALK_IN, PriceKind.MARKUP_BP, 3000),
            PriceRule("roll", PriceTier.RETAIL, PriceKind.FIXED, 230_000),
        ))
    @Test fun `markup on the current cost`() {
        assertEquals(25_000L, PriceResolver.price(wire(), "m", PriceTier.RETAIL))
        assertEquals(26_000L, PriceResolver.price(wire(), "m", PriceTier.WALK_IN))
    }
    @Test fun `fixed price ignores cost changes and markup follows them`() {
        val up = wire(cost = 240_000)
        assertEquals(230_000L, PriceResolver.price(up, "roll", PriceTier.RETAIL))
        assertEquals(30_000L, PriceResolver.price(up, "m", PriceTier.RETAIL))
    }
    @Test fun `markup rounds to 100 dong`() {
        assertEquals(25_400L, PriceResolver.price(wire(cost = 203_300), "m", PriceTier.RETAIL))
    }
    @Test fun `no rule means no price`() { assertNull(PriceResolver.price(wire(), "roll", PriceTier.CONTRACTOR)) }
    @Test fun `markup without a known cost means no price`() {
        assertNull(PriceResolver.price(wire().copy(currentCost = null), "m", PriceTier.RETAIL))
    }
}
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "*PriceResolverTest"`
Expected: FAIL.

- [ ] **Step 3: Implement** `PriceResolver` theo mô tả ở Interfaces. Làm tròn nửa lên đến bội số `ROUNDING`.

- [ ] **Step 4: Run to verify it passes**

Run: `./gradlew :app:testDebugUnitTest --tests "*PriceResolverTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat(domain): price resolver with fixed and markup rules"
```

---

### Task 5: Dựng hóa đơn bán

**Files:**
- Create: `domain/SaleBuilder.kt`
- Test: `domain/SaleBuilderTest.kt`, `domain/InvoiceNumberTest.kt`

**Interfaces:**
- Consumes: `Product`, `Customer`, `SaleInvoice`, `SaleLine`, `PriceResolver`, `Costing`, `LineMath`, `Product.stockState()`
- Produces:

```kotlin
data class SaleDraftLine(val productId: String, val unitId: String, val qtyBase: Long, val overrideUnitPrice: Long? = null)
data class SaleDraft(val customerId: String?, val tier: PriceTier, val lines: List<SaleDraftLine>, val paid: Long)
data class StockEffect(val productId: String, val deltaBase: Long, val deltaValue: Long, val newCost: Cost? = null)
sealed interface SaleWarning { data class BelowCost(val productId: String, val lineTotal: Long, val costTotal: Long) : SaleWarning }
sealed interface SaleError {
    object EmptyCart : SaleError
    data class UnknownProduct(val productId: String) : SaleError
    data class UnknownUnit(val productId: String, val unitId: String) : SaleError
    data class NoPrice(val productId: String, val unitId: String) : SaleError
    data class InvalidPrice(val productId: String) : SaleError
    data class InsufficientStock(val productId: String, val available: Long, val requested: Long) : SaleError
    object DebtWithoutCustomer : SaleError
    object PaidExceedsTotal : SaleError
}
sealed interface SaleOutcome {
    data class Ok(val invoice: SaleInvoice, val stockEffects: List<StockEffect>,
                  val customerBalanceDelta: Long, val warnings: List<SaleWarning>) : SaleOutcome
    data class Rejected(val error: SaleError) : SaleOutcome
}
object SaleBuilder {
    fun build(draft: SaleDraft, products: Map<String, Product>, customer: Customer?, number: String, now: Instant): SaleOutcome
}
object InvoiceNumber { fun generate(prefix: String, now: Instant, zone: ZoneId, random: Random): String }
```

Quy tắc `build`: không có dòng → `EmptyCart`. Mỗi dòng: tìm hàng và đơn vị; `listPrice` = `PriceResolver.price` (không có rule và không có override → `NoPrice`; có override mà không có rule thì `listPrice = override`); `unitPrice` = override hoặc `listPrice`, âm → `InvalidPrice`. Kiểm tra kho **cộng dồn theo hàng** trước khi tính. Giá vốn tính tuần tự từng dòng bằng `Costing` trên `StockState` của hàng. `debt = total - paid`; `paid > total` → `PaidExceedsTotal`; `customerId == null` mà `debt > 0` → `DebtWithoutCustomer`. `customerBalanceDelta = debt`. `invoice.id = number`; tên khách là `"Khách vãng lai"` khi không có khách. `InsufficientStock.available` là `stockBase` hiện tại. Cảnh báo `BelowCost` khi `lineTotal < costTotal`.

- [ ] **Step 1: Write the failing tests**

```kotlin
class SaleBuilderTest {
    private val now = Instant.parse("2026-12-05T03:00:00Z")
    private val products = mapOf("p1" to Fixtures.wire())   // kho 2500 cm, giá trị 500_000
    private val c1 = Customer("c1", "Anh Ba")
    private fun draft(vararg l: SaleDraftLine, paid: Long = 305_000, cust: String? = "c1") =
        SaleDraft(cust, PriceTier.RETAIL, l.toList(), paid)
    private fun roll(q: Long = 1000) = SaleDraftLine("p1", "roll", q)
    private fun metres(q: Long, price: Long? = null) = SaleDraftLine("p1", "m", q, price)
    private fun ok(o: SaleOutcome) = o as SaleOutcome.Ok
    private fun err(o: SaleOutcome) = (o as SaleOutcome.Rejected).error

    @Test fun `one roll plus three metres`() {
        val r = ok(SaleBuilder.build(draft(roll(), metres(300)), products, c1, "HD1", now))
        assertEquals(305_000L, r.invoice.total)
        assertEquals(260_000L, r.invoice.lines.sumOf { it.costTotal })
        assertEquals(StockEffect("p1", -1300, -260_000), r.stockEffects.single())
        assertEquals(0L, r.customerBalanceDelta)
    }
    @Test fun `override price applies to that line only and keeps list price`() {
        val r = ok(SaleBuilder.build(draft(metres(300, 20_000), paid = 60_000), products, c1, "HD1", now))
        val line = r.invoice.lines.single()
        assertEquals(25_000L, line.listPrice); assertEquals(20_000L, line.unitPrice)
        assertEquals(60_000L, line.lineTotal)
        assertTrue(r.warnings.isEmpty())
        assertEquals(25_000L, PriceResolver.price(products.getValue("p1"), "m", PriceTier.RETAIL))
    }
    @Test fun `override below cost warns but is allowed`() {
        val r = ok(SaleBuilder.build(draft(metres(300, 18_000), paid = 54_000), products, c1, "HD1", now))
        assertEquals(listOf(SaleWarning.BelowCost("p1", 54_000, 60_000)), r.warnings)
    }
    @Test fun `stock is checked across lines of the same product`() {
        val e = err(SaleBuilder.build(draft(roll(2000), metres(600)), products, c1, "HD1", now))
        assertEquals(SaleError.InsufficientStock("p1", 2500, 2600), e)
    }
    @Test fun `partial payment becomes customer debt`() {
        val r = ok(SaleBuilder.build(draft(roll(), metres(300), paid = 100_000), products, c1, "HD1", now))
        assertEquals(205_000L, r.invoice.debt); assertEquals(205_000L, r.customerBalanceDelta)
    }
    @Test fun `walk-in without customer cannot leave debt`() {
        val e = err(SaleBuilder.build(draft(roll(), paid = 100_000, cust = null), products, null, "HD1", now))
        assertEquals(SaleError.DebtWithoutCustomer, e)
    }
    @Test fun `rejects paid over total, empty cart, no price and negative override`() {
        assertEquals(SaleError.PaidExceedsTotal, err(SaleBuilder.build(draft(roll(), paid = 999_999), products, c1, "HD1", now)))
        assertEquals(SaleError.EmptyCart, err(SaleBuilder.build(draft(paid = 0), products, c1, "HD1", now)))
        val noPrice = SaleDraft("c1", PriceTier.CONTRACTOR, listOf(roll()), 0)
        assertEquals(SaleError.NoPrice("p1", "roll"), err(SaleBuilder.build(noPrice, products, c1, "HD1", now)))
        assertEquals(SaleError.InvalidPrice("p1"), err(SaleBuilder.build(draft(metres(300, -1), paid = 0), products, c1, "HD1", now)))
    }
}
class InvoiceNumberTest {
    @Test fun `format is prefix date time and 4 random chars in store time zone`() {
        val n = InvoiceNumber.generate("HD", Instant.parse("2026-12-05T03:04:05Z"),
            ZoneId.of("Asia/Ho_Chi_Minh"), Random(1))
        assertTrue(Regex("HD261205-100405-[A-Z0-9]{4}").matches(n))
    }
}
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "*SaleBuilderTest" --tests "*InvoiceNumberTest"`
Expected: FAIL.

- [ ] **Step 3: Implement** `SaleBuilder` và `InvoiceNumber` theo quy tắc ở Interfaces. `StockEffect.deltaValue` = `stockValue` sau - trước, gộp một `StockEffect` cho mỗi hàng.

- [ ] **Step 4: Run to verify it passes**

Run: `./gradlew :app:testDebugUnitTest --tests "*SaleBuilderTest" --tests "*InvoiceNumberTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat(domain): sale builder with price override, stock and debt rules"
```

---

### Task 6: Dựng hóa đơn nhập và trả nợ

**Files:**
- Create: `domain/PurchaseBuilder.kt`
- Test: `domain/PurchaseBuilderTest.kt`

**Interfaces:**
- Consumes: `Product`, `Supplier`, `Costing`, `LineMath`, `StockEffect` (Task 5)
- Produces:

```kotlin
data class PurchaseDraftLine(val productId: String, val unitId: String, val qtyBase: Long, val unitCost: Long)
data class PurchaseDraft(val supplierId: String, val lines: List<PurchaseDraftLine>, val paid: Long)
sealed interface PurchaseError {
    object EmptyCart : PurchaseError
    data class UnknownProduct(val productId: String) : PurchaseError
    data class UnknownUnit(val productId: String, val unitId: String) : PurchaseError
    data class InvalidCost(val productId: String) : PurchaseError
    object PaidExceedsTotal : PurchaseError
}
sealed interface PurchaseOutcome {
    data class Ok(val invoice: PurchaseInvoice, val stockEffects: List<StockEffect>, val supplierBalanceDelta: Long) : PurchaseOutcome
    data class Rejected(val error: PurchaseError) : PurchaseOutcome
}
object PurchaseBuilder { fun build(draft: PurchaseDraft, products: Map<String, Product>, supplier: Supplier, number: String, now: Instant): PurchaseOutcome }
sealed interface LedgerResult { data class Ok(val newBalance: Long) : LedgerResult; object NonPositive : LedgerResult; object ExceedsBalance : LedgerResult }
object Ledger { fun pay(balance: Long, amount: Long): LedgerResult }
```

`StockEffect.newCost` = `Cost(unitId, unitCost)` của dòng nhập cuối của hàng đó. `unitCost <= 0` → `InvalidCost`. `lineTotal = LineMath.lineTotal(unitCost, qtyBase, factor)`.

- [ ] **Step 1: Write the failing test**

```kotlin
class PurchaseBuilderTest {
    private val now = Instant.parse("2026-12-05T03:00:00Z")
    private val products = mapOf("p1" to Fixtures.wire(stockBase = 0, stockValue = 0).copy(currentCost = null))
    private val s1 = Supplier("s1", "Cadivi")
    private fun ok(o: PurchaseOutcome) = o as PurchaseOutcome.Ok

    @Test fun `purchase adds stock value and records unpaid part as supplier debt`() {
        val d = PurchaseDraft("s1", listOf(PurchaseDraftLine("p1", "roll", 1000, 200_000)), paid = 150_000)
        val r = ok(PurchaseBuilder.build(d, products, s1, "NH1", now))
        assertEquals(200_000L, r.invoice.total); assertEquals(50_000L, r.invoice.debt)
        assertEquals(50_000L, r.supplierBalanceDelta)
        assertEquals(StockEffect("p1", 1000, 200_000, Cost("roll", 200_000)), r.stockEffects.single())
    }
    @Test fun `two lines of one product merge into one effect with the last cost`() {
        val d = PurchaseDraft("s1", listOf(PurchaseDraftLine("p1", "roll", 1000, 200_000),
            PurchaseDraftLine("p1", "roll", 1000, 240_000)), paid = 440_000)
        val r = ok(PurchaseBuilder.build(d, products, s1, "NH1", now))
        assertEquals(StockEffect("p1", 2000, 440_000, Cost("roll", 240_000)), r.stockEffects.single())
    }
    @Test fun `rejects overpay and empty and bad cost`() {
        fun rej(d: PurchaseDraft) = (PurchaseBuilder.build(d, products, s1, "NH1", now) as PurchaseOutcome.Rejected).error
        assertEquals(PurchaseError.PaidExceedsTotal, rej(PurchaseDraft("s1", listOf(PurchaseDraftLine("p1", "roll", 1000, 200_000)), 300_000)))
        assertEquals(PurchaseError.EmptyCart, rej(PurchaseDraft("s1", emptyList(), 0)))
        assertEquals(PurchaseError.InvalidCost("p1"), rej(PurchaseDraft("s1", listOf(PurchaseDraftLine("p1", "roll", 1000, 0)), 0)))
    }
}
class LedgerTest {
    @Test fun `partial and full payment`() {
        assertEquals(LedgerResult.Ok(105_000), Ledger.pay(205_000, 100_000))
        assertEquals(LedgerResult.Ok(0), Ledger.pay(205_000, 205_000))
    }
    @Test fun `rejects non-positive and over-balance`() {
        assertEquals(LedgerResult.NonPositive, Ledger.pay(100, 0))
        assertEquals(LedgerResult.ExceedsBalance, Ledger.pay(100, 101))
    }
}
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "*PurchaseBuilderTest" --tests "*LedgerTest"`
Expected: FAIL.

- [ ] **Step 3: Implement** `PurchaseBuilder` (dùng `Costing.afterPurchase` tuần tự theo từng hàng) và `Ledger`.

- [ ] **Step 4: Run to verify it passes**

Run: `./gradlew :app:testDebugUnitTest --tests "*PurchaseBuilderTest" --tests "*LedgerTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat(domain): purchase builder and debt ledger"
```

---

### Task 7: Interface repository và bản in-memory

**Files:**
- Create: `domain/repo/Repositories.kt`, `data/memory/InMemoryStore.kt`
- Test: `data/memory/InMemoryStoreTest.kt`

**Interfaces:**
- Consumes: mọi model và outcome ở Task 2-6
- Produces:

```kotlin
data class CostUpdate(val productId: String, val cost: Cost)
interface ProductRepository {
    fun observeAll(): Flow<List<Product>>
    suspend fun get(id: String): Product?
    suspend fun upsert(product: Product): String            // trả id (tạo mới nếu id rỗng)
    suspend fun updateCosts(updates: List<CostUpdate>)
    suspend fun linkSupplierCode(productId: String, supplierId: String, code: String)
    suspend fun adjustStock(productId: String, deltaBase: Long, deltaValue: Long, note: String)
}
interface CustomerRepository { fun observeAll(): Flow<List<Customer>>; suspend fun getCustomer(id: String): Customer?; suspend fun upsert(c: Customer): String }
interface SupplierRepository { fun observeAll(): Flow<List<Supplier>>; suspend fun getSupplier(id: String): Supplier?; suspend fun upsert(s: Supplier): String }
interface SaleRepository { suspend fun commit(ok: SaleOutcome.Ok); suspend fun getSale(id: String): SaleInvoice?; fun observeBetween(from: Instant, to: Instant): Flow<List<SaleInvoice>> }
interface PurchaseRepository { suspend fun commit(ok: PurchaseOutcome.Ok); fun observeBetween(from: Instant, to: Instant): Flow<List<PurchaseInvoice>> }
interface PaymentRepository { suspend fun record(type: PartyType, partyId: String, amount: Long, note: String, now: Instant): LedgerResult; fun observeFor(partyId: String): Flow<List<Payment>> }
class InMemoryStore : (cài đủ 5 interface trên, dùng chung một trạng thái)
```

`commit` áp `StockEffect` (cộng `deltaBase`, `deltaValue`, đổi `currentCost` nếu `newCost != null`), cộng số dư khách hoặc nhà cung cấp, lưu hóa đơn. `record` dùng `Ledger.pay` trên số dư hiện tại và chỉ ghi khi `Ok`.

- [ ] **Step 1: Write the failing test**

```kotlin
class InMemoryStoreTest {
    private val now = Instant.parse("2026-12-05T03:00:00Z")
    private fun seeded() = InMemoryStore().also { runBlocking {
        it.upsert(Fixtures.wire()); it.upsert(Customer("c1", "Anh Ba")); it.upsert(Supplier("s1", "Cadivi")) } }

    @Test fun `committing a sale lowers stock and raises customer debt`() = runTest {
        val s = seeded()
        val ok = SaleBuilder.build(SaleDraft("c1", PriceTier.RETAIL, listOf(SaleDraftLine("p1", "roll", 1000)), 30_000),
            mapOf("p1" to s.get("p1")!!), s.getCustomer("c1"), "HD1", now) as SaleOutcome.Ok
        s.commit(ok)
        assertEquals(1500L, s.get("p1")!!.stockBase)
        assertEquals(200_000L, s.getCustomer("c1")!!.balance)
        assertNotNull(s.getSale("HD1"))
    }
    @Test fun `committing a purchase raises stock updates cost and supplier debt`() = runTest {
        val s = seeded()
        val ok = PurchaseBuilder.build(PurchaseDraft("s1", listOf(PurchaseDraftLine("p1", "roll", 1000, 240_000)), 0),
            mapOf("p1" to s.get("p1")!!), s.getSupplier("s1")!!, "NH1", now) as PurchaseOutcome.Ok
        s.commit(ok)
        assertEquals(3500L, s.get("p1")!!.stockBase)
        assertEquals(Cost("roll", 240_000), s.get("p1")!!.currentCost)
        assertEquals(240_000L, s.getSupplier("s1")!!.balance)
    }
    @Test fun `payment lowers balance and over-payment changes nothing`() = runTest {
        val s = seeded(); s.upsert(Customer("c1", "Anh Ba", balance = 100_000))
        assertEquals(LedgerResult.Ok(40_000), s.record(PartyType.CUSTOMER, "c1", 60_000, "", now))
        assertEquals(LedgerResult.ExceedsBalance, s.record(PartyType.CUSTOMER, "c1", 50_000, "", now))
        assertEquals(40_000L, s.getCustomer("c1")!!.balance)
    }
}
```
(Tên `getCustomer`, `getSupplier`, `getSale` khác nhau để một lớp `InMemoryStore` cài đủ các interface mà không trùng chữ ký.)

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "*InMemoryStoreTest"`
Expected: FAIL.

- [ ] **Step 3: Implement** các interface và `InMemoryStore` với `MutableStateFlow` cho mỗi bộ sưu tập.

- [ ] **Step 4: Run to verify it passes**

Run: `./gradlew :app:testDebugUnitTest --tests "*InMemoryStoreTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat(domain): repository contracts and in-memory store"
```

---

### Task 8: Repository Firestore

**Files:**
- Create: `data/firestore/Mappers.kt`, `data/firestore/FirestoreRepositories.kt`, `di/DataModule.kt`
- Test: `app/src/androidTest/.../FirestoreRepositoriesTest.kt` (chạy với Firebase Emulator)

**Interfaces:**
- Consumes: interface của Task 7, `StorePaths` (Task 1)
- Produces: `FirestoreProductRepository`, `FirestoreCustomerRepository`, `FirestoreSupplierRepository`, `FirestoreSaleRepository`, `FirestorePurchaseRepository`, `FirestorePaymentRepository`, tất cả nhận `(db: FirebaseFirestore, paths: StorePaths)`. `DataModule` cung cấp Hilt binding cho interface.

Chi tiết bắt buộc:
- Mapper viết tay: đọc trường thiếu thì dùng mặc định, bỏ qua trường lạ, ghi `schemaVersion = 1`. Thời gian lưu bằng `Timestamp`.
- `SaleRepository.commit` dùng một `WriteBatch`: `set` hóa đơn (doc id = `invoice.number`), với mỗi `StockEffect` `update` hàng bằng `FieldValue.increment(deltaBase)` cho `stockBase` và `increment(deltaValue)` cho `stockValue`, `increment(customerBalanceDelta)` cho số dư khách (nếu có khách), và `set` một `StockMovement` mỗi hàng dưới `movements`.
- `PurchaseRepository.commit` tương tự, thêm `set` `currentCost` khi `newCost != null`.
- `PaymentRepository.record` đọc số dư hiện tại, gọi `Ledger.pay`, chỉ khi `Ok` thì `WriteBatch` ghi phiếu và `increment(-amount)` số dư.
- `ProductRepository.adjustStock` ghi `increment` cùng một `StockMovement` loại `ADJUSTMENT`.

- [ ] **Step 1: Write the failing test** (instrumented, Firestore emulator ở `10.0.2.2:8080`, rules mở cho emulator)

```kotlin
@Test fun `two devices selling at once both reduce stock`() = runBlocking {
    val repoA = FirestoreSaleRepository(dbA, paths); val repoB = FirestoreSaleRepository(dbB, paths)
    products.upsert(Fixtures.wire())                       // kho 2500
    repoA.commit(saleOk("HD-A", qtyBase = 1000)); repoB.commit(saleOk("HD-B", qtyBase = 1000))
    assertEquals(500L, products.get("p1")!!.stockBase)
}
@Test fun `mapper tolerates missing and unknown fields`() = runBlocking {
    db.document("stores/test/products/old").set(mapOf("name" to "Cũ", "legacy" to true)).await()
    assertEquals("Cũ", products.get("old")!!.name)
}
@Test fun `sale written while offline is applied after reconnect`() { /* disableNetwork, commit, enableNetwork, wait, assert stock */ }
```
(`dbA`, `dbB` là hai instance Firestore khác nhau trỏ cùng emulator, tạo bằng `FirebaseApp.initializeApp` với tên khác. `saleOk` dựng `SaleOutcome.Ok` bằng `SaleBuilder`.)

- [ ] **Step 2: Run to verify it fails**

Run: `firebase emulators:start --only firestore` (cửa sổ riêng), rồi `./gradlew :app:connectedDebugAndroidTest --tests "*FirestoreRepositoriesTest"`
Expected: FAIL, class chưa định nghĩa.

- [ ] **Step 3: Implement** các repository và `DataModule` theo chi tiết ở trên. `observeAll` dùng `addSnapshotListener` bọc `callbackFlow`.

- [ ] **Step 4: Run to verify it passes**

Run: như Step 2.
Expected: PASS (3 test).

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat(data): firestore repositories with offline-safe batched writes"
```

---

### Task 9: Danh mục hàng (hàng, đơn vị, bảng giá)

**Files:**
- Create: `feature/catalog/ProductListViewModel.kt`, `feature/catalog/ProductEditViewModel.kt`, `feature/catalog/ProductListScreen.kt`, `feature/catalog/ProductEditScreen.kt`, `feature/Navigation.kt`
- Test: `feature/catalog/ProductEditViewModelTest.kt`

**Interfaces:**
- Consumes: `ProductRepository`, `Quantities`, `PriceResolver` (Task 2, 4, 7)
- Produces:
  - `class ProductListViewModel(repo: ProductRepository) { val items: StateFlow<List<ProductRow>> }` với `ProductRow(product: Product, stockText: String, negativeStock: Boolean)`, `stockText = Quantities.format(...)`, sắp xếp theo tên.
  - `class ProductEditViewModel(repo: ProductRepository, productId: String?) { val state: StateFlow<ProductEditState>; fun setName(..); fun setCategory(..); fun addUnit(name: String, factor: Long); fun setPurchaseUnit(unitId: String); fun setPrice(unitId: String, tier: PriceTier, kind: PriceKind, value: Long); suspend fun save(): SaveResult }`
  - `sealed interface SaveResult { data class Saved(val id: String); data class Invalid(val reason: String) }`

Quy tắc kiểm tra khi `save()`: tên không rỗng, có đúng một đơn vị gốc `factor = 1`, mọi `factor >= 1`, tên đơn vị không trùng, `purchaseUnitId` thuộc danh sách đơn vị, mỗi giá trỏ tới đơn vị tồn tại và `value > 0`. Khi tạo hàng mới, giá trị khởi đầu `stockBase = 0`, `stockValue = 0`, `currentCost = null`. Sửa hàng có sẵn thì giữ nguyên các trường tồn kho.

- [ ] **Step 1: Write the failing test**

```kotlin
class ProductEditViewModelTest {
    private fun vm(store: InMemoryStore = InMemoryStore()) = ProductEditViewModel(store, null) to store
    @Test fun `saves a roll and metre product`() = runTest {
        val (vm, store) = vm()
        vm.setName("Dây điện 2.5"); vm.setCategory("Đồ điện")
        vm.addUnit("cm", 1); vm.addUnit("m", 100); vm.addUnit("cuộn", 1000)
        vm.setPurchaseUnit(vm.state.value.units.first { it.name == "cuộn" }.id)
        val r = vm.save() as SaveResult.Saved
        assertEquals(3, store.get(r.id)!!.units.size)
    }
    @Test fun `rejects duplicate unit names and missing base unit`() = runTest {
        val (vm, _) = vm()
        vm.setName("X"); vm.addUnit("m", 100)
        assertTrue(vm.save() is SaveResult.Invalid)       // chưa có đơn vị gốc factor 1
        vm.addUnit("cm", 1); vm.addUnit("M", 50)          // trùng tên không phân biệt hoa thường
        assertTrue(vm.save() is SaveResult.Invalid)
    }
    @Test fun `editing keeps stock fields`() = runTest {
        val store = InMemoryStore().also { it.upsert(Fixtures.wire()) }
        val vm = ProductEditViewModel(store, "p1")
        vm.setName("Dây điện 2.5 mm")
        vm.save()
        assertEquals(2500L, store.get("p1")!!.stockBase)
    }
}
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "*ProductEditViewModelTest"`
Expected: FAIL.

- [ ] **Step 3: Implement** hai ViewModel và các màn hình Compose: danh sách hàng (hiện tồn dạng `Quantities.format`, đánh dấu đỏ hàng tồn âm), form sửa hàng (đơn vị, đơn vị nhập, bảng giá theo mức khách, giá sẽ hiện thử bằng `PriceResolver`). Dựng điều hướng cơ bản trong `Navigation.kt` (màn hình sau này thêm vào cùng nơi).

- [ ] **Step 4: Run tests, then run the app**

Run: `./gradlew :app:testDebugUnitTest --tests "*ProductEditViewModelTest"`
Expected: PASS.
Thủ công: tạo hàng "Dây điện 2.5" với ba đơn vị và hai giá, thấy trong danh sách.

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat(catalog): product list and editor with units and price rules"
```

---

### Task 10: Nhập hàng và nhà cung cấp

**Files:**
- Create: `feature/purchase/PurchaseViewModel.kt`, `feature/purchase/PurchaseScreen.kt`, `feature/parties/SupplierEditScreen.kt`
- Test: `feature/purchase/PurchaseViewModelTest.kt`

**Interfaces:**
- Consumes: `ProductRepository`, `SupplierRepository`, `PurchaseRepository`, `PurchaseBuilder`, `Quantities`, `InvoiceNumber`
- Produces: `class PurchaseViewModel(products, suppliers, purchases, clock: Clock, random: Random) { val state: StateFlow<PurchaseUiState>; fun selectSupplier(id: String); fun addLine(productId: String, unitId: String, qtyText: String, unitCostText: String); fun removeLine(index: Int); fun setPaid(amountText: String); suspend fun submit(): SubmitResult }`. Số lượng đọc bằng `Quantities.parse` (sai thì báo lỗi dòng, không thêm). `SubmitResult` là `Saved(number)` hoặc `Failed(message)`. `PurchaseUiState` có `total`, `paid`, `debt`, danh sách dòng và lỗi.

- [ ] **Step 1: Write the failing test**

```kotlin
class PurchaseViewModelTest {
    private fun setup() = InMemoryStore().also { runBlocking { it.upsert(Fixtures.wire(0, 0).copy(currentCost = null)); it.upsert(Supplier("s1", "Cadivi")) } }
    private fun vm(s: InMemoryStore) = PurchaseViewModel(s, s, s, Clock.fixed(Instant.parse("2026-12-05T03:00:00Z"), ZoneOffset.UTC), Random(1))
    @Test fun `bad quantity text is rejected and no line is added`() = runTest {
        val v = vm(setup()); v.selectSupplier("s1")
        v.addLine("p1", "m", "0,005", "25000")
        assertTrue(v.state.value.lines.isEmpty()); assertNotNull(v.state.value.error)
    }
    @Test fun `submit commits stock cost and supplier debt`() = runTest {
        val s = setup(); val v = vm(s); v.selectSupplier("s1")
        v.addLine("p1", "roll", "1", "200000"); v.setPaid("150000")
        assertTrue(v.submit() is SubmitResult.Saved)
        assertEquals(1000L, s.get("p1")!!.stockBase)
        assertEquals(50_000L, s.getSupplier("s1")!!.balance)
    }
}
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "*PurchaseViewModelTest"`
Expected: FAIL.

- [ ] **Step 3: Implement** `PurchaseViewModel` (dựng `PurchaseDraft`, gọi `PurchaseBuilder`, `repo.commit`) và màn hình: chọn nhà cung cấp, thêm dòng hàng theo đơn vị, nhập tiền đã trả, hiện tổng và nợ.

- [ ] **Step 4: Run to verify it passes**

Run: `./gradlew :app:testDebugUnitTest --tests "*PurchaseViewModelTest"`
Expected: PASS. Thủ công: nhập 1 cuộn, kho thấy "1 cuộn".

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat(purchase): purchase flow with supplier debt"
```

---

### Task 11: Bán hàng (giỏ hàng, mức giá, sửa giá từng dòng)

**Files:**
- Create: `feature/sale/SaleViewModel.kt`, `feature/sale/SaleScreen.kt`, `feature/parties/CustomerEditScreen.kt`
- Test: `feature/sale/SaleViewModelTest.kt`

**Interfaces:**
- Consumes: `ProductRepository`, `CustomerRepository`, `SaleRepository`, `SaleBuilder`, `PriceResolver`, `Quantities`, `InvoiceNumber`
- Produces: `class SaleViewModel(products, customers, sales, clock: Clock, random: Random) { val state: StateFlow<SaleUiState>; fun selectCustomer(id: String?); fun setTier(t: PriceTier); fun addLine(productId: String, unitId: String, qtyText: String); fun setLineQty(index: Int, qtyText: String); fun overridePrice(index: Int, price: Long?); fun removeLine(index: Int); fun setPaid(amountText: String); suspend fun submit(): SubmitResult }`. `SaleUiState` chứa dòng (tên, đơn vị, số lượng, `listPrice`, `unitPrice`, `isOverridden`, `lineTotal`), `total`, `paid`, `debt`, `preview: SaleOutcome?` (tính lại mỗi lần đổi giỏ bằng `SaleBuilder`, dùng để hiện lỗi và cảnh báo trước khi bấm bán).

Quy tắc: chọn khách thì mức giá chuyển sang `defaultTier` của khách (đổi lại được). Đổi mức giá cập nhật `listPrice` mọi dòng **nhưng giữ nguyên giá đã sửa**. Mặc định `paid` = tổng (thu đủ) khi mỗi lần giỏ đổi, trừ khi người dùng đã tự nhập.

- [ ] **Step 1: Write the failing test**

```kotlin
class SaleViewModelTest {
    private fun seeded() = InMemoryStore().also { runBlocking {
        it.upsert(Fixtures.wire()); it.upsert(Customer("c1", "Anh Ba", defaultTier = PriceTier.CONTRACTOR)) } }
    private fun vm(s: InMemoryStore) = SaleViewModel(s, s, s, Clock.fixed(Instant.parse("2026-12-05T03:00:00Z"), ZoneOffset.UTC), Random(1))

    @Test fun `selecting a customer switches to their default tier`() = runTest {
        val v = vm(seeded()); v.selectCustomer("c1")
        assertEquals(PriceTier.CONTRACTOR, v.state.value.tier)
    }
    @Test fun `price override survives a tier change and does not touch the stored price`() = runTest {
        val s = seeded(); val v = vm(s)
        v.addLine("p1", "m", "3"); v.overridePrice(0, 20_000)
        v.setTier(PriceTier.RETAIL)
        assertEquals(20_000L, v.state.value.lines[0].unitPrice)
        assertTrue(v.state.value.lines[0].isOverridden)
        assertEquals(25_000L, PriceResolver.price(s.get("p1")!!, "m", PriceTier.RETAIL))
    }
    @Test fun `preview shows insufficient stock before submitting`() = runTest {
        val v = vm(seeded()); v.addLine("p1", "roll", "3")
        assertTrue((v.state.value.preview as SaleOutcome.Rejected).error is SaleError.InsufficientStock)
    }
    @Test fun `submit commits the sale and reduces stock`() = runTest {
        val s = seeded(); val v = vm(s)
        v.addLine("p1", "roll", "1"); v.addLine("p1", "m", "3")
        assertTrue(v.submit() is SubmitResult.Saved)
        assertEquals(1200L, s.get("p1")!!.stockBase)
    }
}
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "*SaleViewModelTest"`
Expected: FAIL.

- [ ] **Step 3: Implement** `SaleViewModel` và `SaleScreen`: chọn khách (hoặc khách vãng lai), chọn mức giá, giỏ hàng chọn hàng + đơn vị + số lượng, chạm vào giá để sửa (hiện chữ "đã sửa" và giá niêm yết cũ), ô tiền đã thu, nút Bán bị khóa khi `preview` là `Rejected`, hiện cảnh báo `BelowCost`.

- [ ] **Step 4: Run to verify it passes**

Run: `./gradlew :app:testDebugUnitTest --tests "*SaleViewModelTest"`
Expected: PASS. Thủ công: bán 1 cuộn + 3 mét, tồn hiện "1 cuộn 2 m" sau đó (ví dụ từ kho 2500 cm: còn 1200 cm).

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat(sale): cart with tiers, per-line price override and live validation"
```

---

### Task 12: Công nợ hai chiều và thu trả nợ

**Files:**
- Create: `feature/parties/PartiesViewModel.kt`, `feature/parties/PartyDetailViewModel.kt`, `feature/parties/PartiesScreen.kt`, `feature/parties/PartyDetailScreen.kt`
- Test: `feature/parties/PartiesViewModelTest.kt`

**Interfaces:**
- Consumes: `CustomerRepository`, `SupplierRepository`, `PaymentRepository`, `Ledger`
- Produces:
  - `class PartiesViewModel(customers, suppliers) { val customersOwing: StateFlow<List<Customer>>; val suppliersOwed: StateFlow<List<Supplier>>; val totalReceivable: StateFlow<Long>; val totalPayable: StateFlow<Long> }`: chỉ gồm người có `balance > 0`, sắp xếp số dư giảm dần.
  - `class PartyDetailViewModel(type: PartyType, partyId: String, payments: PaymentRepository, ...) { suspend fun pay(amountText: String, note: String): LedgerResult; val history: StateFlow<List<Payment>> }`. `amountText` không phải số thì trả `LedgerResult.NonPositive`.

- [ ] **Step 1: Write the failing test**

```kotlin
class PartiesViewModelTest {
    @Test fun `lists only people with a balance, biggest debt first, with totals`() = runTest {
        val s = InMemoryStore().also {
            it.upsert(Customer("c1", "A", balance = 100_000)); it.upsert(Customer("c2", "B", balance = 300_000))
            it.upsert(Customer("c3", "C", balance = 0)); it.upsert(Supplier("s1", "S", balance = 50_000)) }
        val vm = PartiesViewModel(s, s)
        assertEquals(listOf("c2", "c1"), vm.customersOwing.first { it.isNotEmpty() }.map { it.id })
        assertEquals(400_000L, vm.totalReceivable.first { it > 0 })
        assertEquals(50_000L, vm.totalPayable.first { it > 0 })
    }
    @Test fun `partial payment and over payment`() = runTest {
        val s = InMemoryStore().also { it.upsert(Customer("c1", "A", balance = 100_000)) }
        val vm = PartyDetailViewModel(PartyType.CUSTOMER, "c1", s, Clock.systemUTC())
        assertEquals(LedgerResult.Ok(60_000), vm.pay("40000", "đợt 1"))
        assertEquals(LedgerResult.ExceedsBalance, vm.pay("70000", ""))
        assertEquals(LedgerResult.NonPositive, vm.pay("abc", ""))
    }
}
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "*PartiesViewModelTest"`
Expected: FAIL.

- [ ] **Step 3: Implement** hai ViewModel và màn hình: tab Khách nợ / Nợ nhà cung cấp, chi tiết từng bên với nút Thu hoặc Trả tiền và lịch sử phiếu.

- [ ] **Step 4: Run to verify it passes**

Run: `./gradlew :app:testDebugUnitTest --tests "*PartiesViewModelTest"`
Expected: PASS. Thủ công: bán thiếu cho khách, thu một phần, số dư giảm.

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat(parties): receivables, payables and partial payments"
```

---

### Task 13: Doanh thu và danh sách cần kiểm tra

**Files:**
- Create: `domain/Report.kt`, `feature/dashboard/DashboardViewModel.kt`, `feature/dashboard/DashboardScreen.kt`
- Test: `domain/ReportTest.kt`, `feature/dashboard/DashboardViewModelTest.kt`

**Interfaces:**
- Consumes: `SaleInvoice`, `SaleRepository`, `ProductRepository`
- Produces:
  - `data class Summary(val revenue: Long, val grossProfit: Long, val invoiceCount: Int, val debtIssued: Long)`
  - `object Report { fun summarize(invoices: List<SaleInvoice>): Summary; fun dayRange(date: LocalDate, zone: ZoneId): Pair<Instant, Instant>; fun monthRange(ym: YearMonth, zone: ZoneId): Pair<Instant, Instant> }`
  - `class DashboardViewModel(sales, products, clock: Clock, zone: ZoneId) { val today: StateFlow<Summary>; val thisMonth: StateFlow<Summary>; val needsReview: StateFlow<List<Product>> }` (`needsReview` = hàng có `stockBase < 0`).

- [ ] **Step 1: Write the failing test**

```kotlin
class ReportTest {
    private fun inv(total: Long, cost: Long, debt: Long) = SaleInvoice("i", "n", null, "x", PriceTier.RETAIL,
        listOf(SaleLine("p1", "P", "m", "m", 100, 100, total, total, total, cost)), total, total - debt, debt, Instant.EPOCH)
    @Test fun `summary uses actual price and recorded cost`() {
        val s = Report.summarize(listOf(inv(54_000, 60_000, 0), inv(100_000, 70_000, 20_000)))
        assertEquals(154_000L, s.revenue); assertEquals(24_000L, s.grossProfit)   // 154_000 - 130_000
        assertEquals(2, s.invoiceCount); assertEquals(20_000L, s.debtIssued)
    }
    @Test fun `day range follows the store time zone`() {
        val (from, to) = Report.dayRange(LocalDate.of(2026, 12, 5), ZoneId.of("Asia/Ho_Chi_Minh"))
        assertEquals(Instant.parse("2026-12-04T17:00:00Z"), from)
        assertEquals(Instant.parse("2026-12-05T17:00:00Z"), to)
    }
    @Test fun `empty list is all zero`() { assertEquals(Summary(0, 0, 0, 0), Report.summarize(emptyList())) }
}
class DashboardViewModelTest {
    @Test fun `negative stock products need review`() = runTest {
        val s = InMemoryStore().also { it.upsert(Fixtures.wire(stockBase = -50, stockValue = 0)) }
        val vm = DashboardViewModel(s, s, Clock.systemUTC(), ZoneOffset.UTC)
        assertEquals(listOf("p1"), vm.needsReview.first { it.isNotEmpty() }.map { it.id })
    }
}
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "*ReportTest" --tests "*DashboardViewModelTest"`
Expected: FAIL.

- [ ] **Step 3: Implement** `Report`, `DashboardViewModel` và `DashboardScreen` (thẻ doanh thu hôm nay và tháng này, lời gộp, tổng phải thu và phải trả, danh sách hàng tồn âm cần kiểm tra).

- [ ] **Step 4: Run to verify it passes**

Run: `./gradlew :app:testDebugUnitTest --tests "*ReportTest" --tests "*DashboardViewModelTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat(dashboard): revenue, gross profit and stock review list"
```

---

### Task 14: Xem và chia sẻ hóa đơn

**Files:**
- Create: `domain/VndFormat.kt`, `feature/invoice/InvoiceText.kt`, `feature/invoice/InvoicePdfWriter.kt`, `feature/invoice/InvoiceScreen.kt`, `res/xml/file_paths.xml`
- Test: `domain/VndFormatTest.kt`, `feature/invoice/InvoiceTextTest.kt`

**Interfaces:**
- Consumes: `SaleInvoice`, `Quantities.format`
- Produces:
  - `object VndFormat { fun format(amount: Long): String }`: dấu chấm phân cách hàng nghìn, `230000 → "230.000"`, số âm có dấu trừ.
  - `object InvoiceText { fun lines(invoice: SaleInvoice, units: Map<String, List<UnitDef>>): List<String> }` (mỗi dòng hàng một chuỗi, cuối là tổng, đã thu, còn nợ).
  - `class InvoicePdfWriter { fun write(invoice: SaleInvoice, out: OutputStream) }` dùng `android.graphics.pdf.PdfDocument` vẽ `InvoiceText.lines`.

Dòng hàng: `"{tên} — {số lượng theo đơn vị bán} × {giá}đ = {thành tiền}đ"`. Dòng đã sửa giá thêm ` (giá niêm yết {listPrice}đ)`. Số lượng theo đơn vị bán = `qtyBase / factor` đúng khi chia hết, ngược lại hiện bằng `Quantities.format(qtyBase, units)`.

- [ ] **Step 1: Write the failing test**

```kotlin
class VndFormatTest {
    @Test fun `thousand separators`() {
        assertEquals("0", VndFormat.format(0)); assertEquals("230.000", VndFormat.format(230_000))
        assertEquals("1.250.000", VndFormat.format(1_250_000)); assertEquals("-5.000", VndFormat.format(-5_000))
    }
}
class InvoiceTextTest {
    private val units = mapOf("p1" to Fixtures.wire().units)
    private fun line(unit: String, name: String, factor: Long, qty: Long, list: Long, price: Long, total: Long) =
        SaleLine("p1", "Dây điện", unit, name, factor, qty, list, price, total, 0)
    private fun inv(vararg l: SaleLine) = SaleInvoice("HD1", "HD1", null, "Khách vãng lai", PriceTier.RETAIL, l.toList(),
        l.sumOf { it.lineTotal }, l.sumOf { it.lineTotal }, 0, Instant.EPOCH)
    @Test fun `roll line shows 1 cuộn not 10 m`() {
        val t = InvoiceText.lines(inv(line("roll", "cuộn", 1000, 1000, 230_000, 230_000, 230_000)), units)
        assertTrue(t.any { it.contains("1 cuộn") && it.contains("230.000đ") })
        assertTrue(t.none { it.contains("10 m") })
    }
    @Test fun `overridden line shows list price`() {
        val t = InvoiceText.lines(inv(line("m", "m", 100, 300, 25_000, 20_000, 60_000)), units)
        assertTrue(t.any { it.contains("giá niêm yết 25.000đ") })
    }
}
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "*VndFormatTest" --tests "*InvoiceTextTest"`
Expected: FAIL.

- [ ] **Step 3: Implement** `VndFormat`, `InvoiceText`, `InvoicePdfWriter`; `InvoiceScreen` hiện hóa đơn và nút Chia sẻ: ghi PDF vào cache, cấp URI qua `FileProvider` (khai báo trong manifest và `file_paths.xml`), mở `Intent.ACTION_SEND` với `application/pdf`. Thay mọi chỗ hiển thị tiền ở các màn hình trước bằng `VndFormat.format`.

- [ ] **Step 4: Run tests, then share by hand**

Run: `./gradlew :app:testDebugUnitTest --tests "*VndFormatTest" --tests "*InvoiceTextTest"`
Expected: PASS. Thủ công: bán một hóa đơn, bấm Chia sẻ, mở được PDF trong Zalo hoặc Drive.

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat(invoice): vnd formatting, invoice text and pdf share"
```

---

### Task 15: Đọc file Excel (.xlsx)

**Files:**
- Create: `data/excel/XlsxReader.kt`
- Test: `data/excel/XlsxReaderTest.kt`, `data/excel/XlsxFixture.kt` (dựng file xlsx nhỏ trong bộ nhớ để test)

**Interfaces:**
- Produces: `object XlsxReader { fun read(input: InputStream): List<List<String>> }`: sheet đầu tiên, mỗi dòng là danh sách chuỗi theo chỉ số cột (ô thiếu là `""`), dòng trống giữa file vẫn giữ nguyên vị trí (danh sách rỗng hoặc toàn `""`). `XlsxFixture.build(rows: List<List<Any?>>): ByteArray`: `String` ghi vào `sharedStrings`, số ghi thẳng giá trị số, `null` bỏ ô.

Giải mã: đọc `xl/sharedStrings.xml` thành bảng chuỗi (ghép các thẻ `<t>` trong một `<si>`), đọc `xl/worksheets/sheet1.xml`: ô `t="s"` tra bảng chuỗi, `t="inlineStr"` lấy `<is><t>`, còn lại lấy `<v>` (số dạng khoa học đổi qua `BigDecimal(...).toPlainString()`). Vị trí cột lấy từ thuộc tính `r` (ví dụ `C5` → cột 2, dòng 5), chèn `""` cho ô thiếu.

- [ ] **Step 1: Write the failing test**

```kotlin
class XlsxReaderTest {
    private fun read(vararg rows: List<Any?>) = XlsxReader.read(ByteArrayInputStream(XlsxFixture.build(rows.toList())))
    @Test fun `reads text and numbers`() {
        val r = read(listOf("Mã", "Tên", "Giá"), listOf("D25", "Dây điện 2.5", 230000))
        assertEquals(listOf("Mã", "Tên", "Giá"), r[0]); assertEquals(listOf("D25", "Dây điện 2.5", "230000"), r[1])
    }
    @Test fun `missing cells become empty strings and keep column positions`() {
        val r = read(listOf("A", null, "C"))
        assertEquals(listOf("A", "", "C"), r[0])
    }
    @Test fun `blank rows keep their position`() {
        val r = read(listOf("Bảng giá"), emptyList(), listOf("Mã", "Giá"), listOf("D25", 1))
        assertEquals(4, r.size); assertTrue(r[1].all { it.isEmpty() }); assertEquals("D25", r[3][0])
    }
    @Test fun `scientific notation numbers become plain digits`() {
        val r = read(listOf("x")).let { XlsxReader.read(ByteArrayInputStream(XlsxFixture.buildRaw(listOf("A1" to "1.5E5")))) }
        assertEquals("150000", r[0][0])
    }
}
```
(`XlsxFixture.buildRaw` ghi ô số thô để test định dạng khoa học.)

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "*XlsxReaderTest"`
Expected: FAIL. Thêm `testImplementation("net.sf.kxml:kxml2:<bản mới nhất>")` để `XmlPullParser` chạy trên JVM.

- [ ] **Step 3: Implement** `XlsxReader` bằng `java.util.zip.ZipInputStream` và `XmlPullParser`.

- [ ] **Step 4: Run to verify it passes**

Run: `./gradlew :app:testDebugUnitTest --tests "*XlsxReaderTest"`
Expected: PASS. Thủ công (sau Task 16): đọc thử một file Excel thật của nhà cung cấp.

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat(import): minimal xlsx reader without extra dependencies"
```

---

### Task 16: Nạp bảng giá nhà cung cấp

**Files:**
- Create: `domain/import/MoneyParser.kt`, `domain/import/PriceListParser.kt`, `domain/import/PriceImportPlanner.kt`, `feature/importer/PriceImportViewModel.kt`, `feature/importer/PriceImportScreen.kt`
- Test: `domain/import/MoneyParserTest.kt`, `domain/import/PriceListParserTest.kt`, `domain/import/PriceImportPlannerTest.kt`, `feature/importer/PriceImportViewModelTest.kt`

**Interfaces:**
- Consumes: `XlsxReader`, `ColumnMapping`, `Supplier.importMapping`, `Product`, `PriceResolver`, `ProductRepository`, `SupplierRepository`
- Produces:

```kotlin
object MoneyParser { fun parse(text: String): Long? }   // "230.000", "230,000", "230000", " 230.000đ ", "1.250.000" → Long; rỗng/chữ → null; số thập phân kiểu "230.000,5" → null
data class ImportRow(val rowNumber: Int, val code: String, val name: String, val price: Long, val unitName: String)
data class SkippedRow(val rowNumber: Int, val reason: String)
data class ParseResult(val rows: List<ImportRow>, val skipped: List<SkippedRow>)
object PriceListParser { fun parse(rows: List<List<String>>, m: ColumnMapping): ParseResult }
data class PricePreview(val unitId: String, val tier: PriceTier, val old: Long?, val new: Long?)
data class PriceChange(val product: Product, val row: ImportRow, val newCost: Cost, val oldCost: Cost?, val previews: List<PricePreview>, val matchedBy: MatchKey)
enum class MatchKey { SUPPLIER_CODE, NAME }
data class ImportPlan(val changes: List<PriceChange>, val unmatched: List<ImportRow>)
object PriceImportPlanner { fun plan(rows: List<ImportRow>, supplier: Supplier, products: List<Product>): ImportPlan }
class PriceImportViewModel(products, suppliers, ...) { val state: StateFlow<PriceImportState>; fun load(supplierId: String, input: InputStream); fun setMapping(m: ColumnMapping); fun link(row: ImportRow, productId: String); fun toggle(productId: String, apply: Boolean); suspend fun apply(): ApplyResult }
```

Quy tắc: `PriceListParser` bỏ `headerRows` dòng đầu, dòng có mã trống hoặc giá không đọc được vào `skipped` với lý do (không bỏ im lặng), dòng trống hoàn toàn bỏ qua không báo. Hàng cùng mã xuất hiện hai lần: dòng sau thắng và dòng trước được báo `skipped` ("trùng mã"). `PriceImportPlanner` khớp theo `supplierCodes[supplier.id]` trước, sau đó theo tên chuẩn hóa (cắt khoảng trắng, gộp khoảng trắng liên tiếp, không phân biệt hoa thường, giữ dấu). Đơn vị giá: nếu `unitName` trùng tên một đơn vị của hàng thì dùng đơn vị đó, ngược lại dùng `purchaseUnitId`. `previews` chỉ liệt kê các rule `MARKUP_BP` (giá cố định không đổi): `old` và `new` tính bằng `PriceResolver` trước và sau khi đổi `currentCost`. `apply()` gọi `ProductRepository.updateCosts` cho các dòng đã bật và `linkSupplierCode` cho các dòng được nối tay hoặc khớp theo tên, rồi lưu `Supplier.importMapping`.

- [ ] **Step 1: Write the failing tests**

```kotlin
class MoneyParserTest {
    @Test fun `common Vietnamese price formats`() {
        listOf("230.000", "230,000", "230000", " 230.000đ ", "230 000").forEach { assertEquals(it, 230_000L, MoneyParser.parse(it)) }
        assertEquals(1_250_000L, MoneyParser.parse("1.250.000"))
    }
    @Test fun `rejects blank text and decimals`() {
        listOf("", "  ", "liên hệ", "230.000,5").forEach { assertNull(it, MoneyParser.parse(it)) }
    }
}
class PriceListParserTest {
    private val m = ColumnMapping(headerRows = 2, codeCol = 0, nameCol = 1, priceCol = 2, unitCol = 3)
    @Test fun `skips header rows, reports bad rows, ignores blank rows`() {
        val rows = listOf(listOf("Bảng giá T12"), listOf("Mã", "Tên", "Giá", "ĐVT"),
            listOf("D25", "Dây 2.5", "230.000", "cuộn"), emptyList(), listOf("D40", "Dây 4", "liên hệ", "cuộn"), listOf("", "Không mã", "1000", ""))
        val r = PriceListParser.parse(rows, m)
        assertEquals(listOf(ImportRow(3, "D25", "Dây 2.5", 230_000, "cuộn")), r.rows)
        assertEquals(listOf(5, 6), r.skipped.map { it.rowNumber })
    }
    @Test fun `duplicate code keeps the later row and reports the earlier`() {
        val rows = listOf(listOf("D25", "a", "100", ""), listOf("D25", "a", "120", ""))
        val r = PriceListParser.parse(rows, m.copy(headerRows = 0))
        assertEquals(120L, r.rows.single().price); assertEquals(1, r.skipped.size)
    }
}
class PriceImportPlannerTest {
    private val sup = Supplier("s1", "Cadivi")
    private val wire = Fixtures.wire().copy(
        supplierCodes = mapOf("s1" to "D25"),
        prices = listOf(PriceRule("m", PriceTier.RETAIL, PriceKind.MARKUP_BP, 2500), PriceRule("roll", PriceTier.RETAIL, PriceKind.FIXED, 230_000)))
    @Test fun `matches by supplier code and previews only markup prices`() {
        val p = PriceImportPlanner.plan(listOf(ImportRow(3, "D25", "x", 220_000, "")), sup, listOf(wire))
        val c = p.changes.single()
        assertEquals(MatchKey.SUPPLIER_CODE, c.matchedBy); assertEquals(Cost("roll", 220_000), c.newCost)
        assertEquals(listOf(PricePreview("m", PriceTier.RETAIL, 25_000, 27_500)), c.previews)
    }
    @Test fun `falls back to normalized name and reports unmatched`() {
        val rows = listOf(ImportRow(3, "ZZ", "  DÂY   điện 2.5 ", 220_000, ""), ImportRow(4, "QQ", "Lạ", 1_000, ""))
        val p = PriceImportPlanner.plan(rows, sup, listOf(wire.copy(supplierCodes = emptyMap())))
        assertEquals(MatchKey.NAME, p.changes.single().matchedBy); assertEquals(listOf(4), p.unmatched.map { it.rowNumber })
    }
    @Test fun `unit column picks a matching unit otherwise purchase unit`() {
        val byUnit = PriceImportPlanner.plan(listOf(ImportRow(3, "D25", "", 2_200, "m")), sup, listOf(wire)).changes.single()
        assertEquals(Cost("m", 2_200), byUnit.newCost)
        val fallback = PriceImportPlanner.plan(listOf(ImportRow(3, "D25", "", 220_000, "kg")), sup, listOf(wire)).changes.single()
        assertEquals("roll", fallback.newCost.unitId)
    }
}
class PriceImportViewModelTest {
    @Test fun `nothing changes until apply and apply updates only approved rows`() = runTest {
        val s = InMemoryStore().also { it.upsert(Fixtures.wire().copy(supplierCodes = mapOf("s1" to "D25"))); it.upsert(Supplier("s1", "Cadivi")) }
        val vm = PriceImportViewModel(s, s)
        vm.load("s1", ByteArrayInputStream(XlsxFixture.build(listOf(listOf("D25", "Dây", 220000)))))
        vm.setMapping(ColumnMapping(0, 0, 1, 2, null))
        assertEquals(Cost("roll", 200_000), s.get("p1")!!.currentCost)   // chưa duyệt
        vm.toggle("p1", true); vm.apply()
        assertEquals(Cost("roll", 220_000), s.get("p1")!!.currentCost)
        assertNotNull(s.getSupplier("s1")!!.importMapping)
    }
}
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "*MoneyParserTest" --tests "*PriceListParserTest" --tests "*PriceImportPlannerTest" --tests "*PriceImportViewModelTest"`
Expected: FAIL.

- [ ] **Step 3: Implement** theo Interfaces. `PriceImportScreen`: chọn nhà cung cấp, chọn file bằng `ActivityResultContracts.OpenDocument`, quy cột (xem 5 dòng đầu, chọn cột mã/tên/giá/đơn vị và số dòng tiêu đề, nhớ cho lần sau), danh sách thay đổi có công tắc duyệt từng hàng và bảng giá bán cũ→mới, danh sách chưa khớp kèm nút nối tay với một hàng, danh sách dòng bị bỏ kèm lý do, nút Áp dụng.

- [ ] **Step 4: Run to verify it passes**

Run: như Step 2.
Expected: PASS. Thủ công: nạp một file Excel thật, xem bảng cũ→mới, duyệt một hàng, kiểm tra giá bán theo phần trăm đổi còn giá cố định giữ nguyên.

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat(import): supplier price list import with preview and approval"
```

---

### Task 17: Nạp tồn kho ban đầu từ Excel

**Files:**
- Create: `domain/import/StockImportPlanner.kt`, `feature/importer/StockImportViewModel.kt`, `feature/importer/StockImportScreen.kt`
- Test: `domain/import/StockImportPlannerTest.kt`

**Interfaces:**
- Consumes: `XlsxReader`, `MoneyParser`, `Quantities`, `Product`, `ProductRepository.upsert/adjustStock`
- Produces:

```kotlin
data class StockColumns(val headerRows: Int, val nameCol: Int, val unitCol: Int, val qtyCol: Int, val costCol: Int)
data class StockRow(val rowNumber: Int, val name: String, val unitName: String, val qtyBase: Long, val unitCost: Long)
data class StockPlan(val adjustments: List<StockAdjustment>, val newProducts: List<NewProductFromRow>, val skipped: List<SkippedRow>)
data class StockAdjustment(val productId: String, val deltaBase: Long, val deltaValue: Long, val row: StockRow)
data class NewProductFromRow(val product: Product, val row: StockRow)
object StockImportPlanner { fun plan(rows: List<List<String>>, c: StockColumns, products: List<Product>): StockPlan }
```

Quy tắc: số lượng đọc bằng `Quantities.parse(text, factor)` của đơn vị khớp tên (hàng có sẵn), hoặc `factor = 1` với hàng mới. Hàng có sẵn khớp theo tên chuẩn hóa như Task 16: `deltaBase = qtyBase`, `deltaValue = lineTotal(unitCost, qtyBase, factor)`. Hàng chưa có: tạo `Product` một đơn vị duy nhất tên theo cột đơn vị (nếu trống dùng `"cái"`), `category = "Chưa phân loại"`, `stockBase`, `stockValue`, `currentCost`, `purchaseUnitId` của đơn vị đó, để người dùng bổ sung đơn vị và giá sau ở danh mục. Dòng lỗi (tên trống, số lượng hoặc giá không đọc được, đơn vị không khớp hàng có sẵn) vào `skipped` với lý do.

- [ ] **Step 1: Write the failing test**

```kotlin
class StockImportPlannerTest {
    private val c = StockColumns(headerRows = 1, nameCol = 0, unitCol = 1, qtyCol = 2, costCol = 3)
    private val wire = Fixtures.wire(stockBase = 0, stockValue = 0)
    @Test fun `existing product gets an adjustment in its own unit`() {
        val rows = listOf(listOf("Tên", "ĐVT", "SL", "Giá"), listOf("Dây điện 2.5", "cuộn", "2", "200.000"))
        val p = StockImportPlanner.plan(rows, c, listOf(wire))
        val a = p.adjustments.single()
        assertEquals(2000L, a.deltaBase); assertEquals(400_000L, a.deltaValue)
    }
    @Test fun `unknown product becomes a single-unit product`() {
        val p = StockImportPlanner.plan(listOf(listOf("h"), listOf("Công tắc đôi", "cái", "10", "15.000")), c, emptyList())
        val n = p.newProducts.single().product
        assertEquals(10L, n.stockBase); assertEquals(150_000L, n.stockValue); assertEquals("cái", n.units.single().name)
    }
    @Test fun `bad rows are reported`() {
        val rows = listOf(listOf("h"), listOf("", "cái", "1", "1"), listOf("Dây điện 2.5", "cuộn", "0,5x", "1"), listOf("Dây điện 2.5", "tạ", "1", "1"))
        val p = StockImportPlanner.plan(rows, c, listOf(wire))
        assertEquals(listOf(2, 3, 4), p.skipped.map { it.rowNumber })
        assertTrue(p.adjustments.isEmpty() && p.newProducts.isEmpty())
    }
}
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "*StockImportPlannerTest"`
Expected: FAIL.

- [ ] **Step 3: Implement** `StockImportPlanner`, `StockImportViewModel` (đọc file, hiện kế hoạch để xem và duyệt, áp dụng bằng `upsert` cho hàng mới và `adjustStock` cho điều chỉnh) và màn hình.

- [ ] **Step 4: Run to verify it passes**

Run: `./gradlew :app:testDebugUnitTest --tests "*StockImportPlannerTest"`
Expected: PASS. Thủ công: nạp file tồn thật nhỏ, kiểm tra tồn trong danh mục hàng.

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat(import): initial stock import from excel"
```

---

## Mẫu thêm task mới

````markdown
### Task N: [Tên]
**Mốc:** M?  **Files:** Create/Modify/Test (đường dẫn đủ)
**Interfaces:** Consumes: [chữ ký chính xác]. Produces: [chữ ký chính xác].
- [ ] Step 1: viết test fail (tên test + assertion với giá trị cụ thể)
- [ ] Step 2: chạy, thấy fail
- [ ] Step 3: cài (chữ ký + file; thân hàm chỉ khi thuật toán không suy ra được)
- [ ] Step 4: chạy, thấy pass
- [ ] Step 5: commit
````

## Giai đoạn 2 (kế hoạch riêng, viết sau)

Chatbot gợi ý hàng thay thế và hỏi đáp dữ liệu. Chỉ phụ thuộc interface `ProductRepository`, `CustomerRepository`, `SupplierRepository`, `SaleRepository` ở chế độ đọc, nên thêm package `feature/assistant` mà không sửa giai đoạn 1. Cách gọi mô hình AI quyết khi viết kế hoạch giai đoạn 2.

## Extension Log

| Ngày | Thay đổi | Lý do |
|---|---|---|
| 2026-12-05 | Bản đầu tiên | Spec giai đoạn 1 đã duyệt |
| 2026-12-05 | Đổi package gốc sang `com.example.hitasshop` | Yêu cầu người dùng |
