# Graph Report - HitasShop  (2026-12-06)

## Corpus Check
- cluster-only mode — file stats not available

## Summary
- 1195 nodes · 3785 edges · 51 communities (25 shown, 26 thin omitted)
- Extraction: 97% EXTRACTED · 3% INFERRED · 0% AMBIGUOUS · INFERRED: 128 edges (avg confidence: 0.81)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `96a3e948`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- Community 0
- Community 1
- Community 2
- Community 3
- Community 4
- Community 5
- Community 6
- Community 7
- Community 8
- Community 9
- Community 10
- Community 11
- Community 12
- Community 13
- Community 14
- Community 15
- Community 16
- Community 17
- Community 18
- Community 19
- Community 20
- Community 22
- Community 23
- Community 24
- Community 25
- Community 26
- Community 27
- Community 28
- Community 29
- Community 30
- Community 31
- Community 32
- Community 33
- Community 34
- Community 36
- Community 37
- Community 38
- Community 39
- Community 40
- Community 41
- Community 42
- Community 43
- Community 45
- Community 47

## God Nodes (most connected - your core abstractions)
1. `Product` - 67 edges
2. `InMemoryStore` - 53 edges
3. `PriceTier` - 42 edges
4. `Customer` - 39 edges
5. `ProductRepository` - 36 edges
6. `SaleInvoice` - 31 edges
7. `Cost` - 31 edges
8. `Supplier` - 28 edges
9. `SaleViewModel` - 26 edges
10. `UnitDef` - 25 edges

## Surprising Connections (you probably didn't know these)
- `AppHeader()` --calls--> `Image`  [INFERRED]
  app/src/main/java/com/example/hitasshop/ui/components/HitasComponents.kt → app/src/main/java/com/example/hitasshop/domain/assistant/ChatAgent.kt
- `InvoiceScreen()` --calls--> `InvoicePdfWriter`  [INFERRED]
  app/src/main/java/com/example/hitasshop/feature/invoice/InvoiceScreen.kt → app/src/main/java/com/example/hitasshop/feature/invoice/InvoicePdfWriter.kt
- `ProductEditScreen()` --calls--> `FilterChip()`  [INFERRED]
  app/src/main/java/com/example/hitasshop/feature/catalog/ProductEditScreen.kt → app/src/main/java/com/example/hitasshop/ui/components/HitasComponents.kt
- `SaleScreen()` --calls--> `FilterChip()`  [INFERRED]
  app/src/main/java/com/example/hitasshop/feature/sale/SaleScreen.kt → app/src/main/java/com/example/hitasshop/ui/components/HitasComponents.kt
- `CustomerEditScreen()` --calls--> `FilterChip()`  [INFERRED]
  app/src/main/java/com/example/hitasshop/feature/parties/CustomerEditScreen.kt → app/src/main/java/com/example/hitasshop/ui/components/HitasComponents.kt

## Import Cycles
- None detected.

## Communities (51 total, 26 thin omitted)

### Community 0 - "Community 0"
Cohesion: 0.06
Nodes (19): FirebaseAiModelGateway, AssistantModule, ModelGateway, ImportPlan, ImportRow, ParseResult, PriceListParser, SkippedRow (+11 more)

### Community 1 - "Community 1"
Cohesion: 0.07
Nodes (26): Costing, LineMath, StockState, stockState(), PurchaseDraft, PurchaseDraftLine, PurchaseError, EmptyCart (+18 more)

### Community 2 - "Community 2"
Cohesion: 0.06
Nodes (15): XlsxReader, NameNormalizer, ProductMatcher, MoneyParser, NewProductFromRow, StockAdjustment, StockColumns, StockImportPlanner (+7 more)

### Community 3 - "Community 3"
Cohesion: 0.06
Nodes (27): DashboardScreen(), ColField(), PriceImportScreen(), StockImportScreen(), StoreNavigation(), PartyDetailScreen(), PurchaseScreen(), ProductPickerSheet() (+19 more)

### Community 4 - "Community 4"
Cohesion: 0.06
Nodes (12): bindAuthGateway(), FirebaseModule, AuthGateway, AuthState, Error, Idle, Loading, SignedIn (+4 more)

### Community 6 - "Community 6"
Cohesion: 0.10
Nodes (4): Fixtures, DashboardViewModelTest, PriceImportViewModelTest, PartiesViewModelTest

### Community 7 - "Community 7"
Cohesion: 0.09
Nodes (9): Quantities, Report, Summary, ProductListViewModel, ProductRow, DashboardViewModel, PartiesViewModel, QuantitiesTest (+1 more)

### Community 8 - "Community 8"
Cohesion: 0.11
Nodes (26): Alternative, RuleBasedSuggester, MatchKey, NAME, SUPPLIER_CODE, PriceChange, PriceImportPlanner, PricePreview (+18 more)

### Community 9 - "Community 9"
Cohesion: 0.08
Nodes (4): LoginScreen(), MainActivity, SplashScreen(), HitasShopTheme()

### Community 10 - "Community 10"
Cohesion: 0.15
Nodes (13): SaleError, DebtWithoutCustomer, EmptyCart, InsufficientStock, InvalidPrice, NoPrice, PaidExceedsTotal, UnknownProduct (+5 more)

### Community 11 - "Community 11"
Cohesion: 0.09
Nodes (5): ImageEncoder, ImageScale, ImageScaleTest, XlsxFixture, XlsxReaderTest

### Community 12 - "Community 12"
Cohesion: 0.10
Nodes (7): ProductEditScreen(), tierLabel(), ProductEditViewModel, SaveResult, Invalid, Saved, ProductEditViewModelTest

### Community 13 - "Community 13"
Cohesion: 0.09
Nodes (8): AssistantTools, ParamType, INTEGER, STRING, ToolCall, ToolParam, ToolSpec, Calls

### Community 14 - "Community 14"
Cohesion: 0.12
Nodes (3): InMemoryStore, Customer, InMemoryStoreTest

### Community 15 - "Community 15"
Cohesion: 0.16
Nodes (7): PrefsQuotaStore, DailyQuota, QuotaRecord, QuotaStore, DailyQuotaTest, MutableClock, FakeQuotaStore

### Community 16 - "Community 16"
Cohesion: 0.14
Nodes (13): FirebaseAiModelGatewayTest, AssistantPrompt, ModelMessage, ModelPart, FunctionCall, FunctionResponse, Image, Text (+5 more)

### Community 17 - "Community 17"
Cohesion: 0.15
Nodes (7): formatLineQty(), formatQtyRaw(), SaleScreen(), tierShort(), SaleViewModel, DraftEntry, InvoiceNumberTest

### Community 19 - "Community 19"
Cohesion: 0.13
Nodes (8): ChatAgent, AssistantUiState, AssistantViewModel, ChatItem, Assistant, User, SourceCard, SourceCardMapperTest

### Community 20 - "Community 20"
Cohesion: 0.13
Nodes (4): ProductListScreen(), PartiesScreen(), SegmentTab(), HitasColors

### Community 22 - "Community 22"
Cohesion: 0.19
Nodes (6): FirestoreCustomerRepository, FirestorePurchaseRepository, FirestoreSaleRepository, FirestoreSupplierRepository, DataModule, SaleRepository

### Community 23 - "Community 23"
Cohesion: 0.20
Nodes (8): FirestorePaymentRepository, Payment, LedgerResult, ExceedsBalance, NonPositive, Ok, PaymentRepository, PartyDetailViewModel

### Community 24 - "Community 24"
Cohesion: 0.19
Nodes (8): SaleInvoice, SaleLine, UnitDef, ProductEditState, InvoicePdfWriter, InvoiceUiState, InvoiceText, InvoiceTextTest

### Community 25 - "Community 25"
Cohesion: 0.20
Nodes (9): InvoiceNumber, SaleBuilder, SaleDraft, SaleDraftLine, SaleOutcome, Ok, SaleWarning, SaleUiLine (+1 more)

### Community 26 - "Community 26"
Cohesion: 0.31
Nodes (7): SourceRef, PartyRef, ProductRef, SummaryRef, ToolExecutor, ToolResult, AgentAnswer

### Community 30 - "Community 30"
Cohesion: 0.24
Nodes (3): observeSnapshots(), PurchaseInvoice, Ok

## Knowledge Gaps
- **28 isolated node(s):** `EmptyCart`, `PaidExceedsTotal`, `DebtWithoutCustomer`, `EmptyCart`, `PaidExceedsTotal` (+23 more)
  These have ≤1 connection - possible missing edges. (Counts symbols only; 159 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **26 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Product` connect `Community 8` to `Community 0`, `Community 1`, `Community 2`, `Community 3`, `Community 5`, `Community 7`, `Community 10`, `Community 12`, `Community 14`, `Community 17`, `Community 18`, `Community 19`, `Community 24`, `Community 25`, `Community 26`, `Community 28`, `Community 30`, `Community 36`, `Community 41`, `Community 42`?**
  _High betweenness centrality (0.154) - this node is a cross-community bridge._
- **What connects `EmptyCart`, `PaidExceedsTotal`, `DebtWithoutCustomer` to the rest of the system?**
  _28 weakly-connected nodes found - possible missing edges._
- **Should `Community 0` be split into smaller, more focused modules?**
  _Cohesion score 0.06237424547283702 - nodes in this community are weakly interconnected._
- **Why does `InMemoryStore` connect `Community 14` to `Community 0`, `Community 1`, `Community 32`, `Community 33`, `Community 37`, `Community 6`, `Community 39`, `Community 41`, `Community 12`, `Community 19`, `Community 21`, `Community 22`, `Community 23`, `Community 25`, `Community 27`, `Community 30`?**
  _High betweenness centrality (0.100) - this node is a cross-community bridge._
- **Should `Community 1` be split into smaller, more focused modules?**
  _Cohesion score 0.0673076923076923 - nodes in this community are weakly interconnected._
- **Why does `PriceTier` connect `Community 8` to `Community 34`, `Community 5`, `Community 6`, `Community 10`, `Community 12`, `Community 13`, `Community 14`, `Community 16`, `Community 17`, `Community 21`, `Community 24`, `Community 25`?**
  _High betweenness centrality (0.058) - this node is a cross-community bridge._
- **Should `Community 2` be split into smaller, more focused modules?**
  _Cohesion score 0.05555555555555555 - nodes in this community are weakly interconnected._