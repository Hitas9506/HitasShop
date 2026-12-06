# Tạo hóa đơn từ ảnh phiếu viết tay Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Người bán chụp phiếu giấy (tên hàng, số lượng, đơn vị), app đọc ra từng dòng, khớp với danh mục hàng, cho người dùng sửa, rồi nạp vào giỏ bán để tạo hóa đơn. Mục tiêu đo được: **đúng từ 75% số dòng hàng trở lên** trên bộ phiếu mẫu thật của cửa hàng.

**Architecture:** Gemini (Firebase AI Logic) chỉ **đọc chữ trên ảnh** và trả JSON có cấu trúc (tên, số lượng, đơn vị, độ chắc chắn mỗi dòng). Việc quyết định hàng nào, đơn vị nào, bao nhiêu nằm ở code `domain/slip` của app: khớp tên với danh mục (kể cả tên gọi tắt đã học), quy đổi đơn vị, đọc số lượng kiểu Việt, gắn nhãn dòng nào chắc chắn, dòng nào cần người xem. Kết quả không tạo hóa đơn trực tiếp: nó nạp giỏ của màn Bán hàng có sẵn, người bán bấm Bán như thường, nên toàn bộ luật kho, giá, nợ của giai đoạn 1 vẫn áp dụng. Một bộ đánh giá (`SlipEvaluator` + bộ phiếu mẫu) đo độ chính xác thật và là cổng quyết định trước khi làm giao diện.

**Tech Stack:** Kotlin, Jetpack Compose, Hilt, Firebase AI Logic (Gemini, structured output), kotlinx-serialization-json, JUnit4, kotlinx-coroutines-test.

**Spec:** Chưa có spec riêng. Nguồn là yêu cầu của người dùng ngày 2026-12-06 (chụp phiếu viết tay gồm tên hàng và số lượng, app đọc số liệu và tạo hóa đơn, có sửa tay, đúng tối thiểu 75%), cùng các quyết định ở "Quyết định của plan". Người thực thi đọc thêm plan giai đoạn 1 (`2026-12-05-store-manager.md`, Task 1-17) và plan trợ lý (`2026-12-06-assistant.md`, Task 18-25).

**Phụ thuộc đã phải xong:** Task 11 (`SaleViewModel`, `SaleScreen`), Task 14 (`FileProvider`), Task 18 (`ProductMatcher`, `NameNormalizer`), Task 21 (`DailyQuota`, `QuotaStore`, `PrefsQuotaStore`), Task 23 (`ImageScale`, `ImageEncoder`, `AssistantConfig`, thiết lập Firebase AI Logic và App Check).

## Global Constraints

Từ spec giai đoạn 1 (nguyên văn giá trị):
- Android, ngôn ngữ **Kotlin**, backend **Firebase**, không có server riêng.
- Bật lưu offline của Firestore. Cửa hàng mất mạng vẫn bán được. Quét phiếu hỏng hoặc mất mạng không được chặn việc bán bằng tay.
- Số lượng là `Long`, tính bằng **đơn vị nhỏ nhất**. Không dùng `Double`/`Float` cho số lượng hay tiền (độ chắc chắn 0..1 của mô hình là ngoại lệ duy nhất, chỉ dùng để gắn nhãn).
- Tiền là `Long` đồng VND. Ba mức giá `RETAIL`, `CONTRACTOR`, `WALK_IN`.
- Bán thiếu kho thì chặn. Người bán sửa giá từng dòng ngay trên hóa đơn. Giá thấp hơn giá vốn thì cảnh báo nhưng vẫn cho bán.
- Giai đoạn 1 không làm quét bảng giá bằng ảnh. Tính năng này là việc khác: quét phiếu **bán hàng**.

Từ plan trợ lý:
- Gemini gọi qua Firebase AI Logic, không giữ API key trong app. Giao diện dùng token và component trong `ui/theme` và `HitasComponents.kt`, không dùng `androidx.compose.material3.FilterChip` trực tiếp.

Quyết định của plan (người dùng có thể đổi):
- **Phiếu gồm tên hàng, số lượng, đơn vị (đơn vị có thể thiếu).** Giá **không đọc từ phiếu**: luôn lấy từ bảng giá theo mức khách của danh mục (`PriceResolver`), người bán vẫn sửa giá từng dòng ở màn Bán như cũ.
- **Không bao giờ tự bán.** Quét xong chỉ nạp giỏ. Dòng nào app không chắc buộc người dùng xem và bấm "Đúng" hoặc sửa mới được tạo hóa đơn.
- **Cách đo 75%:** độ chính xác dòng hàng = số dòng đúng cả hàng lẫn số lượng (theo đơn vị nhỏ nhất) chia cho `max(số dòng thật, số dòng app đọc ra)`, nên bỏ sót dòng và đọc thừa dòng đều bị trừ điểm. Cổng đạt: **≥ 0.75** độ chính xác dòng hàng **và ≥ 0.90** độ chính xác của những dòng app gắn nhãn "chắc chắn" (để sự chú ý của người dùng dồn vào dòng thật sự cần xem), đo trên nhóm phiếu `holdout`.
- **Bộ phiếu mẫu do cửa hàng cung cấp:** tối thiểu 40 phiếu thật chụp bằng điện thoại, ánh sáng khác nhau, ít nhất 10 phiếu chữ xấu hoặc viết tắt, chia `dev` (25, dùng để chỉnh) và `holdout` (15, chỉ dùng để quyết định, không chỉnh theo). Không sửa đáp án để qua cổng.
- **Đọc chữ bằng Gemini**, không dùng OCR cục bộ, vì chữ viết tay tiếng Việt có dấu. Mất mạng hoặc lỗi thì báo và mở giỏ trống để nhập tay.
- **Học tên gọi tắt:** khi người dùng sửa một dòng sang hàng X, app lưu chữ viết trên phiếu thành tên gọi của X (`Product.aliases`), lần sau tự khớp.
- **Hạn mức quét:** 30 lần mỗi ngày mỗi máy, bộ đếm riêng với trợ lý.
- **Một ảnh một phiếu.** Ảnh chụp đầy đủ độ phân giải, thu nhỏ cạnh dài tối đa 2048 px, JPEG chất lượng 85. Nhiều trang chưa hỗ trợ.
- **Hàng không có trong danh mục:** dòng "chưa khớp", người dùng chọn hàng khác hoặc bỏ dòng. App không tự tạo hàng mới.
- **Tên khách trên phiếu** chỉ hiện làm gợi ý, người bán chọn khách ở màn Bán.
- **Quyền riêng tư:** ảnh phiếu (có thể có tên khách, tên hàng) gửi lên Google Gemini. Màn quét có dòng thông báo.

Plan **không thể bảo đảm trước** 75%, vì con số phụ thuộc chữ viết thật của cửa hàng. Plan làm cho nó đo được sớm (Task 32) và có các đòn bẩy để nâng (nhắc lệnh, ngưỡng khớp, học tên gọi tắt, kiểm tra chất lượng ảnh).

## Review Focus

Các tình huống spec ngầm hiểu nhưng không nói. Mỗi dòng có test ở task chủ.

1. Tên hàng trên phiếu viết tắt, không dấu, hoặc chung chung ("dd 2.5", "day dien"): khớp được qua tên gọi đã học; nếu hai hàng gần giống nhau thì **không tự chọn**, gắn "cần kiểm tra" kèm các ứng viên. Task 26, 28.
2. Số lượng viết `1,5`, `0,005`, thiếu, hoặc không đọc được: `1,5` ra đúng 150 cm; số lượng không đọc được **không bao giờ** thành 0 hoặc 1 mặc định mà chặn việc tạo hóa đơn; đơn vị thiếu thì giả định có đánh dấu. Task 28, 33.
3. Ảnh mờ, tối, quá nhỏ, hoặc không phải phiếu hàng: báo chụp lại, không tạo dòng bịa, không tiêu hao lượt quét khi ảnh bị từ chối trước. Task 30, 31.
4. Không tự bán và không qua mặt kho: dòng chưa được xác nhận khóa nút tạo hóa đơn; hàng vượt tồn vẫn vào giỏ để người bán thấy lỗi `InsufficientStock` thay vì bị lặng lẽ bỏ. Task 33.
5. Mô hình trả JSON hỏng, mất mạng, hết lượt: thử lại tối đa một lần khi JSON hỏng, ảnh được giữ để thử lại, không crash, luôn có đường nhập tay. Task 27, 31, 33.

## Mốc độc lập

Mỗi task kết thúc bằng thứ chạy và test được. Mốc: M9 = Task 26-29 (tên gọi tắt, đọc JSON, khớp hàng, bộ đo), M10 = Task 30-32 (chất lượng ảnh, bộ quét, Gemini **và cổng 75%**), M11 = Task 33-34 (sửa tay và giao diện). **Dừng sau Task 32 nếu chưa qua cổng**: báo kết quả cho người dùng, không làm tiếp giao diện.

## Cấu trúc file

```
app/src/main/java/com/example/hitasshop/
  domain/slip/
    SlipModels.kt          # RawSlip, RawSlipLine
    SlipParser.kt          # JSON của mô hình -> RawSlip
    SlipMatcher.kt         # RawSlip -> ReviewLine (khớp hàng, đơn vị, số lượng, nhãn)
    SlipEvaluator.kt       # đo độ chính xác, GoldenSet (đọc bộ phiếu mẫu)
    ImageQuality.kt        # mờ, tối, nhỏ (thuần Kotlin)
    SlipScanner.kt         # SlipExtractor, ScanOutcome, SlipScanner
  data/ai/
    SlipImageQuality.kt    # giải mã JPEG -> xám -> ImageQuality
    FirebaseSlipExtractor.kt, SlipPrompt.kt
  feature/slip/
    SlipReviewViewModel.kt, PendingSaleLines.kt
    SlipScanScreen.kt, SlipReviewScreen.kt
  di/SlipModule.kt
app/src/androidTest/assets/slips/{catalog.json, dev/NN.jpg+NN.json, holdout/NN.jpg+NN.json}
```

---

### Task 26: Tên gọi tắt của hàng và xếp hạng khớp

**Files:**
- Modify: `domain/model/Models.kt`, `domain/repo/Repositories.kt`, `data/memory/InMemoryStore.kt`, `data/firestore/Mappers.kt`, `data/firestore/FirestoreRepositories.kt`, `domain/assistant/ProductMatcher.kt`
- Test: `domain/assistant/ProductMatcherTest.kt`, `data/memory/InMemoryStoreTest.kt`, `data/firestore/MappersTest.kt`, `app/src/androidTest/.../FirestoreRepositoriesTest.kt`

**Interfaces:**
- Consumes: `Product`, `ProductMatcher` (Task 2, 18)
- Produces:
  - `Product.aliases: List<String> = emptyList()` (trường mới có giá trị mặc định; mapper dùng mặc định khi thiếu, ghi `schemaVersion` như cũ).
  - `ProductRepository.addAlias(productId: String, alias: String)`: thêm tên gọi tắt, không trùng (so sánh theo `NameNormalizer.normalize`), alias rỗng bị bỏ. Firestore dùng `FieldValue.arrayUnion`.
  - `data class Scored(val product: Product, val score: Double)`
  - `ProductMatcher.rank(query: String, products: List<Product>, limit: Int = 3): List<Scored>`: điểm của một hàng = **Jaccard** giữa tập từ (đã bỏ dấu, chữ thường) của câu hỏi và tập từ của tên hàng, lấy giá trị lớn nhất giữa tên và từng alias; chỉ giữ điểm > 0; sắp xếp điểm giảm dần rồi tên tăng dần.
  - `ProductMatcher.search` (Task 18) cũng tìm trong `aliases`.

- [ ] **Step 1: Write the failing tests**

```kotlin
// ProductMatcherTest (thêm)
private val aliased = Fixtures.wire().copy(category = "Đồ điện", aliases = listOf("dd 2.5"))
private val double = aliased.copy(id = "p2", name = "Dây điện 2.5 đôi", aliases = emptyList())

@Test fun `rank gives 1 for exact name or exact alias`() {
    assertEquals(1.0, ProductMatcher.rank("Dây điện 2.5", listOf(aliased)).single().score, 1e-9)
    assertEquals(1.0, ProductMatcher.rank("dd 2.5", listOf(aliased)).single().score, 1e-9)
}
@Test fun `rank orders by jaccard`() {
    val r = ProductMatcher.rank("day dien", listOf(double, aliased))
    assertEquals(listOf("p1", "p2"), r.map { it.product.id })
    assertEquals(2.0 / 3, r[0].score, 1e-9); assertEquals(0.5, r[1].score, 1e-9)
}
@Test fun `search also looks in aliases`() {
    assertEquals(listOf("p1"), ProductMatcher.search("dd", listOf(aliased, Fixtures.wire().copy(id = "x", name = "Ổ cắm"))).map { it.id })
}
// InMemoryStoreTest (thêm)
@Test fun `addAlias stores once and ignores blanks`() = runTest {
    val s = InMemoryStore().also { it.upsert(Fixtures.wire()) }
    s.addAlias("p1", "dd 2.5"); s.addAlias("p1", "  DD   2.5 "); s.addAlias("p1", "  ")
    assertEquals(listOf("dd 2.5"), s.get("p1")!!.aliases)
}
// MappersTest (thêm)
@Test fun `product without aliases field reads as empty list`() { /* map thiếu "aliases" -> aliases == emptyList() */ }
// FirestoreRepositoriesTest (thêm, emulator)
@Test fun `addAlias uses arrayUnion and keeps one copy`() = runBlocking {
    products.upsert(Fixtures.wire()); products.addAlias("p1", "dd 2.5"); products.addAlias("p1", "dd 2.5")
    assertEquals(listOf("dd 2.5"), products.get("p1")!!.aliases)
}
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "*ProductMatcherTest" --tests "*InMemoryStoreTest" --tests "*MappersTest"`
Expected: FAIL, `aliases` và `addAlias` chưa có.

- [ ] **Step 3: Implement** các thay đổi ở Interfaces. `InMemoryStore.addAlias` và Firestore đều chuẩn hóa bằng `NameNormalizer.normalize` trước khi so trùng; Firestore ghi alias đã cắt khoảng trắng (không ép chữ thường, giữ nguyên cách người dùng viết).

- [ ] **Step 4: Run to verify it passes**

Run: như Step 2, rồi `firebase emulators:start --only firestore` và `./gradlew :app:connectedDebugAndroidTest --tests "*FirestoreRepositoriesTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat(catalog): product aliases and scored ranking"
```

---

### Task 27: Đọc JSON mô hình trả về

**Files:**
- Create: `domain/slip/SlipModels.kt`, `domain/slip/SlipParser.kt`
- Test: `domain/slip/SlipParserTest.kt`

**Interfaces:**
- Produces:

```kotlin
data class RawSlipLine(val rowIndex: Int, val text: String, val name: String, val qtyText: String, val unitText: String, val confidence: Double)
data class RawSlip(val isSlip: Boolean, val customerName: String, val lines: List<RawSlipLine>)
object SlipParser { fun parse(text: String): Result<RawSlip> }
```

Quy tắc: bỏ hàng rào markdown (```` ```json ````); khóa lạ bị bỏ qua; `qty` có thể là chuỗi hoặc số (`1.5` → `"1.5"`); trường thiếu → chuỗi rỗng; `confidence` thiếu → `0.5`, kẹp vào `[0, 1]`; dòng vừa không có `name` vừa không có `qty` bị bỏ nhưng `rowIndex` vẫn là vị trí 1-based **trong mảng gốc**; `isSlip` thiếu → `lines` không rỗng; `isSlip = false` → `lines` rỗng; JSON hỏng hoặc gốc không phải object → `Result.failure`.

- [ ] **Step 1: Write the failing test**

```kotlin
class SlipParserTest {
    private fun ok(s: String) = SlipParser.parse(s).getOrThrow()
    @Test fun `parses a clean response`() {
        val r = ok("""{"isSlip":true,"customerName":"Anh Ba","lines":[{"text":"dây 2.5 3 cuộn","name":"dây 2.5","qty":"3","unit":"cuộn","confidence":0.9}]}""")
        assertEquals(RawSlip(true, "Anh Ba", listOf(RawSlipLine(1, "dây 2.5 3 cuộn", "dây 2.5", "3", "cuộn", 0.9))), r)
    }
    @Test fun `strips markdown fences and ignores unknown keys`() {
        val r = ok("```json\n{\"isSlip\":true,\"extra\":1,\"lines\":[{\"name\":\"A\",\"qty\":\"1\",\"note\":\"x\"}]}\n```")
        assertEquals("A", r.lines.single().name)
    }
    @Test fun `numeric qty, missing fields and confidence defaults`() {
        val l = ok("""{"lines":[{"name":"A","qty":1.5}]}""").lines.single()
        assertEquals("1.5", l.qtyText); assertEquals("", l.unitText); assertEquals(0.5, l.confidence, 1e-9)
    }
    @Test fun `confidence is clamped`() {
        val ls = ok("""{"lines":[{"name":"A","qty":"1","confidence":7},{"name":"B","qty":"1","confidence":-2}]}""").lines
        assertEquals(listOf(1.0, 0.0), ls.map { it.confidence })
    }
    @Test fun `empty rows are dropped but row index keeps the original position`() {
        val r = ok("""{"lines":[{"name":"","qty":""},{"name":"B","qty":"2"}]}""")
        assertEquals(listOf(2), r.lines.map { it.rowIndex })
    }
    @Test fun `isSlip false means no lines and missing isSlip follows the lines`() {
        assertTrue(ok("""{"isSlip":false,"lines":[{"name":"A","qty":"1"}]}""").lines.isEmpty())
        assertFalse(ok("""{"lines":[]}""").isSlip); assertTrue(ok("""{"lines":[{"name":"A","qty":"1"}]}""").isSlip)
    }
    @Test fun `malformed json and non-object roots fail`() {
        assertTrue(SlipParser.parse("không phải json").isFailure); assertTrue(SlipParser.parse("[1,2]").isFailure)
    }
}
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "*SlipParserTest"`
Expected: FAIL.

- [ ] **Step 3: Implement** `SlipParser` bằng `Json.parseToJsonElement` và đọc tay từng trường.

- [ ] **Step 4: Run to verify it passes**

Run: `./gradlew :app:testDebugUnitTest --tests "*SlipParserTest"`
Expected: PASS (7 test).

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat(slip): tolerant parser for the model's slip json"
```

---

### Task 28: Khớp dòng phiếu với danh mục

**Files:**
- Create: `domain/slip/SlipMatcher.kt`
- Test: `domain/slip/SlipMatcherTest.kt`

**Interfaces:**
- Consumes: `RawSlip`, `RawSlipLine` (Task 27), `ProductMatcher.rank`, `Scored` (Task 26), `Quantities.parse` (Task 2), `PriceResolver.price` (Task 4), `NameNormalizer`
- Produces:

```kotlin
enum class LineStatus { CONFIDENT, NEEDS_REVIEW, UNMATCHED }
enum class LineIssue { AMBIGUOUS_PRODUCT, LOW_TEXT_CONFIDENCE, UNIT_ASSUMED, UNIT_UNKNOWN, QTY_UNREADABLE, NO_PRODUCT }
data class Resolved(val unit: UnitDef?, val unitAssumed: Boolean, val qtyBase: Long?)
data class ReviewLine(val rowIndex: Int, val rawText: String, val rawName: String, val unitText: String, val qtyText: String,
                      val candidates: List<Scored>, val product: Product?, val unit: UnitDef?, val qtyBase: Long?,
                      val status: LineStatus, val issues: Set<LineIssue>)
object SlipMatcher {
    const val CONFIDENT_SCORE = 0.8; const val AMBIGUITY_GAP = 0.2; const val MIN_CANDIDATE = 0.3; const val MIN_TEXT_CONFIDENCE = 0.6
    fun resolve(product: Product, unitText: String, qtyText: String, tier: PriceTier = PriceTier.RETAIL): Resolved
    fun match(slip: RawSlip, products: List<Product>, tier: PriceTier = PriceTier.RETAIL): List<ReviewLine>
}
```

Quy tắc `resolve`: `unitText` rỗng → đơn vị = đơn vị có `factor` nhỏ nhất mà `PriceResolver.price(product, unit.id, tier) != null`, không có thì đơn vị `factor` nhỏ nhất, `unitAssumed = true`. Có chữ → so khớp tên đơn vị sau khi bỏ dấu và chữ thường, riêng `met`/`mtr` đổi thành `m`; không khớp → `unit = null`. `qtyBase = unit?.let { Quantities.parse(qtyText, it.factor) }` (không đọc được là `null`, không có mặc định).

Quy tắc `match` cho mỗi dòng: xếp hạng bằng `ProductMatcher.rank(rawName.ifBlank { text }, products, 3)` rồi bỏ điểm `< MIN_CANDIDATE`. Không còn ứng viên → `UNMATCHED`, `issues = {NO_PRODUCT}`, `product/unit/qtyBase = null`. Ngược lại `product` = ứng viên đầu; hàng chắc chắn khi điểm đầu `>= CONFIDENT_SCORE` **và** (không có ứng viên hai hoặc `điểm đầu - điểm hai >= AMBIGUITY_GAP`). Thêm `AMBIGUOUS_PRODUCT` nếu không chắc, `LOW_TEXT_CONFIDENCE` nếu `confidence < MIN_TEXT_CONFIDENCE`, `UNIT_ASSUMED`, `UNIT_UNKNOWN` (có chữ đơn vị mà không khớp), `QTY_UNREADABLE` (`qtyBase == null`). `status = CONFIDENT` khi `issues` rỗng, ngược lại `NEEDS_REVIEW`. Bốn hằng số chỉ được chỉnh dựa trên bộ phiếu `dev` (Task 32).

- [ ] **Step 1: Write the failing test**

```kotlin
class SlipMatcherTest {
    private val p1 = Fixtures.wire().copy(category = "Đồ điện", aliases = listOf("dd 2.5"))   // cuộn 1000, m 100, cm 1; giá lẻ cuộn và m
    private val p2 = p1.copy(id = "p2", name = "Dây điện 2.5 đôi", aliases = emptyList())
    private val p3 = p1.copy(id = "p3", name = "Công tắc đôi", aliases = emptyList())
    private val catalog = listOf(p1, p2, p3)
    private fun raw(name: String, qty: String, unit: String, conf: Double = 0.9) =
        RawSlip(true, "", listOf(RawSlipLine(1, "$name $qty $unit", name, qty, unit, conf)))
    private fun one(name: String, qty: String, unit: String, conf: Double = 0.9) = SlipMatcher.match(raw(name, qty, unit, conf), catalog).single()

    @Test fun `exact name with unit and quantity is confident`() {
        val l = one("Dây điện 2.5", "3", "cuộn")
        assertEquals(LineStatus.CONFIDENT, l.status); assertEquals("p1", l.product!!.id); assertEquals(3000L, l.qtyBase)
    }
    @Test fun `a learned alias matches confidently`() { assertEquals(LineStatus.CONFIDENT, one("dd 2.5", "2", "cuộn").status) }
    @Test fun `generic name that fits two products is not auto-picked`() {
        val l = one("dây điện", "2", "m")
        assertEquals(LineStatus.NEEDS_REVIEW, l.status); assertTrue(LineIssue.AMBIGUOUS_PRODUCT in l.issues)
        assertEquals(listOf("p1", "p2"), l.candidates.map { it.product.id }); assertEquals("p1", l.product!!.id)
    }
    @Test fun `unknown product is unmatched with nothing guessed`() {
        val l = one("máy khoan", "1", "cái")
        assertEquals(LineStatus.UNMATCHED, l.status); assertNull(l.product); assertNull(l.qtyBase)
    }
    @Test fun `vietnamese decimal comma and metre synonym`() {
        assertEquals(150L, one("Dây điện 2.5", "1,5", "mét").qtyBase)
    }
    @Test fun `unreadable or fractional quantities are never defaulted`() {
        listOf("0,005", "abc", "").forEach {
            val l = one("Dây điện 2.5", it, "m")
            assertNull(it, l.qtyBase); assertTrue(LineIssue.QTY_UNREADABLE in l.issues); assertEquals(LineStatus.NEEDS_REVIEW, l.status)
        }
    }
    @Test fun `missing unit is assumed as the smallest priced unit and flagged`() {
        val l = one("Dây điện 2.5", "3", "")
        assertEquals("m", l.unit!!.id); assertEquals(300L, l.qtyBase); assertTrue(LineIssue.UNIT_ASSUMED in l.issues)
    }
    @Test fun `unknown unit text is flagged and gives no quantity`() {
        val l = one("Dây điện 2.5", "3", "tạ")
        assertNull(l.unit); assertNull(l.qtyBase); assertTrue(LineIssue.UNIT_UNKNOWN in l.issues)
    }
    @Test fun `low text confidence needs review even when everything else fits`() {
        val l = one("Dây điện 2.5", "3", "cuộn", conf = 0.3)
        assertEquals(setOf(LineIssue.LOW_TEXT_CONFIDENCE), l.issues)
    }
}
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "*SlipMatcherTest"`
Expected: FAIL.

- [ ] **Step 3: Implement** `SlipMatcher` theo quy tắc ở Interfaces.

- [ ] **Step 4: Run to verify it passes**

Run: `./gradlew :app:testDebugUnitTest --tests "*SlipMatcherTest"`
Expected: PASS (9 test).

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat(slip): match slip lines to catalog with confidence labels"
```

---

### Task 29: Bộ đo độ chính xác và đọc bộ phiếu mẫu

**Files:**
- Create: `domain/slip/SlipEvaluator.kt`
- Test: `domain/slip/SlipEvaluatorTest.kt`, `domain/slip/GoldenSetTest.kt`

**Interfaces:**
- Consumes: `ReviewLine`, `LineStatus` (Task 28), `Product`, `UnitDef`, `PriceRule`, `Quantities.parse`
- Produces:

```kotlin
data class TruthLine(val productId: String, val qtyBase: Long)
data class SlipCase(val id: String, val truth: List<TruthLine>)
data class SlipScore(val caseId: String, val correct: Int, val truthCount: Int, val predictedCount: Int, val confidentCorrect: Int, val confidentCount: Int)
data class EvalReport(val lineAccuracy: Double, val slipAccuracy: Double, val confidentPrecision: Double, val perSlip: List<SlipScore>)
object SlipEvaluator {
    fun scoreSlip(case: SlipCase, predicted: List<ReviewLine>): SlipScore
    fun report(scores: List<SlipScore>): EvalReport
}
object GoldenSet {
    fun parseCatalog(json: String): List<Product>
    fun parseTruth(id: String, json: String, catalog: List<Product>): SlipCase     // ném IllegalArgumentException khi đáp án sai
}
```

`scoreSlip`: duyệt `predicted` theo thứ tự, mỗi dòng có `product` và `qtyBase` khác `null` thì thử tiêu thụ một dòng `TruthLine(product.id, qtyBase)` còn lại (so sánh như **đa tập**, trùng lặp tính từng dòng); tiêu thụ được thì `correct++` (và `confidentCorrect++` nếu `status == CONFIDENT`). `predictedCount = predicted.size`, `confidentCount` = số dòng `CONFIDENT`. `report`: `lineAccuracy = Σcorrect / Σ max(truthCount, predictedCount)`; `slipAccuracy` = tỷ lệ phiếu có `correct == truthCount == predictedCount`; `confidentPrecision = ΣconfidentCorrect / ΣconfidentCount`; mẫu số bằng 0 thì kết quả `0.0`.

Định dạng bộ mẫu: `catalog.json` là mảng `{"id","name","aliases":[..],"units":[{"id","name","factor"}],"prices":[{"unitId","tier","kind","value"}]}` (`category` để rỗng, `purchaseUnitId` = đơn vị `factor` lớn nhất); `NN.json` là `{"lines":[{"productId","qty","unit"}]}` với `qty` viết tự nhiên ("1,5") và `unit` là **tên** đơn vị, đổi sang `qtyBase` bằng `Quantities.parse`.

- [ ] **Step 1: Write the failing tests**

```kotlin
class SlipEvaluatorTest {
    private fun line(p: String?, q: Long?, st: LineStatus = LineStatus.CONFIDENT) = ReviewLine(1, "", "", "", "", emptyList(),
        p?.let { Fixtures.wire().copy(id = it) }, null, q, st, emptySet())
    private fun case(vararg t: Pair<String, Long>) = SlipCase("c", t.map { TruthLine(it.first, it.second) })

    @Test fun `perfect slip`() {
        val s = SlipEvaluator.scoreSlip(case("p1" to 300, "p2" to 1000), listOf(line("p1", 300), line("p2", 1000)))
        assertEquals(SlipScore("c", 2, 2, 2, 2, 2), s)
    }
    @Test fun `extra lines and wrong quantities both cost accuracy`() {
        val s = SlipEvaluator.scoreSlip(case("p1" to 300), listOf(line("p1", 300), line("p9", 100)))
        assertEquals(1, s.correct); assertEquals(2, s.predictedCount)
        assertEquals(0.5, SlipEvaluator.report(listOf(s)).lineAccuracy, 1e-9)
    }
    @Test fun `duplicate truth lines are matched as a multiset`() {
        val s = SlipEvaluator.scoreSlip(case("p1" to 100, "p1" to 100), listOf(line("p1", 100)))
        assertEquals(1, s.correct); assertEquals(2, s.truthCount)
    }
    @Test fun `lines without product or quantity are never correct`() {
        val s = SlipEvaluator.scoreSlip(case("p1" to 100), listOf(line(null, null, LineStatus.UNMATCHED), line("p1", null, LineStatus.NEEDS_REVIEW)))
        assertEquals(0, s.correct)
    }
    @Test fun `report aggregates lines, slips and confident precision`() {
        val a = SlipEvaluator.scoreSlip(case("p1" to 300, "p2" to 1000), listOf(line("p1", 300), line("p2", 1000)))
        val b = SlipEvaluator.scoreSlip(case("p1" to 300, "p2" to 1000), listOf(line("p1", 300), line("p2", 2000)))
        val r = SlipEvaluator.report(listOf(a, b))
        assertEquals(0.75, r.lineAccuracy, 1e-9); assertEquals(0.5, r.slipAccuracy, 1e-9); assertEquals(0.75, r.confidentPrecision, 1e-9)
    }
    @Test fun `empty report is all zero`() { assertEquals(0.0, SlipEvaluator.report(emptyList()).lineAccuracy, 0.0) }
}
class GoldenSetTest {
    private val catalogJson = """[{"id":"p1","name":"Dây điện 2.5","aliases":["dd 2.5"],"units":[{"id":"roll","name":"cuộn","factor":1000},{"id":"m","name":"m","factor":100},{"id":"cm","name":"cm","factor":1}],"prices":[{"unitId":"m","tier":"RETAIL","kind":"FIXED","value":25000}]}]"""
    @Test fun `catalog parses units, aliases and prices`() {
        val p = GoldenSet.parseCatalog(catalogJson).single()
        assertEquals(listOf("dd 2.5"), p.aliases); assertEquals(3, p.units.size); assertEquals("roll", p.purchaseUnitId)
        assertEquals(PriceRule("m", PriceTier.RETAIL, PriceKind.FIXED, 25_000), p.prices.single())
    }
    @Test fun `truth converts natural quantities to base units`() {
        val c = GoldenSet.parseTruth("01", """{"lines":[{"productId":"p1","qty":"1,5","unit":"m"}]}""", GoldenSet.parseCatalog(catalogJson))
        assertEquals(SlipCase("01", listOf(TruthLine("p1", 150))), c)
    }
    @Test fun `a wrong answer key fails loudly`() {
        val cat = GoldenSet.parseCatalog(catalogJson)
        assertThrows(IllegalArgumentException::class.java) { GoldenSet.parseTruth("02", """{"lines":[{"productId":"zz","qty":"1","unit":"m"}]}""", cat) }
        assertThrows(IllegalArgumentException::class.java) { GoldenSet.parseTruth("03", """{"lines":[{"productId":"p1","qty":"0,005","unit":"m"}]}""", cat) }
    }
}
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "*SlipEvaluatorTest" --tests "*GoldenSetTest"`
Expected: FAIL.

- [ ] **Step 3: Implement** `SlipEvaluator` và `GoldenSet` theo Interfaces.

- [ ] **Step 4: Run to verify it passes**

Run: như Step 2.
Expected: PASS (9 test).

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat(slip): accuracy evaluator and golden set loader"
```

---

### Task 30: Kiểm tra chất lượng ảnh

**Files:**
- Create: `domain/slip/ImageQuality.kt`, `data/ai/SlipImageQuality.kt`
- Modify: `data/ai/ImageScale.kt` (`ImageEncoder.toJpeg(bitmap: Bitmap, maxEdge: Int = 1024, quality: Int = 80)`: thêm hai tham số có mặc định, hành vi cũ giữ nguyên)
- Test: `domain/slip/ImageQualityTest.kt`, `app/src/androidTest/.../SlipImageQualityTest.kt`

**Interfaces:**
- Produces:

```kotlin
enum class QualityIssue { TOO_SMALL, TOO_DARK, TOO_BLURRY }
data class QualityReport(val ok: Boolean, val issue: QualityIssue? = null)
object ImageQuality {
    const val MIN_LONG_EDGE = 300; const val MIN_MEAN = 60.0; const val MIN_LAPLACIAN_VARIANCE = 60.0
    fun assess(gray: IntArray, width: Int, height: Int): QualityReport   // gray 0..255, đã thu nhỏ cạnh dài <= 512
}
object SlipImageQuality { fun check(jpeg: ByteArray): QualityReport }   // giải mã bằng inSampleSize về cạnh dài <= 512, đổi sang xám (0.299R + 0.587G + 0.114B), gọi ImageQuality.assess
```

Thứ tự kiểm tra: `TOO_SMALL` (cạnh dài `< MIN_LONG_EDGE`), `TOO_DARK` (trung bình `< MIN_MEAN`), `TOO_BLURRY` (phương sai của Laplacian 4 láng giềng `< MIN_LAPLACIAN_VARIANCE`, tính trên điểm ảnh bên trong). Ngưỡng là điểm xuất phát, chỉnh bằng ảnh thật ở Task 32. Ảnh không giải mã được → `QualityReport(false, TOO_SMALL)`.

- [ ] **Step 1: Write the failing tests**

```kotlin
class ImageQualityTest {
    private fun flat(v: Int, w: Int = 400, h: Int = 300) = IntArray(w * h) { v }
    private fun checker(w: Int = 400, h: Int = 300) = IntArray(w * h) { if ((it % w + it / w) % 2 == 0) 255 else 0 }
    @Test fun `tiny image is too small`() { assertEquals(QualityIssue.TOO_SMALL, ImageQuality.assess(flat(128, 100, 100), 100, 100).issue) }
    @Test fun `dark image is too dark`() { assertEquals(QualityIssue.TOO_DARK, ImageQuality.assess(flat(20), 400, 300).issue) }
    @Test fun `flat mid gray has no detail so it counts as blurry`() { assertEquals(QualityIssue.TOO_BLURRY, ImageQuality.assess(flat(128), 400, 300).issue) }
    @Test fun `sharp detailed image passes`() { assertTrue(ImageQuality.assess(checker(), 400, 300).ok) }
}
```
Instrumented `SlipImageQualityTest`: bitmap 1200×900 đen → `TOO_DARK`; bitmap bàn cờ trắng đen nén JPEG → `ok`.

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "*ImageQualityTest"`
Expected: FAIL.

- [ ] **Step 3: Implement** `ImageQuality`, `SlipImageQuality` và đổi chữ ký `ImageEncoder.toJpeg`.

- [ ] **Step 4: Run to verify it passes**

Run: `./gradlew :app:testDebugUnitTest --tests "*ImageQualityTest"` rồi `./gradlew :app:connectedDebugAndroidTest --tests "*SlipImageQualityTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat(slip): image quality gate for dark, blurry and tiny photos"
```

---

### Task 31: Bộ quét phiếu (SlipScanner)

**Files:**
- Create: `domain/slip/SlipScanner.kt`
- Test: `domain/slip/SlipScannerTest.kt`, `domain/slip/FakeExtractor.kt` (thư mục test: nhận `Result<String>` lần lượt, hết thì lặp lại cái cuối, đếm `calls`)

**Interfaces:**
- Consumes: `SlipParser`, `SlipMatcher`, `ReviewLine` (Task 27, 28), `QualityReport`, `QualityIssue` (Task 30), `DailyQuota` (Task 21), `ProductRepository.observeAll`
- Produces:

```kotlin
interface SlipExtractor { suspend fun extract(jpeg: ByteArray): Result<String> }     // trả JSON thô của mô hình
sealed interface ScanOutcome {
    data class Ready(val lines: List<ReviewLine>, val customerName: String) : ScanOutcome
    data class BadImage(val issue: QualityIssue) : ScanOutcome
    object NotASlip : ScanOutcome
    object QuotaExceeded : ScanOutcome
    data class Failed(val reason: String) : ScanOutcome
}
class SlipScanner(extractor: SlipExtractor, products: ProductRepository, quota: DailyQuota, quality: (ByteArray) -> QualityReport) {
    suspend fun scan(jpeg: ByteArray, tier: PriceTier = PriceTier.RETAIL): ScanOutcome
}
```

Thứ tự `scan`: (1) `quality(jpeg)` không `ok` → `BadImage`, **chưa trừ lượt**; (2) `quota.tryAcquire()` sai → `QuotaExceeded`; (3) `extractor.extract` thất bại → `Failed` (không thử lại, mất mạng thì thử lại vô ích); (4) `SlipParser.parse` thất bại → gọi `extract` thêm **một lần** (cùng một lượt quota), vẫn hỏng → `Failed`; (5) `isSlip == false` hoặc không có dòng → `NotASlip`; (6) `SlipMatcher.match` với `products.observeAll().first()` → `Ready`. `CancellationException` không được nuốt.

- [ ] **Step 1: Write the failing test**

```kotlin
class SlipScannerTest {
    private val zone = ZoneOffset.UTC
    private val clock = Clock.fixed(Instant.parse("2026-12-06T03:00:00Z"), zone)
    private val good = """{"isSlip":true,"customerName":"Anh Ba","lines":[{"text":"Dây điện 2.5 3 cuộn","name":"Dây điện 2.5","qty":"3","unit":"cuộn","confidence":0.95}]}"""
    private fun store() = InMemoryStore().also { s -> runBlocking { s.upsert(Fixtures.wire().copy(category = "Đồ điện")) } }
    private fun scanner(ex: SlipExtractor, quota: DailyQuota = DailyQuota(FakeQuotaStore(), clock, zone, 5),
                        q: (ByteArray) -> QualityReport = { QualityReport(true) }) = SlipScanner(ex, store(), quota, q)

    @Test fun `good photo becomes confident review lines with the customer hint`() = runTest {
        val r = scanner(FakeExtractor(Result.success(good))).scan(byteArrayOf(1)) as ScanOutcome.Ready
        assertEquals("Anh Ba", r.customerName); assertEquals(LineStatus.CONFIDENT, r.lines.single().status)
    }
    @Test fun `bad image is rejected before the model and before the quota`() = runTest {
        val ex = FakeExtractor(Result.success(good)); val quota = DailyQuota(FakeQuotaStore(), clock, zone, 5)
        val r = scanner(ex, quota) { QualityReport(false, QualityIssue.TOO_BLURRY) }.scan(byteArrayOf(1))
        assertEquals(ScanOutcome.BadImage(QualityIssue.TOO_BLURRY), r); assertEquals(0, ex.calls); assertEquals(5, quota.remaining())
    }
    @Test fun `exhausted quota skips the model`() = runTest {
        val ex = FakeExtractor(Result.success(good))
        assertEquals(ScanOutcome.QuotaExceeded, scanner(ex, DailyQuota(FakeQuotaStore(), clock, zone, 0)).scan(byteArrayOf(1))); assertEquals(0, ex.calls)
    }
    @Test fun `not a slip and empty slips are reported`() = runTest {
        assertEquals(ScanOutcome.NotASlip, scanner(FakeExtractor(Result.success("""{"isSlip":false,"lines":[]}"""))).scan(byteArrayOf(1)))
        assertEquals(ScanOutcome.NotASlip, scanner(FakeExtractor(Result.success("""{"lines":[]}"""))).scan(byteArrayOf(1)))
    }
    @Test fun `malformed json is retried once within one quota unit`() = runTest {
        val ex = FakeExtractor(Result.success("không phải json"), Result.success(good)); val quota = DailyQuota(FakeQuotaStore(), clock, zone, 5)
        assertTrue(scanner(ex, quota).scan(byteArrayOf(1)) is ScanOutcome.Ready); assertEquals(2, ex.calls); assertEquals(4, quota.remaining())
    }
    @Test fun `two malformed answers fail without a third call`() = runTest {
        val ex = FakeExtractor(Result.success("xxx"))
        assertTrue(scanner(ex).scan(byteArrayOf(1)) is ScanOutcome.Failed); assertEquals(2, ex.calls)
    }
    @Test fun `network failure fails without retry`() = runTest {
        val ex = FakeExtractor(Result.failure(IOException("offline")))
        assertTrue(scanner(ex).scan(byteArrayOf(1)) is ScanOutcome.Failed); assertEquals(1, ex.calls)
    }
}
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "*SlipScannerTest"`
Expected: FAIL.

- [ ] **Step 3: Implement** `SlipScanner` theo thứ tự ở Interfaces.

- [ ] **Step 4: Run to verify it passes**

Run: `./gradlew :app:testDebugUnitTest --tests "*SlipScannerTest"`
Expected: PASS (7 test).

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat(slip): scanner pipeline with quality gate, quota and one retry"
```

---

### Task 32: Gemini đọc phiếu và cổng 75%

**Files:**
- Create: `data/ai/SlipPrompt.kt`, `data/ai/FirebaseSlipExtractor.kt`, `app/src/androidTest/.../ManualGate.kt` (`interface ManualGate`), `app/src/androidTest/.../SlipAccuracyGateTest.kt`
- Add (người dùng cung cấp): `app/src/androidTest/assets/slips/` theo cấu trúc ở trên
- Test: `SlipAccuracyGateTest.kt` (instrumented, `@Category(ManualGate::class)`, loại khỏi CI)

**Interfaces:**
- Consumes: `SlipExtractor` (Task 31), `SlipScanner`, `SlipEvaluator`, `GoldenSet`, `SlipImageQuality` (Task 29, 30), `AssistantConfig.MODEL`
- Produces:
  - `object SlipPrompt { const val TEXT: String }`
  - `class FirebaseSlipExtractor(modelName: String = AssistantConfig.MODEL) : SlipExtractor`: gửi ảnh JPEG (`image/jpeg`) cùng `SlipPrompt.TEXT`, cấu hình `temperature = 0`, `responseMimeType = "application/json"` và `responseSchema` đúng dạng `{isSlip: boolean, customerName: string, lines: [{text, name, qty, unit: string, confidence: number}]}`. Mọi exception (trừ `CancellationException`) thành `Result.failure`.

`SlipPrompt.TEXT` (nguyên văn):

```
Đây là ảnh phiếu viết tay (hoặc in) liệt kê hàng bán của một cửa hàng vật tư. Đọc từng dòng hàng theo thứ tự từ trên xuống. Mỗi dòng trả về: text là nguyên văn dòng đọc được, name là tên món hàng (bỏ số lượng và đơn vị), qty là số lượng đúng như viết (giữ dấu phẩy hoặc dấu chấm thập phân, để chuỗi rỗng nếu không đọc rõ), unit là đơn vị đúng như viết (để chuỗi rỗng nếu không viết), confidence từ 0 đến 1 là mức chắc chắn của bạn về dòng đó. Không đoán số lượng không đọc được. Không thêm dòng không có trong ảnh. Không tự tính tiền, không tự đổi đơn vị. customerName là tên khách nếu phiếu có ghi, ngược lại để chuỗi rỗng. Nếu ảnh không phải phiếu hàng hóa thì trả isSlip là false và lines rỗng.
```

- [ ] **Step 1: Write the failing test** (đặt bộ phiếu mẫu vào `assets/slips/` trước)

```kotlin
@Category(ManualGate::class)
class SlipAccuracyGateTest {
    private val ctx = InstrumentationRegistry.getInstrumentation().context
    private fun text(path: String) = ctx.assets.open(path).bufferedReader().readText()
    private fun bytes(path: String) = ctx.assets.open(path).readBytes()
    private object OpenQuota : QuotaStore { var r: QuotaRecord? = null; override fun get() = r; override fun put(record: QuotaRecord) { r = record } }

    private fun run(folder: String): EvalReport = runBlocking {
        val catalog = GoldenSet.parseCatalog(text("slips/catalog.json"))
        val store = InMemoryStore().also { s -> catalog.forEach { s.upsert(it) } }
        val scanner = SlipScanner(FirebaseSlipExtractor(), store,
            DailyQuota(OpenQuota, Clock.systemUTC(), ZoneOffset.UTC, limit = 10_000), { SlipImageQuality.check(it) })
        val scores = ctx.assets.list("slips/$folder").orEmpty().filter { it.endsWith(".jpg") }.sorted().map { f ->
            val id = f.removeSuffix(".jpg")
            val case = GoldenSet.parseTruth(id, text("slips/$folder/$id.json"), catalog)
            val lines = (scanner.scan(bytes("slips/$folder/$f")) as? ScanOutcome.Ready)?.lines.orEmpty()
            SlipEvaluator.scoreSlip(case, lines)
        }
        SlipEvaluator.report(scores).also { r ->
            println("[$folder] lineAccuracy=${r.lineAccuracy} slipAccuracy=${r.slipAccuracy} confidentPrecision=${r.confidentPrecision}")
            r.perSlip.filter { it.correct < maxOf(it.truthCount, it.predictedCount) }.forEach { println("  sai: $it") }
        }
    }

    @Test fun `dev report prints metrics for tuning`() { assertTrue(run("dev").perSlip.isNotEmpty()) }
    @Test fun `holdout reaches 75 percent line accuracy and 90 percent confident precision`() {
        val r = run("holdout")
        assertTrue("lineAccuracy=${r.lineAccuracy}", r.lineAccuracy >= 0.75)
        assertTrue("confidentPrecision=${r.confidentPrecision}", r.confidentPrecision >= 0.90)
    }
}
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.example.hitasshop.SlipAccuracyGateTest`
Expected: FAIL, `FirebaseSlipExtractor` chưa định nghĩa.

- [ ] **Step 3: Implement** `SlipPrompt` và `FirebaseSlipExtractor` (ảnh đi qua `ImageEncoder.toJpeg(bitmap, maxEdge = 2048, quality = 85)` ở nơi gọi, extractor nhận sẵn JPEG).

- [ ] **Step 4: Run, tune on dev, then decide on holdout**

Run: lệnh ở Step 2 (cần mạng, Firebase thật, App Check debug token).
Quy trình:
1. Chạy `dev report`, đọc các phiếu sai, phân nhóm lỗi: chữ đọc nhầm, tên không khớp, đơn vị, số lượng, ảnh bị từ chối.
2. Chỉ được chỉnh: `SlipPrompt.TEXT`, bốn hằng số của `SlipMatcher`, ngưỡng `ImageQuality`, thêm `aliases` thật vào `catalog.json` (đúng như cửa hàng sẽ học dần). **Không** sửa đáp án, **không** chỉnh theo `holdout`.
3. Khi `dev` ổn định, chạy `holdout` **một lần** để quyết định.
Expected: PASS với `lineAccuracy >= 0.75` và `confidentPrecision >= 0.90`.
**Nếu chưa đạt: dừng tại đây**, báo cho người dùng số đo, nhóm lỗi chính và đề xuất (bổ sung ví dụ mẫu vào prompt, chuẩn hóa cách viết phiếu như kẻ cột tên, số lượng, đơn vị, thêm phiếu mẫu). Không làm Task 33-34 cho tới khi qua cổng.

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat(slip): gemini slip extractor and accuracy gate on the golden set"
```

---

### Task 33: Sửa tay và nạp giỏ bán

**Files:**
- Create: `feature/slip/SlipReviewViewModel.kt`, `feature/slip/PendingSaleLines.kt`
- Modify: `feature/sale/SaleViewModel.kt` (thêm `loadLines`)
- Test: `feature/slip/SlipReviewViewModelTest.kt`, `feature/slip/PendingSaleLinesTest.kt`, `feature/sale/SaleViewModelTest.kt` (thêm)

**Interfaces:**
- Consumes: `SlipScanner`, `ScanOutcome`, `ReviewLine`, `LineStatus`, `SlipMatcher.resolve` (Task 28, 31), `ProductRepository.observeAll/addAlias` (Task 26), `SaleDraftLine` (Task 5), `ProductMatcher.rank`
- Produces:

```kotlin
class PendingSaleLines { fun put(lines: List<SaleDraftLine>); fun take(): List<SaleDraftLine> }      // take() trả rồi xóa
enum class Phase { IDLE, SCANNING, REVIEWING, FAILED }
data class ReviewRow(val id: Int, val rawText: String, val rawName: String, val unitText: String, val originalStatus: LineStatus,
                     val candidates: List<Scored>, val product: Product?, val unitId: String?, val qtyText: String, val qtyBase: Long?,
                     val confirmed: Boolean, val touched: Boolean)
data class SlipReviewState(val phase: Phase = Phase.IDLE, val rows: List<ReviewRow> = emptyList(), val customerHint: String = "",
                           val message: String? = null, val canProceed: Boolean = false)
class SlipReviewViewModel(scanner: SlipScanner, products: ProductRepository) : ViewModel {
    val state: StateFlow<SlipReviewState>
    fun scan(jpeg: ByteArray); fun retry()
    fun pickProduct(rowId: Int, productId: String); fun setUnit(rowId: Int, unitId: String); fun setQty(rowId: Int, text: String)
    fun confirm(rowId: Int); fun remove(rowId: Int); fun addRow(productId: String)
    suspend fun proceed(): List<SaleDraftLine>
    companion object { /* chuỗi thông báo ở dưới */ }
}
// SaleViewModel: fun loadLines(lines: List<SaleDraftLine>)   // nạp giỏ bằng đơn vị nhỏ nhất, giá niêm yết theo mức khách hiện tại, không đặt giá sửa
```

Quy tắc: `scan` lưu `jpeg` để `retry()` quét lại cùng ảnh; `SCANNING` trong lúc chờ. Kết quả `Ready` → `REVIEWING`, mỗi `ReviewLine` thành một `ReviewRow` (`confirmed = false`, `touched = false`), `customerHint` = tên khách trên phiếu. Các kết quả khác → `FAILED` kèm `message`:
- `BadImage(TOO_DARK)`: "Ảnh quá tối, bạn chụp lại ở chỗ sáng hơn nhé."
- `BadImage(TOO_BLURRY)`: "Ảnh bị mờ, bạn giữ chắc tay và chụp lại nhé."
- `BadImage(TOO_SMALL)`: "Ảnh quá nhỏ, bạn chụp gần phiếu hơn nhé."
- `NotASlip`: "Không thấy dòng hàng nào trong ảnh. Bạn chụp lại rõ cả tờ phiếu nhé."
- `QuotaExceeded`: "Hôm nay đã hết lượt quét phiếu. Bạn nhập tay hoặc quét lại vào ngày mai."
- `Failed`: "Không đọc được phiếu lúc này. Bạn thử lại hoặc nhập tay."

Sửa tay: `pickProduct` đổi hàng, đặt lại đơn vị và số lượng bằng `SlipMatcher.resolve(product, unitText, qtyText)`; `setUnit` đổi đơn vị rồi đọc lại số lượng bằng `Quantities.parse`; `setQty` đọc lại số lượng với đơn vị hiện tại (không đọc được → `qtyBase = null`). Mọi thao tác sửa đặt `touched = true` và `confirmed = true`. `canProceed` = có ít nhất một dòng và mọi dòng đều có `product`, `unitId`, `qtyBase > 0` và (`originalStatus == CONFIDENT` hoặc `confirmed`). `proceed()`: học tên gọi tắt bằng `addAlias(productId, rawName)` cho dòng thỏa **tất cả**: `touched`, `rawName.length >= 3`, `rawName` không chỉ gồm chữ số và dấu, và `ProductMatcher.rank(rawName, [product]).first().score < 1.0`; sau đó trả `SaleDraftLine(productId, unitId, qtyBase)` cho mọi dòng chưa bị `remove`. `addRow` thêm dòng thủ công (`originalStatus = NEEDS_REVIEW`, `rawName = ""`, đơn vị giả định, số lượng trống).

- [ ] **Step 1: Write the failing tests**

```kotlin
class SlipReviewViewModelTest {
    private val zone = ZoneOffset.UTC
    private val clock = Clock.fixed(Instant.parse("2026-12-06T03:00:00Z"), zone)
    private fun slip(vararg l: String) = """{"isSlip":true,"customerName":"Anh Ba","lines":[${l.joinToString(",")}]}"""
    private fun ln(name: String, qty: String, unit: String, conf: Double = 0.9) = """{"text":"$name $qty $unit","name":"$name","qty":"$qty","unit":"$unit","confidence":$conf}"""
    private fun store() = InMemoryStore().also { s -> runBlocking {
        s.upsert(Fixtures.wire().copy(category = "Đồ điện"))
        s.upsert(Fixtures.wire().copy(id = "p2", name = "Dây điện 2.5 đôi", category = "Đồ điện")) } }
    private fun vm(s: InMemoryStore, ex: FakeExtractor) = SlipReviewViewModel(
        SlipScanner(ex, s, DailyQuota(FakeQuotaStore(), clock, zone, 50), { QualityReport(true) }), s)
    private suspend fun SlipReviewViewModel.scanAndWait(j: ByteArray = byteArrayOf(1)) { scan(j); /* chờ trạng thái khác SCANNING */ state.first { it.phase != Phase.SCANNING } }

    @Test fun `confident rows proceed at once and unsure rows block until confirmed`() = runTest {
        val v = vm(store(), FakeExtractor(Result.success(slip(ln("Dây điện 2.5", "3", "cuộn"), ln("dây điện", "2", "m")))))
        v.scanAndWait()
        assertFalse(v.state.value.canProceed)
        v.confirm(v.state.value.rows[1].id)
        assertTrue(v.state.value.canProceed)
    }
    @Test fun `editing quantity re-parses it and blocks unreadable values`() = runTest {
        val v = vm(store(), FakeExtractor(Result.success(slip(ln("Dây điện 2.5", "3", "m")))))
        v.scanAndWait(); val id = v.state.value.rows[0].id
        v.setQty(id, "0,005"); assertNull(v.state.value.rows[0].qtyBase); assertFalse(v.state.value.canProceed)
        v.setQty(id, "1,5"); assertEquals(150L, v.state.value.rows[0].qtyBase); assertTrue(v.state.value.canProceed)
    }
    @Test fun `picking another product re-resolves the unit from the slip text`() = runTest {
        val v = vm(store(), FakeExtractor(Result.success(slip(ln("dây điện", "2", "cuộn")))))
        v.scanAndWait(); v.pickProduct(v.state.value.rows[0].id, "p2")
        assertEquals("p2", v.state.value.rows[0].product!!.id); assertEquals("roll", v.state.value.rows[0].unitId); assertEquals(2000L, v.state.value.rows[0].qtyBase)
    }
    @Test fun `removed rows leave the cart and an empty slip cannot proceed`() = runTest {
        val v = vm(store(), FakeExtractor(Result.success(slip(ln("Dây điện 2.5", "3", "cuộn")))))
        v.scanAndWait(); v.remove(v.state.value.rows[0].id)
        assertFalse(v.state.value.canProceed); assertTrue(v.proceed().isEmpty())
    }
    @Test fun `failure keeps the photo so retry works`() = runTest {
        val v = vm(store(), FakeExtractor(Result.success("""{"isSlip":false,"lines":[]}"""), Result.success(slip(ln("Dây điện 2.5", "3", "cuộn")))))
        v.scanAndWait()
        assertEquals(Phase.FAILED, v.state.value.phase); assertTrue(v.state.value.message!!.startsWith("Không thấy dòng hàng"))
        v.retry(); v.state.first { it.phase == Phase.REVIEWING }
        assertEquals(1, v.state.value.rows.size)
    }
    @Test fun `proceed learns an alias only for lines the user corrected`() = runTest {
        val s = store()
        val v = vm(s, FakeExtractor(Result.success(slip(ln("dd 2.5", "2", "cuộn"), ln("Dây điện 2.5 đôi", "1", "cuộn")))))
        v.scanAndWait(); val first = v.state.value.rows[0]
        assertEquals(LineStatus.UNMATCHED, first.originalStatus)
        v.pickProduct(first.id, "p1"); v.proceed()
        assertEquals(listOf("dd 2.5"), s.get("p1")!!.aliases); assertTrue(s.get("p2")!!.aliases.isEmpty())
    }
    @Test fun `proceed returns base unit sale lines`() = runTest {
        val v = vm(store(), FakeExtractor(Result.success(slip(ln("Dây điện 2.5", "3", "cuộn")))))
        v.scanAndWait()
        assertEquals(listOf(SaleDraftLine("p1", "roll", 3000)), v.proceed())
    }
}
class PendingSaleLinesTest {
    @Test fun `take returns the lines once`() {
        val p = PendingSaleLines(); p.put(listOf(SaleDraftLine("p1", "roll", 1000)))
        assertEquals(1, p.take().size); assertTrue(p.take().isEmpty())
    }
}
// SaleViewModelTest (thêm)
@Test fun `loadLines fills the cart with list prices and keeps over-stock lines visible`() = runTest {
    val v = vm(seeded())                                                // kho 2500 cm
    v.loadLines(listOf(SaleDraftLine("p1", "roll", 1000), SaleDraftLine("p1", "roll", 2000)))
    assertEquals(2, v.state.value.lines.size)
    assertEquals(230_000L, v.state.value.lines[0].unitPrice); assertFalse(v.state.value.lines[0].isOverridden)
    assertTrue((v.state.value.preview as SaleOutcome.Rejected).error is SaleError.InsufficientStock)
}
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests "*SlipReviewViewModelTest" --tests "*PendingSaleLinesTest" --tests "*SaleViewModelTest"`
Expected: FAIL.

- [ ] **Step 3: Implement** `PendingSaleLines`, `SlipReviewViewModel` (`@HiltViewModel`) và `SaleViewModel.loadLines` theo quy tắc ở Interfaces. `PendingSaleLines` là `@Singleton`. Test dùng `Dispatchers.setMain(StandardTestDispatcher())` trong `@Before`.

- [ ] **Step 4: Run to verify it passes**

Run: như Step 2.
Expected: PASS (9 test mới, test cũ của `SaleViewModelTest` vẫn xanh).

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat(slip): review view model, alias learning and cart handoff"
```

---

### Task 34: Màn hình quét phiếu và sửa tay

**Files:**
- Create: `feature/slip/SlipScanScreen.kt`, `feature/slip/SlipReviewScreen.kt`, `di/SlipModule.kt`, `ui/components/PhotoCapture.kt` (chỉ khi chưa tách khỏi Task 25: chụp ảnh đầy đủ bằng `ActivityResultContracts.TakePicture` ghi vào `Uri` trong cache qua `FileProvider` của Task 14, đọc ra `Bitmap`)
- Modify: `feature/Navigation.kt` (route `sale/scan`), `feature/sale/SaleScreen.kt` (nút "Quét phiếu" và nạp `PendingSaleLines` khi mở), `data/ai/PrefsQuotaStore.kt` (thêm tham số `name: String = "assistant_quota"`)
- Test: `app/src/androidTest/.../SlipReviewRowTest.kt`

**Interfaces:**
- Consumes: `SlipReviewViewModel`, `SlipReviewState`, `ReviewRow`, `PendingSaleLines` (Task 33), `ImageEncoder`, `SlipImageQuality` (Task 30), `FirebaseSlipExtractor` (Task 32), `ProductMatcher`, `Quantities`, `HitasCard`, `HitasAlertBanner`, `HitasDashedButton`, `HitasPrimaryButton`, `HitasComponents.FilterChip`
- Produces:
  - `@Composable fun SlipReviewRow(row: ReviewRow, products: List<Product>, onPick: (String) -> Unit, onUnit: (String) -> Unit, onQty: (String) -> Unit, onConfirm: () -> Unit, onRemove: () -> Unit)`, `testTag("slip_row_${row.id}")`, nút xác nhận `testTag("slip_confirm_${row.id}")`.
  - `SlipModule` (Hilt): `SlipExtractor` = `FirebaseSlipExtractor`, `@Named("slip") DailyQuota` giới hạn 30 với `PrefsQuotaStore(context, "slip_quota")`, `SlipScanner` (chất lượng ảnh = `SlipImageQuality::check`).

Chi tiết giao diện:
- Màn **quét** (`SlipScanScreen`): hai nút "Chụp phiếu" (`TakePicture` đầy đủ độ phân giải) và "Chọn ảnh" (`PickVisualMedia`). Ảnh đọc ra `Bitmap` rồi `ImageEncoder.toJpeg(bitmap, maxEdge = 2048, quality = 85)` và gọi `viewModel.scan`. Gợi ý cố định: `Đặt phiếu phẳng, đủ sáng, chụp cả tờ và thẳng góc.` Dòng thông báo cố định: `Ảnh phiếu được gửi tới Google Gemini để đọc.` Khi `SCANNING` hiện "Đang đọc phiếu…". Khi `FAILED` hiện `message` trong `HitasAlertBanner` kèm hai nút "Chụp lại" và "Nhập tay" (mở `sale` với giỏ trống).
- Màn **sửa** (cùng route, `REVIEWING`): ảnh thu nhỏ đầu trang, chạm để xem phóng to trong dialog; `HitasAlertBanner` "Phiếu ghi khách: {tên}" khi `customerHint` không rỗng; mỗi dòng một `HitasCard` (`SlipReviewRow`) có: chữ trên phiếu ("Phiếu ghi: …"), nhãn trạng thái (`CONFIDENT` = Positive tint "Chắc chắn", `NEEDS_REVIEW` = Warning tint "Cần kiểm tra", `UNMATCHED` = AccentTint "Chưa khớp hàng"), các ứng viên hàng dạng chip và ô tìm hàng bằng `ProductMatcher.search`, chip đơn vị, ô số lượng kèm dòng phụ `Quantities.format(qtyBase, units)`, nút "Đúng" (ẩn với dòng chắc chắn chưa sửa) và nút bỏ dòng; `HitasDashedButton` "Thêm dòng"; chân trang "Đã chắc {n}/{tổng} dòng" và `HitasPrimaryButton` "Tạo hóa đơn" khóa tới khi `canProceed`. Bấm "Tạo hóa đơn": `proceed()` → `PendingSaleLines.put(lines)` → điều hướng sang `sale` (xóa `sale/scan` khỏi back stack). `SaleScreen` gọi `SaleViewModel.loadLines(pending.take())` một lần khi mở.

- [ ] **Step 1: Write the failing test**

```kotlin
class SlipReviewRowTest {
    @get:Rule val rule = createComposeRule()
    private val p1 = Fixtures.wire()
    private fun row(status: LineStatus, confirmed: Boolean = false) = ReviewRow(7, "dây 2.5 3 cuộn", "dây 2.5", "cuộn", status,
        emptyList(), p1, "roll", "3", 3000L, confirmed, false)

    @Test fun `unsure row shows its status and the confirm button calls back`() {
        var confirmed = 0
        rule.setContent { SlipReviewRow(row(LineStatus.NEEDS_REVIEW), listOf(p1), {}, {}, {}, { confirmed++ }, {}) }
        rule.onNodeWithText("Cần kiểm tra").assertIsDisplayed()
        rule.onNodeWithTag("slip_confirm_7").performClick()
        assertEquals(1, confirmed)
    }
    @Test fun `confident untouched row has no confirm button`() {
        rule.setContent { SlipReviewRow(row(LineStatus.CONFIDENT), listOf(p1), {}, {}, {}, {}, {}) }
        rule.onNodeWithText("Chắc chắn").assertIsDisplayed()
        rule.onNodeWithTag("slip_confirm_7").assertDoesNotExist()
    }
}
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew :app:connectedDebugAndroidTest --tests "*SlipReviewRowTest"`
Expected: FAIL, `SlipReviewRow` chưa định nghĩa.

- [ ] **Step 3: Implement** các màn hình, `SlipModule`, điều hướng và thay đổi `SaleScreen` theo chi tiết trên. Màu, hình khối, font lấy từ `ui/theme`.

- [ ] **Step 4: Run tests, then verify by hand**

Run: `./gradlew :app:connectedDebugAndroidTest --tests "*SlipReviewRowTest"` rồi `./gradlew :app:testDebugUnitTest :app:assembleDebug`
Expected: PASS và build thành công.
Thủ công, trên máy thật có mạng:
1. Phiếu chữ in rõ, 5 dòng hàng có trong danh mục → các dòng "Chắc chắn" → "Tạo hóa đơn" bấm được ngay → giỏ Bán đúng 5 dòng, giá theo mức khách → bán xong hóa đơn khớp phiếu.
2. Phiếu viết tay có "dd 2.5" → "Chưa khớp hàng" → chọn Dây điện 2.5 → tạo hóa đơn → quét lại phiếu có "dd 2.5" → dòng tự khớp (đã học tên gọi tắt).
3. Chụp tối hoặc rung tay → báo chụp lại, lượt quét không bị trừ. Chụp bàn phím hoặc ảnh không phải phiếu → "Không thấy dòng hàng nào trong ảnh".
4. Bật chế độ máy bay → báo lỗi và nút "Nhập tay" mở giỏ trống, bán tay vẫn chạy.
5. Số lượng vượt tồn → giỏ hiện lỗi thiếu kho, nút Bán khóa.
6. Sửa số lượng thành "0,005" → dòng bị chặn, không tạo được hóa đơn.

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "feat(slip): scan screen, review screen and sale cart handoff"
```

---

## Extension Log

| Ngày | Thay đổi | Lý do |
|---|---|---|
| 2026-12-06 | Bản đầu tiên (Task 26-34) | Người dùng yêu cầu tạo hóa đơn từ ảnh phiếu viết tay, có sửa tay, đúng tối thiểu 75% |
