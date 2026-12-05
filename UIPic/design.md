# HitasShop — Design System

> Bảng màu và nguyên tắc thiết kế đã duyệt cho app Android (Jetpack Compose).
> Tham khảo mockup: https://claude.ai/artifact/4nVqibbtzGA1Rspt1Fjz4k

## Tổng quan

- **Chủ đề:** App quản lý bán hàng cho tiệm điện nước gia đình — dùng nhanh, đứng quầy, tay có thể không hoàn toàn sạch.
- **Bảng màu:** Trắng / Đen / Đỏ, tỉ lệ **60 / 30 / 10**.
- **Font:** Be Vietnam Pro (một họ chữ duy nhất).

## Bảng màu

| Token | Mã màu | Vai trò | Tỉ lệ |
|---|---|---|---|
| `color.background` | `#FFFFFF` | Nền toàn màn hình, nền thẻ | 60% |
| `color.ink` | `#171717` | Tiêu đề, text chính, icon tab đang chọn, viền nút phụ | 30% |
| `color.ink-muted` | `#6B6B6B` | Caption, ghi chú, label phụ | — |
| `color.icon-inactive` | `#9E9E9E` | Icon tab chưa chọn | — |
| `color.border` | `#DCDCDC` | Viền thẻ, input | — |
| `color.surface-subtle` | `#E8E8E8` | Nền chip/thanh chia nhỏ | — |
| `color.surface-muted` | `#F2F2F2` | Nền nút phụ (−/+, nút phụ trong form) | — |
| `color.border-dashed` | `#BDBDBD` | Viền nét đứt ("+ Thêm hàng") | — |
| **`color.accent` (đỏ)** | **`#C0272D`** | **Nút hành động chính, FAB chatbot, số tiền nợ, cảnh báo giá dưới vốn, % thay đổi nổi bật** | **10%** |
| `color.accent-tint` | `#F4DADA` | Nền thẻ cảnh báo (giá dưới vốn) | — |
| `color.positive` *(ngoài 3 màu chính)* | `#3B7A4A` | Trạng thái đã trả / tăng trưởng dương — màu chức năng riêng | — |

**Vì sao xanh lá là ngoại lệ:** nếu dùng đỏ cho cả "nợ/cảnh báo" lẫn "đã trả/tăng", người bán không phân biệt được hai trạng thái trái ngược nhau chỉ bằng màu. Xanh lá không tính vào tỉ lệ 60/30/10 trang trí vì nó là tín hiệu trạng thái, không phải màu thương hiệu.

## Typography

- **Font:** `Be Vietnam Pro`, nguồn Google Fonts — dấu tiếng Việt rõ, không pha thêm font thứ hai.
- **Weight dùng:** 400 (thường), 500 (nhấn nhẹ), 600 (semibold — số liệu, tiêu đề thẻ), 700 (tiêu đề màn hình).
- **Số liệu (tiền, số lượng):** luôn dùng `font-variant-numeric: tabular-nums` và căn phải, để các cột số thẳng hàng, dễ quét mắt.

| Vai trò | Size | Weight |
|---|---|---|
| Tiêu đề màn hình (`<h1>`) | 19–22px | 700 |
| Số liệu lớn (doanh thu, tổng tiền) | 22–34px | 700 |
| Tên hàng / dòng chính trong thẻ | 14–15px | 600 |
| Body / label phụ | 12–13px | 400 |
| Caption, ghi chú | 11–12px | 400 |

## Layout & Component

- **Bo góc:** 12–14px cho thẻ và input; 999px (pill) cho nút tròn và thanh điều hướng nổi.
- **Thẻ (`card`):** nền trắng, viền 1px `color.border`, không đổ bóng nặng.
- **Thanh điều hướng:** pill nổi (floating), nền trắng, đổ bóng mềm `0 10px 30px rgba(23,23,23,0.12)`, không dính sát cạnh màn hình.
- **Nút tròn trợ lý ảo (FAB chatbot):** duy nhất nơi có quầng sáng (glow) màu đỏ nhạt phía sau — đây là điểm nhấn tương tác đặc biệt, không lặp lại hiệu ứng này ở chỗ khác.
- **Vùng chạm:** tối thiểu 44×44px; hàng danh sách ≥56px; nút hành động chính cao ~56px (padding 15px).
- **Trạng thái cảnh báo/lỗi:** luôn có icon hoặc chữ kèm màu (ví dụ "⚠ sắp hết", "chưa duyệt") — không dùng màu làm tín hiệu duy nhất.

## Nguyên tắc chung

1. Đỏ chỉ xuất hiện ở nơi **cần hành động hoặc cần chú ý** — không dùng để trang trí hay tô nền lớn.
2. Một đỏ duy nhất cho mọi loại "cần chú ý" (nút chính, nợ, cảnh báo) để người dùng quét mắt là nhận ra ngay.
3. Không gradient trang trí, không bóng đổ nặng kiểu thẻ SaaS mặc định.
4. Giao diện giữ "im lặng" — chữ và số liệu là trọng tâm, không có chi tiết thừa cạnh tranh với nội dung.
5. Một họ chữ duy nhất trong toàn app.

## Áp dụng cho Compose

Khi chuyển sang code, tạo tương ứng:
- `ui/theme/Color.kt` — các token màu ở bảng trên.
- `ui/theme/Type.kt` — `FontFamily` cho Be Vietnam Pro (tải về `res/font/`), áp `Typography` của Material 3 theo bảng size/weight trên.
- `ui/theme/Shape.kt` — bo góc 12–14dp cho `Shapes.medium`, 999dp (`CircleShape`) cho nút tròn/pill nav.
