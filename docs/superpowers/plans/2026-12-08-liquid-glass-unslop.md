# Liquid Glass Unslop Plan & Extension Log

## Extension Log
- Bước 1: Chọn `dev.chrisbanes.haze:haze:1.5.2` (thay vì 2.2.0 vì 2.2.0 yêu cầu `compileSdk 37` + AGP 9.1.0, không tương thích `compileSdk 35` / AGP 8.7.3 của repo).
- Bước 1: Tạo `GlassTokens` (`ui/theme/GlassTokens.kt`), `GlassSurface` (`ui/components/GlassSurface.kt`), hàm thuần `shouldUseGlassBlur` + `GlassDecisionTest` (`app/src/test/.../GlassDecisionTest.kt`).
