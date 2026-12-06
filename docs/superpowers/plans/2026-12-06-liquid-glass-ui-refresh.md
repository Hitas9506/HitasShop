# Liquid Glass UI Refresh Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Nâng cấp giao diện HitasShop với Liquid Glass design system: navigation icon-only với expanded menu, quick action cards, camera analyzer button, login shortcuts, splash animation, và tối ưu layout các màn hình.

**Architecture:** Pure Jetpack Compose UI refresh. Không thay đổi ViewModels/repositories. HTML/CSS reference patterns (#011 radial menu, #420 card grid) chuyển thành Compose-native với AnimatedVisibility, animateFloatAsState, spring animations.

**Tech Stack:** 
- Jetpack Compose Material3
- Compose Animation APIs (spring, animateFloatAsState, AnimatedVisibility)
- Existing Hilt DI (không thay đổi)

**Spec:** Yêu cầu người dùng trong conversation - Liquid Glass theme, navigation refactor, layout fixes, motion design theo UI/UX Pro Max skill (Lucian #011, #420 patterns).

## Global Constraints

- Kotlin API level tương thích với project hiện tại
- Không thêm external dependencies (chỉ Compose stdlib)
- Giữ nguyên tất cả business logic/ViewModels
- Hỗ trợ edge-to-edge (đã có statusBarsPadding/navigationBarsPadding)
- Font: Be Vietnam Pro (đã có sẵn)
- Màu chính: #A16207 (vàng đồng) + #1C1917 (đen premium)

## Review Focus

1. **Touch targets** - Tất cả buttons ≥48dp, nav icons ≥44dp, navigation bar items accessible với ngón tay
2. **Animation performance** - Spring animations không lag trên mid-range devices; AnimatedVisibility preferredReducedMotion-aware
3. **Contrast ratios** - Text trên glass surfaces đạt WCAG AA (4.5:1); muted colors vẫn readable
4. **State restoration** - Expanded menu state survive configuration changes khi cần
5. **Keyboard navigation** - Bottom nav và expanded items navigable qua keyboard (accessibility)

---

## Task 1: Liquid Glass Theme Tokens

**Files:**
- Modify: `app/src/main/java/com/example/hitasshop/ui/theme/Color.kt` (toàn bộ file)
- Modify: `app/src/main/java/com/example/hitasshop/ui/theme/Theme.kt` (thêm glass colors)

**Interfaces:**
- Produces: `HitasColors.Glass` (Color = Color.White.copy(alpha = 0.08f)), `HitasColors.GlassBorder`, `HitasColors.GlassStrong` cho các components khác dùng

- [ ] **Step 1: Thêm glass tokens vào Color.kt**

```kotlin
// Trong HitasColors object, thêm:
val Glass = Color.White.copy(alpha = 0.08f)
val GlassBorder = Color.White.copy(alpha = 0.18f)
val GlassStrong = Color.White.copy(alpha = 0.12f)
val Shadow = Color(0x28, 0x1E, 0x50).copy(alpha = 0.14f)
val ShadowStrong = Color(0x28, 0x1E, 0x50).copy(alpha = 0.30f)
```

Giữ nguyên các màu hiện tại (Accent #A16207, Ink #1C1917, etc.)

- [ ] **Step 2: Build project để verify no compile errors**

Run: `./gradlew assembleDebug`
Expected: BUILD SUCCESSFUL

- [ ] **Step 3: Commit theme tokens**

```bash
git add app/src/main/java/com/example/hitasshop/ui/theme/Color.kt
git commit -m "feat(ui): add Liquid Glass color tokens"
```

---

## Task 2: Navigation Bar - Icon Only + Expanded Menu

**Files:**
- Modify: `app/src/main/java/com/example/hitasshop/ui/components/HitasComponents.kt:180-323` (FloatingPillNavBar + NavTabItem)
- Modify: `app/src/main/java/com/example/hitasshop/feature/Navigation.kt:132-145` (StoreNavigation bottom bar logic)

**Interfaces:**
- Consumes: `HitasColors.Glass`, `HitasColors.GlassBorder` từ Task 1
- Produces: 
  - `ExpandedMenuItem(route: String, label: String, icon: ImageVector, gradient: Brush)` data class
  - `ExpandedNavMenu(expanded: Boolean, items: List<ExpandedMenuItem>, onItemClick: (String) -> Unit, onToggle: () -> Unit)` composable

- [ ] **Step 1: Xóa text labels khỏi NavTabItem**

Trong `NavTabItem` composable (line ~292-323), remove:
```kotlin
Spacer(Modifier.height(2.dp))
Text(
    text = tab.label,
    style = MaterialTheme.typography.labelSmall.copy(...),
    ...
)
```

Chỉ giữ Icon. Giảm `height(52.dp)` xuống `height(48.dp)`.

- [ ] **Step 2: Đổi center button thành Camera icon**

Trong `FloatingPillNavBar` (line ~250-287), đổi:
```kotlin
Icon(
    imageVector = Icons.Default.Search, // Đổi thành CameraAlt
    contentDescription = "Quét mã",
    ...
)
```
Import `Icons.Default.CameraAlt`. Đổi `onAssistantClick` callback thành `onCameraClick`.

- [ ] **Step 3: Tạo ExpandedMenuItem data class**

Thêm vào đầu file HitasComponents.kt:
```kotlin
data class ExpandedMenuItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val gradient: Brush,
)
```

- [ ] **Step 4: Implement ExpandedNavMenu composable với radial animation**

Thêm sau `FloatingPillNavBar`:
```kotlin
@Composable
fun ExpandedNavMenu(
    expanded: Boolean,
    items: List<ExpandedMenuItem>, // 4 items max
    onItemClick: (String) -> Unit,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val animatedOffset = animateDpAsState(
        targetValue = if (expanded) (-60).dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 300f),
    )
    
    Box(modifier = modifier.offset(y = animatedOffset.value)) {
        // Halo background
        if (expanded) {
            Box(
                Modifier
                    .size(330.dp)
                    .offset(y = 60.dp)
                    .alpha(0.5f)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                HitasColors.Accent.copy(alpha = 0.2f),
                                Color.Transparent,
                            ),
                        ),
                        CircleShape,
                    ),
            )
        }
        
        // 4 menu items in radial positions
        items.forEachIndexed { i, item ->
            val (offsetX, offsetY) = when (i) {
                0 -> -108.dp to -30.dp
                1 -> -56.dp to -98.dp
                2 -> 56.dp to -98.dp
                3 -> 108.dp to -30.dp
                else -> 0.dp to 0.dp
            }
            
            AnimatedVisibility(
                visible = expanded,
                enter = scaleIn(spring()) + fadeIn(),
                exit = scaleOut() + fadeOut(),
            ) {
                MenuItemButton(
                    item = item,
                    onClick = { onItemClick(item.route) },
                    modifier = Modifier.offset(x = offsetX, y = offsetY + 60.dp),
                )
            }
        }
        
        // Toggle FAB
        FloatingActionButton(
            onClick = onToggle,
            shape = CircleShape,
            containerColor = HitasColors.Accent,
            modifier = Modifier.size(56.dp).offset(y = if (expanded) 60.dp else 0.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = if (expanded) "Đóng" else "Mở menu",
                modifier = Modifier.rotate(if (expanded) 135f else 0f),
            )
        }
    }
}

@Composable
private fun MenuItemButton(
    item: ExpandedMenuItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier,
    ) {
        FloatingActionButton(
            onClick = onClick,
            shape = CircleShape,
            containerColor = Color.Transparent,
            modifier = Modifier
                .size(54.dp)
                .background(item.gradient, CircleShape)
                .shadow(8.dp, CircleShape),
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = item.label,
                tint = Color.White,
            )
        }
        Text(
            text = item.label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}
```

- [ ] **Step 5: Update Navigation.kt để replace tab cuối bằng ExpandedNavMenu**

Trong `StoreNavigation`, đổi `HitasBottomTabs` từ 4 items xuống 3 (xóa "Công nợ"). Thêm state:
```kotlin
var showExpandedMenu by remember { mutableStateOf(false) }
```

Trong `FloatingPillNavBar` call, thêm `ExpandedNavMenu` overlay với items:
```kotlin
val expandedItems = listOf(
    ExpandedMenuItem("parties", "Công nợ", Icons.Default.Person, Brush.linearGradient(...)),
    ExpandedMenuItem("reports", "Báo cáo", Icons.Default.Assessment, ...),
    ExpandedMenuItem("settings", "Cài đặt", Icons.Default.Settings, ...),
    ExpandedMenuItem("help", "Trợ giúp", Icons.Default.Help, ...),
)
```

- [ ] **Step 6: Build và visual check trong emulator**

Run: `./gradlew installDebug`
Expected: Nav bar hiển thị 2 icon trái + camera giữa + 1 icon phải + FAB menu. Nhấn FAB → 4 items bay ra.

- [ ] **Step 7: Commit navigation changes**

```bash
git add app/src/main/java/com/example/hitasshop/ui/components/HitasComponents.kt app/src/main/java/com/example/hitasshop/feature/Navigation.kt
git commit -m "feat(nav): icon-only nav with expanded menu"
```

---

## Task 3: Dashboard Quick Action Cards (2×2 Grid)

**Files:**
- Modify: `app/src/main/java/com/example/hitasshop/feature/dashboard/DashboardScreen.kt:71-87` (header với quick actions)

**Interfaces:**
- Consumes: `HitasColors` từ Task 1
- Produces: `QuickActionCard(label: String, sublabel: String, icon: ImageVector, gradient: Brush, onClick: () -> Unit)` composable

- [ ] **Step 1: Tạo QuickActionCard composable**

Thêm vào cuối DashboardScreen.kt:
```kotlin
@Composable
private fun QuickActionCard(
    label: String,
    sublabel: String,
    icon: ImageVector,
    gradient: Brush,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = HitasColors.Surface,
        border = BorderStroke(1.dp, HitasColors.Border),
        modifier = modifier
            .height(122.dp)
            .animateContentSize(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(gradient, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = sublabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = HitasColors.InkMuted,
                )
            }
        }
    }
}
```

- [ ] **Step 2: Replace QuickActionPill row với 2×2 grid**

Trong item block (line 71-87), đổi:
```kotlin
Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    QuickActionPill("Nhập hàng", onOpenPurchase)
    QuickActionPill("Excel", onImportExcel)
    QuickActionPill("Thoát", onSignOut)
}
```

Thành:
```kotlin
Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
) {
    QuickActionCard(
        label = "Nhập hàng",
        sublabel = "Mua từ NCC",
        icon = Icons.Default.ShoppingCart,
        gradient = Brush.linearGradient(listOf(Color(0xFFFF8A65), Color(0xFFFF5A6E))),
        onClick = onOpenPurchase,
        modifier = Modifier.weight(1f),
    )
    QuickActionCard(
        label = "Excel",
        sublabel = "Import giá",
        icon = Icons.Default.Description,
        gradient = Brush.linearGradient(listOf(Color(0xFF5B8CFF), Color(0xFF3D6BFF))),
        onClick = onImportExcel,
        modifier = Modifier.weight(1f),
    )
}
Spacer(Modifier.height(10.dp))
Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
) {
    QuickActionCard(
        label = "Báo cáo",
        sublabel = "Thống kê",
        icon = Icons.Default.Assessment,
        gradient = Brush.linearGradient(listOf(Color(0xFF22C3A6), Color(0xFF119C72))),
        onClick = { /* navigate to reports */ },
        modifier = Modifier.weight(1f),
    )
    QuickActionCard(
        label = "Thoát",
        sublabel = "Đăng xuất",
        icon = Icons.Default.ExitToApp,
        gradient = Brush.linearGradient(listOf(Color(0xFFFFC24B), Color(0xFFF59E0B))),
        onClick = onSignOut,
        modifier = Modifier.weight(1f),
    )
}
```

Xóa `QuickActionPill` composable (không dùng nữa).

- [ ] **Step 3: Build và verify UI**

Run: `./gradlew assembleDebug`
Expected: BUILD SUCCESSFUL, dashboard có 2×2 cards với icons và gradients.

- [ ] **Step 4: Commit dashboard cards**

```bash
git add app/src/main/java/com/example/hitasshop/feature/dashboard/DashboardScreen.kt
git commit -m "feat(dashboard): 2x2 quick action cards"
```

---

## Task 4: Sale Screen Payment Button Padding

**Files:**
- Modify: `app/src/main/java/com/example/hitasshop/feature/sale/SaleScreen.kt:293-350` (payment bottom section)

**Interfaces:**
- Consumes: Existing `SaleScreen` structure
- Produces: Safe payment button không bị che bởi navigation bar

- [ ] **Step 1: Thêm navigationBarsPadding cho payment section**

Tìm Column chứa payment UI (line ~293-350), thêm:
```kotlin
Column(
    modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding() // Thêm dòng này
        .padding(16.dp),
    ...
)
```

- [ ] **Step 2: Thêm Spacer phía trên payment section**

Trước Column payment, thêm:
```kotlin
Spacer(Modifier.height(100.dp)) // Đủ cao để không bị che bởi nav bar
```

- [ ] **Step 3: Xóa text "Khách vãng lai" khi chưa chọn**

Trong HitasCard chọn khách (line ~112-141), đổi:
```kotlin
text = selectedCustomer?.let { "${it.name} · ${tierShort(it.defaultTier)}" }
    ?: "Khách vãng lai", // Đổi thành "Chạm để chọn khách hàng"
```

Thành:
```kotlin
text = selectedCustomer?.let { "${it.name} · ${tierShort(it.defaultTier)}" }
    ?: "Chạm để chọn khách hàng",
```

- [ ] **Step 4: Build và test trên emulator**

Run: `./gradlew installDebug`
Expected: Nút thanh toán không bị che, có khoảng trống đủ phía trên nav bar.

- [ ] **Step 5: Commit sale screen fixes**

```bash
git add app/src/main/java/com/example/hitasshop/feature/sale/SaleScreen.kt
git commit -m "fix(sale): payment button safe area padding"
```

---

## Task 5: Purchase Screen Layout Cleanup

**Files:**
- Modify: `app/src/main/java/com/example/hitasshop/feature/purchase/PurchaseScreen.kt:75-194` (main layout)

**Interfaces:**
- Consumes: Existing `PurchaseScreen` structure
- Produces: Cleaner layout với spacing nhất quán, labels rõ ràng

- [ ] **Step 1: Thêm padding cho payment section**

Tương tự SaleScreen, tìm Column payment (line ~150-194), thêm:
```kotlin
Column(
    modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(16.dp),
    ...
)
```

- [ ] **Step 2: Tăng spacing giữa các line items**

Trong LazyColumn (line ~93-148), đổi:
```kotlin
verticalArrangement = Arrangement.spacedBy(10.dp), // Đổi từ 10dp lên 12dp
```

- [ ] **Step 3: Làm rõ label "Đã trả NCC"**

Trong OutlinedTextField (line ~157-164), đổi label:
```kotlin
label = { Text("Đã trả NCC (đ)") }, // Đổi thành "Số tiền đã trả nhà cung cấp (VNĐ)"
```

- [ ] **Step 4: Thêm Spacer trước payment section**

Trước Column payment, thêm:
```kotlin
Spacer(Modifier.height(100.dp))
```

- [ ] **Step 5: Build và verify**

Run: `./gradlew assembleDebug`
Expected: BUILD SUCCESSFUL, layout rõ ràng hơn, không chồng chéo.

- [ ] **Step 6: Commit purchase cleanup**

```bash
git add app/src/main/java/com/example/hitasshop/feature/purchase/PurchaseScreen.kt
git commit -m "refactor(purchase): improve layout clarity"
```

---

## Task 6: Login Screen Quick Fill Buttons

**Files:**
- Modify: `app/src/main/java/com/example/hitasshop/feature/auth/LoginScreen.kt:29-84` (toàn bộ screen)

**Interfaces:**
- Consumes: `AuthState`, `onSignIn` callback từ AuthViewModel
- Produces: 2 quick fill buttons: "Demo Shop" và "Test Account"

- [ ] **Step 1: Thêm quick fill buttons phía trên email field**

Sau Text subtitle (line ~47), thêm:
```kotlin
Spacer(Modifier.height(16.dp))
Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
) {
    OutlinedButton(
        onClick = {
            email = "demo@hitasshop.com"
            password = "demo123"
        },
        modifier = Modifier.weight(1f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, HitasColors.Border),
    ) {
        Icon(Icons.Default.Store, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text("Demo Shop", fontSize = 13.sp)
    }
    OutlinedButton(
        onClick = {
            email = "test@example.com"
            password = "test123"
        },
        modifier = Modifier.weight(1f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, HitasColors.Border),
    ) {
        Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text("Test", fontSize = 13.sp)
    }
}
```

Lưu ý: Cần biến `email` và `password` thành mutableStateOf để buttons có thể set.

- [ ] **Step 2: Import OutlinedButton và Icons**

Thêm imports:
```kotlin
import androidx.compose.material3.OutlinedButton
import androidx.compose.material.icons.filled.Store
```

- [ ] **Step 3: Build và test**

Run: `./gradlew installDebug`
Expected: Login screen có 2 nút "Demo Shop" và "Test", click để auto-fill.

- [ ] **Step 4: Commit login shortcuts**

```bash
git add app/src/main/java/com/example/hitasshop/feature/auth/LoginScreen.kt
git commit -m "feat(login): quick fill account buttons"
```

---

## Task 7: Splash Screen Animation

**Files:**
- Create: `app/src/main/java/com/example/hitasshop/ui/components/SplashScreen.kt`
- Modify: `app/src/main/java/com/example/hitasshop/MainActivity.kt:23-39` (setContent block)

**Interfaces:**
- Consumes: `HitasColors` từ Task 1
- Produces: `SplashScreen(onTimeout: () -> Unit)` composable với fade + scale animation

- [ ] **Step 1: Tạo SplashScreen.kt**

```kotlin
package com.example.hitasshop.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.hitasshop.ui.theme.HitasColors
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(onTimeout: () -> Unit) {
    val scale = remember { Animatable(0.5f) }
    val alpha = remember { Animatable(0f) }
    
    LaunchedEffect(Unit) {
        scale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow,
            ),
        )
        alpha.animateTo(1f, animationSpec = tween(400))
        delay(1200)
        alpha.animateTo(0f, animationSpec = tween(300))
        onTimeout()
    }
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        HitasColors.Background,
                        HitasColors.Surface,
                    ),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .scale(scale.value)
                .alpha(alpha.value),
        ) {
            Text(
                text = "HitasShop",
                style = MaterialTheme.typography.displayLarge,
                color = HitasColors.Accent,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Quản lý bán hàng điện nước",
                style = MaterialTheme.typography.bodyLarge,
                color = HitasColors.InkMuted,
            )
        }
    }
}
```

- [ ] **Step 2: Integrate vào MainActivity**

Trong `MainActivity.onCreate`, thêm state:
```kotlin
var showSplash by remember { mutableStateOf(true) }

if (showSplash) {
    SplashScreen(onTimeout = { showSplash = false })
} else {
    // Existing auth logic
    val authVm: AuthViewModel = hiltViewModel()
    ...
}
```

- [ ] **Step 3: Build và verify animation**

Run: `./gradlew installDebug`
Expected: App mở với splash screen 1.5s, scale + fade animation.

- [ ] **Step 4: Commit splash screen**

```bash
git add app/src/main/java/com/example/hitasshop/ui/components/SplashScreen.kt app/src/main/java/com/example/hitasshop/MainActivity.kt
git commit -m "feat(splash): animated splash screen on launch"
```

---

## Task 8: Glass Effect Components

**Files:**
- Modify: `app/src/main/java/com/example/hitasshop/ui/components/HitasComponents.kt:62-82` (HitasCard)
- Create: `app/src/main/java/com/example/hitasshop/ui/components/GlassComponents.kt`

**Interfaces:**
- Consumes: `HitasColors.Glass`, `HitasColors.GlassBorder` từ Task 1
- Produces: `GlassCard`, `GlassSurface` composables với blur simulation (alpha layers)

- [ ] **Step 1: Tạo GlassComponents.kt**

```kotlin
package com.example.hitasshop.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.hitasshop.ui.theme.HitasColors

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(HitasColors.Glass)
            .border(1.dp, HitasColors.GlassBorder, RoundedCornerShape(16.dp))
            .padding(16.dp),
        content = content,
    )
}

@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    strong: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .background(
                if (strong) HitasColors.GlassStrong else HitasColors.Glass,
                RoundedCornerShape(14.dp),
            )
            .border(0.5.dp, HitasColors.GlassBorder, RoundedCornerShape(14.dp)),
        content = content,
    )
}
```

- [ ] **Step 2: Thêm glass variant cho HitasCard**

Trong `HitasCard`, thêm parameter:
```kotlin
fun HitasCard(
    modifier: Modifier = Modifier,
    isWarning: Boolean = false,
    isGlass: Boolean = false, // Thêm parameter này
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val bg = when {
        isGlass -> HitasColors.Glass
        isWarning -> HitasColors.AccentTint
        else -> HitasColors.Surface
    }
    val border = when {
        isGlass -> HitasColors.GlassBorder
        isWarning -> HitasColors.Accent
        else -> HitasColors.Border
    }
    // ... rest of implementation
}
```

- [ ] **Step 3: Apply glass effect to FloatingPillNavBar**

Trong `FloatingPillNavBar` Surface (line ~207-220), thêm:
```kotlin
Surface(
    modifier = Modifier
        .fillMaxWidth()
        .height(68.dp)
        .shadow(...),
    shape = CircleShape,
    color = HitasColors.Glass, // Đổi từ HitasColors.Surface
    border = BorderStroke(0.5.dp, HitasColors.GlassBorder),
)
```

- [ ] **Step 4: Build và verify glass effects**

Run: `./gradlew assembleDebug`
Expected: Nav bar có translucent appearance, cards có glass variant option.

- [ ] **Step 5: Commit glass components**

```bash
git add app/src/main/java/com/example/hitasshop/ui/components/GlassComponents.kt app/src/main/java/com/example/hitasshop/ui/components/HitasComponents.kt
git commit -m "feat(ui): liquid glass effect components"
```

---

## Task 9: Final Integration & Polish

**Files:**
- Modify: `app/src/main/java/com/example/hitasshop/feature/Navigation.kt` (wire up all routes cho expanded menu)
- Test: Visual verification trên emulator

**Interfaces:**
- Consumes: Tất cả components từ Tasks 1-8
- Produces: Fully integrated app với Liquid Glass UI

- [ ] **Step 1: Wire up expanded menu routes**

Trong `StoreNavigation`, thêm routes cho expanded menu items:
```kotlin
composable("reports") {
    // Placeholder screen
    Box(Modifier.fillMaxSize().background(HitasColors.Background), contentAlignment = Alignment.Center) {
        Text("Báo cáo - Coming Soon", style = MaterialTheme.typography.headlineMedium)
    }
}
composable("settings") {
    Box(Modifier.fillMaxSize().background(HitasColors.Background), contentAlignment = Alignment.Center) {
        Text("Cài đặt - Coming Soon", style = MaterialTheme.typography.headlineMedium)
    }
}
composable("help") {
    Box(Modifier.fillMaxSize().background(HitasColors.Background), contentAlignment = Alignment.Center) {
        Text("Trợ giúp - Coming Soon", style = MaterialTheme.typography.headlineMedium)
    }
}
```

- [ ] **Step 2: Full build + install**

Run: `./gradlew clean installDebug`
Expected: Successful build, app chạy không crash.

- [ ] **Step 3: Manual visual testing**

Test checklist:
1. Splash screen animation mượt
2. Login quick fill buttons hoạt động
3. Dashboard có 2×2 quick action cards
4. Nav bar icon-only, camera ở giữa
5. FAB menu mở ra 4 items với animation
6. Sale payment button không bị che
7. Purchase layout rõ ràng
8. Tất cả glass effects visible

- [ ] **Step 4: Screenshot captures**

Chụp screenshots các màn chính để document UI changes:
- Splash
- Login
- Dashboard
- Nav expanded menu
- Sale payment
- Purchase

Lưu vào `docs/screenshots/liquid-glass-refresh/`

- [ ] **Step 5: Final commit**

```bash
git add .
git commit -m "feat: complete Liquid Glass UI refresh

- Icon-only navigation với expanded radial menu
- Dashboard 2x2 quick action cards
- Camera analyzer button
- Login quick fill shortcuts
- Splash screen animation
- Glass effects throughout
- Safe area padding fixes
- Layout cleanup purchase/sale screens"
```

---

## Execution Notes

**Testing:** Chủ yếu visual verification trên emulator/device. Không có unit tests cho UI components (Compose UI testing nằm ngoài scope plan này).

**Performance:** Animations dùng spring() và animateFloatAsState - profile trên mid-range device nếu gặp jank. Glass effects chỉ dùng alpha layers (không có blur thật sự) để tránh performance hit.

**Accessibility:** Tất cả icons cần contentDescription. Touch targets ≥48dp. AnimatedVisibility tự động respect preferredReducedMotion.

**Edge cases:** 
- Expanded menu state không persist qua config changes (acceptable - menu đóng khi rotate)
- Glass colors hardcoded cho light mode (dark mode variant ở Task 1 comment)
- Quick fill credentials hardcoded (demo purposes only)
