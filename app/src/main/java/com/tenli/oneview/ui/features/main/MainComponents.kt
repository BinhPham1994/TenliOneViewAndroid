package com.tenli.oneview.ui.features.main

import android.graphics.BlurMaskFilter
import android.graphics.Paint as FrameworkPaint
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.tenli.oneview.R
import com.tenli.oneview.ui.theme.BrandActiveNavDark
import com.tenli.oneview.ui.theme.BrandContainerDark
import com.tenli.oneview.ui.theme.BrandLight
import com.tenli.oneview.ui.theme.BrandLighter
import com.tenli.oneview.ui.theme.BrandPrimary
import com.tenli.oneview.ui.theme.LucideIcons
import com.tenli.oneview.ui.theme.Slate300
import com.tenli.oneview.ui.theme.Slate500
import com.tenli.oneview.ui.theme.Slate600
import com.tenli.oneview.ui.theme.Slate900
import com.tenli.oneview.ui.theme.appColors
import com.tenli.oneview.ui.theme.caption
import com.tenli.oneview.ui.theme.spacing
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.pow
import kotlin.math.roundToInt

// Exact cubic-bezier curve from tenli-oneview MobileLayout.vue & mobile.css:
// transition: transform 0.32s cubic-bezier(0.18, 0.9, 0.3, 1)
private val NavCapsuleGlideEasing = CubicBezierEasing(0.18f, 0.9f, 0.3f, 1f)
private const val NAV_CAPSULE_GLIDE_DURATION_MS = 320
private const val NAV_PILL_SCALE_DURATION_MS = 150
private const val NAV_CONTENT_ANIM_DURATION_MS = 180
private const val NAV_PILL_DRAG_SCALE = 1.05f
private const val NAV_ICON_DRAG_SCALE = 1.12f
private const val NAV_ICON_SELECTED_SCALE = 1.04f
/** Lực cản cao su khi kéo viên nang vượt mép (MobileLayout.vue lines 405-409) */
private const val RUBBER_BAND_EXPONENT = 0.75f

// --- Ẩn / hiện menu bottom theo thao tác cuộn dọc ---
private val DefaultBottomBarMinDepthFromTop = 420.dp
private val DefaultBottomBarHideThreshold = 320.dp
private val DefaultBottomBarShowThreshold = 36.dp
private val BottomBarDirectionJitterThreshold = 20.dp
private const val BOTTOM_BAR_SHOW_DURATION_MS = 260
private const val BOTTOM_BAR_HIDE_DURATION_MS = 220
private const val BOTTOM_BAR_FADE_IN_MS = 180
private const val BOTTOM_BAR_FADE_OUT_MS = 160
private val BottomBarShowEasing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
private val BottomBarHideEasing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

/**
 * Trạng thái tự động ẩn thanh điều hướng dưới khi người dùng cuộn xuống đủ dài:
 * - Chỉ ẩn khi đã rời khỏi đầu trang ít nhất [minDepthFromTopPx] VÀ kéo xuống liên tục đủ [hideThresholdPx]
 *   (tránh ẩn sớm khi mới cuộn nhẹ 1 đoạn hoặc trên trang ngắn).
 * - Hiện lại ngay khi cuộn ngược lên [showThresholdPx] hoặc quay về đầu trang.
 * - Dùng `onPostScroll` nên tự bỏ qua cuộn ngang, pull-to-refresh và danh sách ngắn không cuộn được.
 */
@Stable
class ScrollHideBottomBarState(
    private val minDepthFromTopPx: Float,
    private val hideThresholdPx: Float,
    private val showThresholdPx: Float,
    private val directionJitterPx: Float
) {
    var isVisible by mutableStateOf(true)
        private set

    private var estimatedScrollOffsetPx = 0f
    private var accumulatedDownPx = 0f
    private var accumulatedUpPx = 0f

    fun show(resetDepth: Boolean = false) {
        if (resetDepth) {
            estimatedScrollOffsetPx = 0f
        }
        accumulatedDownPx = 0f
        accumulatedUpPx = 0f
        if (!isVisible) {
            isVisible = true
        }
    }

    val nestedScrollConnection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource
        ): Offset {
            val dy = consumed.y
            if (dy < 0f) {
                // Cuộn nội dung xuống dưới (ngón tay kéo lên)
                val downDelta = -dy
                estimatedScrollOffsetPx += downDelta
                accumulatedDownPx += downDelta
                if (isVisible) {
                    accumulatedUpPx = 0f
                    if (estimatedScrollOffsetPx >= minDepthFromTopPx && accumulatedDownPx >= hideThresholdPx) {
                        isVisible = false
                        accumulatedDownPx = 0f
                    }
                } else if (accumulatedDownPx >= directionJitterPx) {
                    accumulatedUpPx = 0f
                }
            } else if (dy > 0f) {
                // Cuộn nội dung lên trên (ngón tay kéo xuống)
                estimatedScrollOffsetPx = (estimatedScrollOffsetPx - dy).coerceAtLeast(0f)
                accumulatedUpPx += dy
                if (!isVisible) {
                    accumulatedDownPx = 0f
                    if (accumulatedUpPx >= showThresholdPx || estimatedScrollOffsetPx < minDepthFromTopPx * 0.5f) {
                        isVisible = true
                        accumulatedUpPx = 0f
                    }
                } else if (accumulatedUpPx >= directionJitterPx) {
                    accumulatedDownPx = 0f
                }
            }
            return Offset.Zero
        }
    }
}

@Composable
fun rememberScrollHideBottomBarState(
    minDepthFromTop: Dp = DefaultBottomBarMinDepthFromTop,
    hideThreshold: Dp = DefaultBottomBarHideThreshold,
    showThreshold: Dp = DefaultBottomBarShowThreshold
): ScrollHideBottomBarState {
    val density = LocalDensity.current
    val minDepthPx = with(density) { minDepthFromTop.toPx() }
    val hidePx = with(density) { hideThreshold.toPx() }
    val showPx = with(density) { showThreshold.toPx() }
    val jitterPx = with(density) { BottomBarDirectionJitterThreshold.toPx() }
    return remember(minDepthPx, hidePx, showPx, jitterPx) {
        ScrollHideBottomBarState(
            minDepthFromTopPx = minDepthPx,
            hideThresholdPx = hidePx,
            showThresholdPx = showPx,
            directionJitterPx = jitterPx
        )
    }
}

@Composable
fun ScrollHideBottomBarContainer(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = slideInVertically(
            animationSpec = tween(durationMillis = BOTTOM_BAR_SHOW_DURATION_MS, easing = BottomBarShowEasing),
            initialOffsetY = { fullHeight -> fullHeight + (fullHeight / 4) }
        ) + fadeIn(
            animationSpec = tween(durationMillis = BOTTOM_BAR_FADE_IN_MS)
        ),
        exit = slideOutVertically(
            animationSpec = tween(durationMillis = BOTTOM_BAR_HIDE_DURATION_MS, easing = BottomBarHideEasing),
            targetOffsetY = { fullHeight -> fullHeight + (fullHeight / 4) }
        ) + fadeOut(
            animationSpec = tween(durationMillis = BOTTOM_BAR_FADE_OUT_MS)
        )
    ) {
        content()
    }
}

enum class CameraDetailTab {
    LIVE,
    PLAYBACK,
    EVENTS
}

private data class NavItem<T>(val tab: T, @StringRes val labelRes: Int, val icon: ImageVector)

// 5 tab chính: Trang chủ -> Sự kiện -> [Điều hành (nhô cao ở giữa)] -> Trực tiếp -> Cài đặt
private val MainNavItems = listOf(
    NavItem(MainTab.Home, R.string.tab_home, LucideIcons.Home),
    NavItem(MainTab.Event, R.string.tab_event, LucideIcons.Bell),
    NavItem(MainTab.Dashboard, R.string.tab_dashboard, LucideIcons.LayoutDashboard),
    NavItem(MainTab.Monitor, R.string.tab_monitor, LucideIcons.Video),
    NavItem(MainTab.Setting, R.string.tab_setting, LucideIcons.Settings)
)

// Menu bottom riêng cho màn hình chi tiết Camera:
// 1. Trực tiếp (Live) -> 2. Xem lại (Playback VMS) -> 3. Sự kiện (Events theo camera UUID)
private val CameraDetailNavItems = listOf(
    NavItem(CameraDetailTab.LIVE, R.string.tab_monitor, LucideIcons.Video),
    NavItem(CameraDetailTab.PLAYBACK, R.string.tab_playback, LucideIcons.History),
    NavItem(CameraDetailTab.EVENTS, R.string.tab_event, LucideIcons.Bell)
)

// ---------------------------------------------------------------------------------------------
// Bảng màu riêng của hiệu ứng Liquid Glass (đặc thù, không đổi theo token theme chung)
// ---------------------------------------------------------------------------------------------
private val DockGlassDarkTop = Color(0xE818253D)
private val DockGlassDarkMid = Color(0xED0E1729)
private val DockGlassDarkBottom = Color(0xE8132036)
private val DockGlassLightTop = Color(0xEEFFFFFF)
private val DockGlassLightMid = Color(0xE6F8FAFD)
private val DockGlassLightBottom = Color(0xEEFFFFFF)
private val GlassCausticSky = Color(0xFF38BDF8)
private val PillBlueDeep = Color(0xFF1D4ED8)
private val PillLightMid = Color(0xFFF4F8FF)
private val PillLightBottom = Color(0xFFE9F2FF)
private val PillLightBottomDragging = Color(0xFFDDEBFF)
private val PillLightSpecular = Color(0xFFE8F1FF)

// Kích thước hiệu ứng tinh gọn, thanh thoát (px tính trong DrawScope)
private val DockAmbientShadowBlur = 12.dp
private val DockAmbientShadowOffsetY = 4.dp
private val DockContactShadowBlur = 4.dp
private val DockContactShadowOffsetY = 1.5.dp
private val DockAmbientShadowInset = 2.dp
private val DockContactShadowInset = 1.dp
private val DockRimBloomStroke = 3.5.dp
private val DockRimBloomBlur = 3.5.dp
private val DockInnerBevelStroke = 1.1.dp
private val DockInnerBevelInset = 1.6.dp
private val DockSpecularRimStroke = 1.2.dp
private val DockSpecularRimInset = 0.6.dp
private val DockOuterContourStroke = 0.55.dp
private val PillShadowBlur = 5.dp
private val PillShadowBlurDragging = 8.dp
private val PillShadowOffsetY = 1.5.dp
private val PillShadowOffsetYDragging = 2.5.dp
private val PillShadowInset = 1.dp
private val PillRimBloomStroke = 2.dp
private val PillRimBloomBlur = 2.dp
private val PillInnerSpecularStroke = 1.dp
private val PillInnerSpecularInset = 0.5.dp
private val PillOuterContourStroke = 0.65.dp

/**
 * Custom modifier vẽ hiệu ứng "iPhone iOS 26 Liquid Glass" cho thanh Dock chính:
 * - Bóng đổ (Drop Shadow) vẽ tách biệt bên ngoài viên nang (ClipOp.Difference) để không làm đục mặt kính bên trong.
 * - Thân kính lỏng đa lớp: Light Mode thiên về trắng trong trẻo (#F7F8FB -> #FFFFFF) kết hợp vầng lóa viền
 *   quang học (Optical Rim Glare / Specular Rim Bloom) chuẩn iOS Liquid Glass; Dark Mode dùng Deep Obsidian Glass.
 * - Lớp phản chiếu mặt kính cong phía trên (Top Curved Lens Sheen) & khúc xạ đáy (Bottom Bounce).
 * - Viền khúc xạ ánh sáng 3D (Optical Rim Bloom + Diagonal Specular Rim + Inner Bevel + Outer Micro-Contour).
 *
 * Toàn bộ Path/Brush/Paint được tạo trong drawWithCache => chỉ tạo lại khi đổi kích thước hoặc theme.
 */
private fun Modifier.iosLiquidGlassDock(isDark: Boolean): Modifier = this.drawWithCache {
    val cornerRadiusPx = size.height / 2f
    val cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx)

    val capsulePath = Path().apply {
        addRoundRect(
            RoundRect(
                rect = Rect(Offset.Zero, size),
                cornerRadius = cornerRadius
            )
        )
    }

    // 1. Paint bóng đổ ngoài nhẹ nhàng (Ambient + Contact Shadow)
    val ambientDyPx = DockAmbientShadowOffsetY.toPx()
    val ambientShadowColor = if (isDark) {
        Color.Black.copy(alpha = 0.48f)
    } else {
        Slate900.copy(alpha = 0.085f)
    }
    val ambientShadowPaint = FrameworkPaint(FrameworkPaint.ANTI_ALIAS_FLAG).apply {
        color = ambientShadowColor.toArgb()
        maskFilter = BlurMaskFilter(DockAmbientShadowBlur.toPx(), BlurMaskFilter.Blur.NORMAL)
    }

    val contactDyPx = DockContactShadowOffsetY.toPx()
    val contactShadowColor = if (isDark) {
        Color.Black.copy(alpha = 0.30f)
    } else {
        Slate900.copy(alpha = 0.045f)
    }
    val contactShadowPaint = FrameworkPaint(FrameworkPaint.ANTI_ALIAS_FLAG).apply {
        color = contactShadowColor.toArgb()
        maskFilter = BlurMaskFilter(DockContactShadowBlur.toPx(), BlurMaskFilter.Blur.NORMAL)
    }
    val ambientInsetPx = DockAmbientShadowInset.toPx()
    val contactInsetPx = DockContactShadowInset.toPx()

    // 2. Thân kính lỏng (Liquid Glass Body)
    // Light Mode dùng nền trắng kính trong trẻo, không bị ám xám xanh
    val baseGlassBrush = if (isDark) {
        Brush.verticalGradient(
            0.0f to DockGlassDarkTop,
            0.48f to DockGlassDarkMid,
            1.0f to DockGlassDarkBottom
        )
    } else {
        Brush.verticalGradient(
            0.0f to DockGlassLightTop,
            0.52f to DockGlassLightMid,
            1.0f to DockGlassLightBottom
        )
    }

    // Lớp khúc xạ ánh sáng chéo (Diagonal Caustic Refraction giống iOS 26 Dock)
    val diagonalRefractionBrush = Brush.linearGradient(
        colors = if (isDark) {
            listOf(
                Color.White.copy(alpha = 0.10f),
                Color.Transparent,
                GlassCausticSky.copy(alpha = 0.08f)
            )
        } else {
            listOf(
                Color.White.copy(alpha = 0.92f),
                Color(0xFFF8FAFC).copy(alpha = 0.35f),
                Color(0xFFF3F6FA).copy(alpha = 0.28f),
                Color.White.copy(alpha = 0.95f)
            )
        },
        start = Offset.Zero,
        end = Offset(size.width, size.height)
    )

    // 3. Độ bóng vòm kính phía trên (Top Curved Lens Specular Sheen)
    val topLensSheenBrush = Brush.verticalGradient(
        colors = if (isDark) {
            listOf(
                Color.White.copy(alpha = 0.18f),
                Color.White.copy(alpha = 0.05f),
                Color.Transparent
            )
        } else {
            listOf(
                Color.White.copy(alpha = 0.95f),
                Color.White.copy(alpha = 0.45f),
                Color.Transparent
            )
        },
        startY = 0f,
        endY = size.height * 0.46f
    )

    // Ánh sáng dội ngược dưới đáy kính (Bottom Internal Bounce)
    val bottomBounceBrush = Brush.verticalGradient(
        colors = if (isDark) {
            listOf(Color.Transparent, BrandLight.copy(alpha = 0.10f))
        } else {
            listOf(Color.Transparent, Color.White.copy(alpha = 0.88f))
        },
        startY = size.height * 0.66f,
        endY = size.height
    )

    // Vầng lóa viền quang học bên trong mép kính (iOS Liquid Glass Optical Rim Bloom)
    val rimBloomStrokePx = DockRimBloomStroke.toPx()
    val rimBloomPaint = FrameworkPaint(FrameworkPaint.ANTI_ALIAS_FLAG).apply {
        style = FrameworkPaint.Style.STROKE
        strokeWidth = rimBloomStrokePx
        color = (if (isDark) Color.White.copy(alpha = 0.22f) else Color.White).toArgb()
        maskFilter = BlurMaskFilter(DockRimBloomBlur.toPx(), BlurMaskFilter.Blur.NORMAL)
    }

    // 4. Viền khúc xạ thấu kính bên trong (Inner Curved Lens Refraction Bevel)
    val innerBevelStrokePx = DockInnerBevelStroke.toPx()
    val innerBevelInsetPx = DockInnerBevelInset.toPx()
    val innerBevelBrush = Brush.verticalGradient(
        colors = if (isDark) {
            listOf(
                Color.White.copy(alpha = 0.16f),
                Color.Black.copy(alpha = 0.35f),
                Color.White.copy(alpha = 0.12f)
            )
        } else {
            listOf(
                Color.White.copy(alpha = 0.95f),
                Slate300.copy(alpha = 0.34f),
                Color.White.copy(alpha = 0.92f)
            )
        }
    )

    // 5. Viền lóa sáng phản quang kim cương 3D (Signature iOS 26 Diagonal Specular Rim Glare)
    val specularRimStrokePx = DockSpecularRimStroke.toPx()
    val specularRimInsetPx = DockSpecularRimInset.toPx()
    val specularRimBrush = Brush.linearGradient(
        colors = if (isDark) {
            listOf(
                Color.White.copy(alpha = 0.52f),
                Color.White.copy(alpha = 0.18f),
                Color.White.copy(alpha = 0.08f),
                BrandLighter.copy(alpha = 0.26f),
                Color.White.copy(alpha = 0.45f)
            )
        } else {
            listOf(
                Color.White,
                Color.White.copy(alpha = 0.96f),
                Color(0xFFEFF6FF).copy(alpha = 0.85f),
                Color.White.copy(alpha = 0.96f),
                Color.White
            )
        },
        start = Offset.Zero,
        end = Offset(size.width, size.height)
    )

    // 6. Viền định hình siêu mảnh ngoài cùng (Outer Micro-Contour giữ nét viền lóa trên nền trắng)
    val outerContourStrokePx = DockOuterContourStroke.toPx()
    val outerContourColor = if (isDark) {
        Color.Black.copy(alpha = 0.60f)
    } else {
        Slate500.copy(alpha = 0.13f)
    }

    // Hình học tính sẵn (không cấp phát trong onDrawBehind)
    val topSheenSize = Size(size.width, size.height * 0.46f)
    val bottomBounceTopLeft = Offset(0f, size.height * 0.66f)
    val bottomBounceSize = Size(size.width, size.height * 0.34f)
    val innerBevelTopLeft = Offset(innerBevelInsetPx, innerBevelInsetPx)
    val innerBevelSize = Size(size.width - innerBevelInsetPx * 2f, size.height - innerBevelInsetPx * 2f)
    val innerBevelRadius = (cornerRadiusPx - innerBevelInsetPx).coerceAtLeast(0f)
    val innerBevelStroke = Stroke(width = innerBevelStrokePx)
    val specularTopLeft = Offset(specularRimInsetPx, specularRimInsetPx)
    val specularSize = Size(size.width - specularRimInsetPx * 2f, size.height - specularRimInsetPx * 2f)
    val specularRadius = (cornerRadiusPx - specularRimInsetPx).coerceAtLeast(0f)
    val specularStroke = Stroke(width = specularRimStrokePx)
    val contourTopLeft = Offset(outerContourStrokePx / 2f, outerContourStrokePx / 2f)
    val contourSize = Size(size.width - outerContourStrokePx, size.height - outerContourStrokePx)
    val contourStroke = Stroke(width = outerContourStrokePx)

    // Render sẵn toàn bộ các lớp bóng BlurMaskFilter + ClipOp.Difference + kính lỏng 1 lần duy nhất ra ImageBitmap
    // trong drawWithCache -> mỗi frame cuộn 60/120fps GPU chỉ blit 1 texture duy nhất (< 0.2ms thay vì 15-18ms).
    val ambientBlurPx = DockAmbientShadowBlur.toPx()
    val padX = ceil(ambientBlurPx * 2f).toInt()
    val padTop = ceil(ambientBlurPx * 2f).toInt()
    val padBottom = ceil(ambientBlurPx * 2f + ambientDyPx).toInt()
    val bmpWidth = ceil(size.width).toInt() + padX * 2
    val bmpHeight = ceil(size.height).toInt() + padTop + padBottom

    val cachedBitmap = if (bmpWidth > 0 && bmpHeight > 0 && size.width > 0f && size.height > 0f) {
        ImageBitmap(bmpWidth, bmpHeight, ImageBitmapConfig.Argb8888).also { bitmap ->
            CanvasDrawScope().draw(
                density = this,
                layoutDirection = layoutDirection,
                canvas = Canvas(bitmap),
                size = Size(bmpWidth.toFloat(), bmpHeight.toFloat())
            ) {
                translate(left = padX.toFloat(), top = padTop.toFloat()) {
                    // Vẽ bóng đổ bên ngoài viên nang (không bị lọt vào bên trong lớp kính)
                    clipPath(capsulePath, clipOp = ClipOp.Difference) {
                        drawIntoCanvas { canvas ->
                            canvas.nativeCanvas.drawRoundRect(
                                ambientInsetPx,
                                ambientDyPx,
                                this@drawWithCache.size.width - ambientInsetPx,
                                this@drawWithCache.size.height + ambientDyPx,
                                cornerRadiusPx,
                                cornerRadiusPx,
                                ambientShadowPaint
                            )
                            canvas.nativeCanvas.drawRoundRect(
                                contactInsetPx,
                                contactDyPx,
                                this@drawWithCache.size.width - contactInsetPx,
                                this@drawWithCache.size.height + contactDyPx,
                                cornerRadiusPx,
                                cornerRadiusPx,
                                contactShadowPaint
                            )
                        }
                    }

                    // Vẽ các lớp kính lỏng + vầng lóa viền bên trong viên nang
                    clipPath(capsulePath) {
                        drawRoundRect(
                            brush = baseGlassBrush,
                            size = this@drawWithCache.size,
                            cornerRadius = cornerRadius
                        )
                        drawRoundRect(
                            brush = diagonalRefractionBrush,
                            size = this@drawWithCache.size,
                            cornerRadius = cornerRadius
                        )
                        drawRect(brush = topLensSheenBrush, topLeft = Offset.Zero, size = topSheenSize)
                        drawRect(brush = bottomBounceBrush, topLeft = bottomBounceTopLeft, size = bottomBounceSize)
                        drawIntoCanvas { canvas ->
                            canvas.nativeCanvas.drawRoundRect(
                                0f,
                                0f,
                                this@drawWithCache.size.width,
                                this@drawWithCache.size.height,
                                cornerRadiusPx,
                                cornerRadiusPx,
                                rimBloomPaint
                            )
                        }
                    }

                    // Vẽ viền khúc xạ thấu kính 3D bên trong (Inner Bevel)
                    drawRoundRect(
                        brush = innerBevelBrush,
                        topLeft = innerBevelTopLeft,
                        size = innerBevelSize,
                        cornerRadius = CornerRadius(innerBevelRadius, innerBevelRadius),
                        style = innerBevelStroke
                    )

                    // Vẽ viền lóa sáng phản quang 3D (Specular Rim)
                    drawRoundRect(
                        brush = specularRimBrush,
                        topLeft = specularTopLeft,
                        size = specularSize,
                        cornerRadius = CornerRadius(specularRadius, specularRadius),
                        style = specularStroke
                    )

                    // Vẽ viền định hình ngoài cùng (Outer Contour Hairline)
                    drawRoundRect(
                        color = outerContourColor,
                        topLeft = contourTopLeft,
                        size = contourSize,
                        cornerRadius = cornerRadius,
                        style = contourStroke
                    )
                }
            }
        }
    } else {
        null
    }

    onDrawBehind {
        if (cachedBitmap != null) {
            drawImage(
                image = cachedBitmap,
                topLeft = Offset(-padX.toFloat(), -padTop.toFloat())
            )
        }
    }
}

/**
 * Custom modifier vẽ viên nang kính lỏng cho Tab đang chọn (Sliding Active Liquid Glass Capsule):
 * - Nổi khối 3D rõ rệt trên nền kính trắng của Dock với vầng lóa viền sáng (Optical Rim Glare).
 * - Có bóng đổ dịu bên ngoài viên nang, mặt kính cong phản quang phía trên và viền sáng 3D.
 * - Pre-render sẵn cả 2 bitmap (idle & dragging) 1 lần duy nhất theo `(size, isDark)` trong `drawWithCache`
 *   => chuyển trạng thái kéo/thả 0ms BlurMaskFilter trên Main Thread.
 */
private fun Modifier.iosLiquidGlassActivePill(
    isDark: Boolean,
    isDraggingProvider: () -> Boolean
): Modifier = this.drawWithCache {
    val cornerRadiusPx = size.height / 2f
    val cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx)

    val pillPath = Path().apply {
        addRoundRect(
            RoundRect(
                rect = Rect(Offset.Zero, size),
                cornerRadius = cornerRadius
            )
        )
    }

    val shadowInsetPx = PillShadowInset.toPx()
    val pillRimBloomPaint = FrameworkPaint(FrameworkPaint.ANTI_ALIAS_FLAG).apply {
        style = FrameworkPaint.Style.STROKE
        strokeWidth = PillRimBloomStroke.toPx()
        color = (if (isDark) Color.White.copy(alpha = 0.25f) else Color.White).toArgb()
        maskFilter = BlurMaskFilter(PillRimBloomBlur.toPx(), BlurMaskFilter.Blur.NORMAL)
    }

    val innerSpecularStrokePx = PillInnerSpecularStroke.toPx()
    val innerSpecularInsetPx = PillInnerSpecularInset.toPx()
    val innerSpecularBrush = Brush.linearGradient(
        colors = if (isDark) {
            listOf(
                Color.White.copy(alpha = 0.50f),
                BrandActiveNavDark.copy(alpha = 0.25f),
                BrandLighter.copy(alpha = 0.45f)
            )
        } else {
            listOf(
                Color.White,
                PillLightSpecular,
                Color.White
            )
        },
        start = Offset.Zero,
        end = Offset(size.width, size.height)
    )

    val outerPillContourPx = PillOuterContourStroke.toPx()

    // Hình học tính sẵn (không cấp phát trong onDrawBehind)
    val topSheenSize = Size(size.width, size.height * 0.50f)
    val specularTopLeft = Offset(innerSpecularInsetPx, innerSpecularInsetPx)
    val specularSize = Size(size.width - innerSpecularInsetPx * 2f, size.height - innerSpecularInsetPx * 2f)
    val specularRadius = (cornerRadiusPx - innerSpecularInsetPx).coerceAtLeast(0f)
    val specularStroke = Stroke(width = innerSpecularStrokePx)
    val contourTopLeft = Offset(outerPillContourPx / 2f, outerPillContourPx / 2f)
    val contourSize = Size(size.width - outerPillContourPx, size.height - outerPillContourPx)
    val contourStroke = Stroke(width = outerPillContourPx)

    val maxShadowBlurPx = PillShadowBlurDragging.toPx()
    val maxShadowDyPx = PillShadowOffsetYDragging.toPx()
    val padX = ceil(maxShadowBlurPx * 2f).toInt()
    val padTop = ceil(maxShadowBlurPx * 2f).toInt()
    val padBottom = ceil(maxShadowBlurPx * 2f + maxShadowDyPx).toInt()
    val bmpWidth = ceil(size.width).toInt() + padX * 2
    val bmpHeight = ceil(size.height).toInt() + padTop + padBottom

    fun renderPillBitmap(dragging: Boolean): ImageBitmap? {
        if (bmpWidth <= 0 || bmpHeight <= 0 || size.width <= 0f || size.height <= 0f) return null

        val shadowBlurPx = (if (dragging) PillShadowBlurDragging else PillShadowBlur).toPx()
        val shadowDyPx = (if (dragging) PillShadowOffsetYDragging else PillShadowOffsetY).toPx()
        val pillShadowColor = if (isDark) {
            if (dragging) BrandPrimary.copy(alpha = 0.30f) else Color.Black.copy(alpha = 0.26f)
        } else {
            if (dragging) BrandPrimary.copy(alpha = 0.14f) else BrandContainerDark.copy(alpha = 0.05f)
        }
        val pillShadowPaint = FrameworkPaint(FrameworkPaint.ANTI_ALIAS_FLAG).apply {
            color = pillShadowColor.toArgb()
            maskFilter = BlurMaskFilter(shadowBlurPx, BlurMaskFilter.Blur.NORMAL)
        }

        val pillBodyBrush = if (isDark) {
            Brush.verticalGradient(
                0.0f to BrandActiveNavDark.copy(alpha = if (dragging) 0.34f else 0.22f),
                0.50f to BrandPrimary.copy(alpha = if (dragging) 0.22f else 0.14f),
                1.0f to PillBlueDeep.copy(alpha = if (dragging) 0.28f else 0.18f)
            )
        } else {
            Brush.verticalGradient(
                0.0f to BrandPrimary.copy(alpha = if (dragging) 0.13f else 0.075f),
                1.0f to BrandPrimary.copy(alpha = if (dragging) 0.17f else 0.11f)
            )
        }

        val pillTopSheenBrush = Brush.verticalGradient(
            colors = if (isDark) {
                listOf(
                    Color.White.copy(alpha = if (dragging) 0.18f else 0.12f),
                    Color.Transparent
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.55f),
                    Color.White.copy(alpha = 0.0f)
                )
            },
            startY = 0f,
            endY = size.height * 0.50f
        )

        val outerPillContourColor = if (isDark) {
            BrandActiveNavDark.copy(alpha = if (dragging) 0.42f else 0.22f)
        } else {
            BrandPrimary.copy(alpha = if (dragging) 0.20f else 0.10f)
        }

        return ImageBitmap(bmpWidth, bmpHeight, ImageBitmapConfig.Argb8888).also { bitmap ->
            CanvasDrawScope().draw(
                density = this,
                layoutDirection = layoutDirection,
                canvas = Canvas(bitmap),
                size = Size(bmpWidth.toFloat(), bmpHeight.toFloat())
            ) {
                translate(left = padX.toFloat(), top = padTop.toFloat()) {
                    // Bóng đổ bên ngoài viên nang đang chọn
                    clipPath(pillPath, clipOp = ClipOp.Difference) {
                        drawIntoCanvas { canvas ->
                            canvas.nativeCanvas.drawRoundRect(
                                shadowInsetPx,
                                shadowDyPx,
                                this@drawWithCache.size.width - shadowInsetPx,
                                this@drawWithCache.size.height + shadowDyPx,
                                cornerRadiusPx,
                                cornerRadiusPx,
                                pillShadowPaint
                            )
                        }
                    }

                    // Thân kính + vầng lóa viền của viên nang đang chọn
                    clipPath(pillPath) {
                        drawRoundRect(
                            brush = pillBodyBrush,
                            size = this@drawWithCache.size,
                            cornerRadius = cornerRadius
                        )
                        drawRect(brush = pillTopSheenBrush, topLeft = Offset.Zero, size = topSheenSize)
                        drawIntoCanvas { canvas ->
                            canvas.nativeCanvas.drawRoundRect(
                                0f,
                                0f,
                                this@drawWithCache.size.width,
                                this@drawWithCache.size.height,
                                cornerRadiusPx,
                                cornerRadiusPx,
                                pillRimBloomPaint
                            )
                        }
                    }

                    // Viền phản quang 3D bên trong viên nang
                    drawRoundRect(
                        brush = innerSpecularBrush,
                        topLeft = specularTopLeft,
                        size = specularSize,
                        cornerRadius = CornerRadius(specularRadius, specularRadius),
                        style = specularStroke
                    )

                    // Viền định hình mảnh bên ngoài viên nang
                    drawRoundRect(
                        color = outerPillContourColor,
                        topLeft = contourTopLeft,
                        size = contourSize,
                        cornerRadius = cornerRadius,
                        style = contourStroke
                    )
                }
            }
        }
    }

    val idleBitmap = renderPillBitmap(dragging = false)
    val draggingBitmap = renderPillBitmap(dragging = true)
    val drawTopLeft = Offset(-padX.toFloat(), -padTop.toFloat())

    onDrawBehind {
        val activeBitmap = if (isDraggingProvider()) draggingBitmap else idleBitmap
        if (activeBitmap != null) {
            drawImage(
                image = activeBitmap,
                topLeft = drawTopLeft
            )
        }
    }
}

/**
 * Nút tròn nổi gọn nhẹ dành riêng cho mục "Điều hành" nằm nhô cao thanh thoát ở chính giữa thanh Dock.
 * Pre-render sẵn 2 trạng thái (inactive & active) ra ImageBitmap trong `drawWithCache` => 0ms BlurMaskFilter khi chạy 120Hz.
 */
private fun Modifier.iosLiquidGlassCenterOrb(
    isDark: Boolean,
    isActiveProvider: () -> Boolean
): Modifier = this.drawWithCache {
    val radius = minOf(size.width, size.height) / 2f
    val center = Offset(size.width / 2f, size.height / 2f)
    val orbPath = Path().apply {
        addOval(Rect(center = center, radius = radius))
    }

    val shadowBlurPx = 8.dp.toPx()
    val shadowDyPx = 2.5.dp.toPx()
    val padX = ceil(shadowBlurPx * 2f).toInt()
    val padTop = ceil(shadowBlurPx * 2f).toInt()
    val padBottom = ceil(shadowBlurPx * 2f + shadowDyPx).toInt()
    val bmpW = ceil(size.width).toInt() + padX * 2
    val bmpH = ceil(size.height).toInt() + padTop + padBottom

    val sheenSize = Size(size.width, size.height * 0.48f)
    val outerRingStroke = Stroke(width = 1.8.dp.toPx())

    fun renderOrb(active: Boolean): ImageBitmap? {
        if (bmpW <= 0 || bmpH <= 0 || radius <= 0f) return null

        val shadowColor = when {
            active && isDark -> BrandPrimary.copy(alpha = 0.50f)
            active -> BrandPrimary.copy(alpha = 0.36f)
            isDark -> Color.Black.copy(alpha = 0.40f)
            else -> BrandPrimary.copy(alpha = 0.20f)
        }
        val shadowPaint = FrameworkPaint(FrameworkPaint.ANTI_ALIAS_FLAG).apply {
            color = shadowColor.toArgb()
            maskFilter = BlurMaskFilter(shadowBlurPx, BlurMaskFilter.Blur.NORMAL)
        }

        val bodyBrush = if (active) {
            Brush.verticalGradient(
                0.0f to Color(0xFF3B82F6),
                0.55f to BrandPrimary,
                1.0f to PillBlueDeep
            )
        } else {
            Brush.verticalGradient(
                0.0f to Color(0xFF60A5FA),
                0.55f to Color(0xFF3B82F6),
                1.0f to BrandPrimary
            )
        }

        val topSheenBrush = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = if (active) 0.34f else 0.26f),
                Color.Transparent
            ),
            startY = 0f,
            endY = size.height * 0.48f
        )

        val outerCollarColor = if (isDark) {
            Color(0xFF152238).copy(alpha = 0.92f)
        } else {
            Color.White.copy(alpha = 0.96f)
        }

        return ImageBitmap(bmpW, bmpH, ImageBitmapConfig.Argb8888).also { bitmap ->
            CanvasDrawScope().draw(
                density = this,
                layoutDirection = layoutDirection,
                canvas = Canvas(bitmap),
                size = Size(bmpW.toFloat(), bmpH.toFloat())
            ) {
                translate(left = padX.toFloat(), top = padTop.toFloat()) {
                    clipPath(orbPath, clipOp = ClipOp.Difference) {
                        drawIntoCanvas { canvas ->
                            canvas.nativeCanvas.drawCircle(
                                center.x,
                                center.y + shadowDyPx,
                                radius - 1.dp.toPx(),
                                shadowPaint
                            )
                        }
                    }

                    clipPath(orbPath) {
                        drawCircle(brush = bodyBrush, radius = radius, center = center)
                        drawRect(brush = topSheenBrush, topLeft = Offset.Zero, size = sheenSize)
                    }

                    // Vòng cổ trắng mảnh tạo khoảng tách sạch sẽ khỏi mặt kính Dock
                    drawCircle(
                        color = outerCollarColor,
                        radius = (radius - outerRingStroke.width / 2f).coerceAtLeast(1f),
                        center = center,
                        style = outerRingStroke
                    )
                }
            }
        }
    }

    val inactiveBmp = renderOrb(active = false)
    val activeBmp = renderOrb(active = true)
    val drawTopLeft = Offset(-padX.toFloat(), -padTop.toFloat())

    onDrawBehind {
        val bmp = if (isActiveProvider()) activeBmp else inactiveBmp
        if (bmp != null) {
            drawImage(image = bmp, topLeft = drawTopLeft)
        }
    }
}

/** Lực cản cao su khi kéo viên nang vượt ra ngoài [0, maxLeftPx] */
private fun rubberBand(rawLeft: Float, maxLeftPx: Float): Float = when {
    rawLeft < 0f -> -(-rawLeft).pow(RUBBER_BAND_EXPONENT)
    rawLeft > maxLeftPx -> maxLeftPx + (rawLeft - maxLeftPx).pow(RUBBER_BAND_EXPONENT)
    else -> rawLeft
}

private fun hoverIndexOf(leftPx: Float, tabWidthPx: Float, itemCount: Int): Int =
    ((leftPx + tabWidthPx / 2f) / tabWidthPx).toInt().coerceIn(0, (itemCount - 1).coerceAtLeast(0))

@Composable
fun MainBottomNavigation(
    currentTab: MainTab,
    onTabClick: (MainTab) -> Unit,
    onScrollToTop: (MainTab) -> Unit,
    visibleTabs: List<MainTab>? = null
) {
    val filteredItems = remember(visibleTabs) {
        if (visibleTabs == null) MainNavItems
        else MainNavItems.filter { it.tab in visibleTabs }
    }
    if (filteredItems.isEmpty()) return
    LiquidGlassBottomNavigation(
        items = filteredItems,
        currentTab = currentTab,
        onTabClick = onTabClick,
        onScrollToTop = onScrollToTop,
        elevatedCenterTab = MainTab.Dashboard.takeIf { tab -> filteredItems.any { it.tab == tab } }
    )
}

@Composable
fun CameraDetailBottomNavigation(
    currentTab: CameraDetailTab,
    onTabClick: (CameraDetailTab) -> Unit,
    onScrollToTop: (CameraDetailTab) -> Unit = {},
    visibleTabs: List<CameraDetailTab>? = null
) {
    val filteredItems = remember(visibleTabs) {
        if (visibleTabs == null) CameraDetailNavItems
        else CameraDetailNavItems.filter { it.tab in visibleTabs }
    }
    if (filteredItems.isEmpty()) return
    LiquidGlassBottomNavigation(
        items = filteredItems,
        currentTab = currentTab,
        onTabClick = onTabClick,
        onScrollToTop = onScrollToTop,
        elevatedCenterTab = null
    )
}

@Composable
private fun <T> LiquidGlassBottomNavigation(
    items: List<NavItem<T>>,
    currentTab: T,
    onTabClick: (T) -> Unit,
    onScrollToTop: (T) -> Unit,
    elevatedCenterTab: T? = null
) {
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val isDark = colors.isDark
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current

    // Active / Inactive text & icon colors với độ tương phản sắc nét cho cả Light và Dark theme
    val activeContentColor = colors.activeContent
    val inactiveContentColor = if (isDark) Slate300 else Slate600

    val selectedIndex = items.indexOfFirst { it.tab == currentTab }.coerceAtLeast(0)
    val elevatedIndex = remember(items, elevatedCenterTab) {
        if (elevatedCenterTab == null) -1 else items.indexOfFirst { it.tab == elevatedCenterTab }
    }
    val hasElevatedCenter = elevatedIndex >= 0
    val dockHeight = if (hasElevatedCenter) {
        (spacing.bottomNavHeight - spacing.space8).coerceAtLeast(54.dp)
    } else {
        spacing.bottomNavHeight
    }
    val dockInnerPad = if (hasElevatedCenter) spacing.space4 else spacing.space5
    val elevatedProtrusion = if (hasElevatedCenter) spacing.space14 else 0.dp
    val scope = rememberCoroutineScope()

    // Đọc giá trị mới nhất trong gesture detector mà không phải khởi động lại pointerInput
    val itemsState by rememberUpdatedState(items)
    val currentTabState by rememberUpdatedState(currentTab)
    val selectedIndexState by rememberUpdatedState(selectedIndex)
    val onTabClickState by rememberUpdatedState(onTabClick)
    val onScrollToTopState by rememberUpdatedState(onScrollToTop)

    var isDraggingNav by remember { mutableStateOf(false) }
    var activeDragLeftPx by remember { mutableFloatStateOf(Float.NaN) }
    var dragHoverIndex by remember { mutableStateOf<Int?>(null) }
    val isDraggingProvider = remember { { isDraggingNav } }
    val dockGlassModifier = remember(isDark) { Modifier.iosLiquidGlassDock(isDark = isDark) }
    val activePillGlassModifier = remember(isDark, isDraggingProvider) {
        Modifier.iosLiquidGlassActivePill(
            isDark = isDark,
            isDraggingProvider = isDraggingProvider
        )
    }
    val tabShape = remember(spacing.radiusExtraLarge) { RoundedCornerShape(spacing.radiusExtraLarge) }

    val iconSize = if (hasElevatedCenter) spacing.iconRegular else spacing.iconRegular + spacing.space2
    val selectedIconOffset = -spacing.space1
    val dragIconOffset = -spacing.space2
    val isElevatedHighlighted = hasElevatedCenter && (
        if (isDraggingNav && dragHoverIndex != null) dragHoverIndex == elevatedIndex
        else selectedIndex == elevatedIndex
        )
    val flatPillAlphaState = animateFloatAsState(
        targetValue = if (isElevatedHighlighted) 0f else 1f,
        animationSpec = tween(durationMillis = NAV_CONTENT_ANIM_DURATION_MS),
        label = "flatPillAlpha"
    )
    val horizontalPad = if (items.size >= 5) spacing.space12 else spacing.space14

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(
                start = horizontalPad,
                end = horizontalPad,
                top = if (hasElevatedCenter) spacing.space2 else spacing.space10,
                bottom = spacing.space8
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        BoxWithConstraints(
            modifier = Modifier
                // Trên tablet/foldable giữ Dock gọn ở giữa thay vì kéo dài toàn màn hình;
                // chiều cao bao gồm cả phần nhô lên của nút giữa để chạm mép trên nút giữa nhạy 100%.
                .widthIn(max = spacing.contentMaxWidth)
                .fillMaxWidth()
                .height(dockHeight + elevatedProtrusion)
        ) {
            val innerDockWidth = (maxWidth - dockInnerPad * 2).coerceAtLeast(1.dp)
            val tabWidth = innerDockWidth / items.size
            val tabWidthPx = with(density) { tabWidth.toPx() }
            val maxLeftPx = tabWidthPx * (items.size - 1)

            // Unified pixel Animatable matching MobileLayout.vue:
            // transition: transform 0.32s cubic-bezier(0.18, 0.9, 0.3, 1)
            val indicatorLeftAnim = remember { Animatable(selectedIndex * tabWidthPx) }
            val settleJobHolder = remember { arrayOfNulls<Job>(1) }

            LaunchedEffect(selectedIndex, tabWidthPx) {
                if (!isDraggingNav && tabWidthPx > 0f) {
                    settleJobHolder[0]?.cancel()
                    settleJobHolder[0] = null
                    val pendingDrag = activeDragLeftPx
                    if (!pendingDrag.isNaN()) {
                        indicatorLeftAnim.snapTo(pendingDrag)
                        activeDragLeftPx = Float.NaN
                    }
                    indicatorLeftAnim.animateTo(
                        targetValue = selectedIndex * tabWidthPx,
                        animationSpec = tween(
                            durationMillis = NAV_CAPSULE_GLIDE_DURATION_MS,
                            easing = NavCapsuleGlideEasing
                        )
                    )
                }
            }

            val pillScaleState = animateFloatAsState(
                targetValue = if (isDraggingNav) NAV_PILL_DRAG_SCALE else 1f,
                animationSpec = tween(durationMillis = NAV_PILL_SCALE_DURATION_MS),
                label = "pillScale"
            )

            // Nền thanh Liquid Glass Dock mảnh gọn (nút giữa nhô cao thanh thoát vượt mép trên)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(dockHeight)
                    .then(dockGlassModifier)
                    .padding(dockInnerPad)
            ) {
                // Sliding Liquid Glass Capsule Indicator (tự ẩn mượt khi đang chọn/lướt qua nút nhô giữa "Điều hành")
                Box(
                    modifier = Modifier
                        .offset {
                            val xPx = if (!activeDragLeftPx.isNaN()) activeDragLeftPx else indicatorLeftAnim.value
                            IntOffset(xPx.roundToInt(), 0)
                        }
                        .width(tabWidth)
                        .fillMaxHeight()
                        .graphicsLayer {
                            val s = pillScaleState.value
                            scaleX = s
                            scaleY = s
                            alpha = flatPillAlphaState.value
                        }
                        .then(activePillGlassModifier)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = dockInnerPad)
                    // Layer riêng cho icon/nhãn: animation màu/scale của tab không làm vẽ lại Dock
                    .graphicsLayer()
                    .pointerInput(tabWidthPx, items.size) {
                        var rawDragLeftPx = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { startOffset ->
                                settleJobHolder[0]?.cancel()
                                settleJobHolder[0] = null
                                isDraggingNav = true
                                val initialLeft = startOffset.x - tabWidthPx / 2f
                                rawDragLeftPx = initialLeft
                                val dampedLeft = rubberBand(initialLeft, maxLeftPx)
                                activeDragLeftPx = dampedLeft
                                dragHoverIndex = hoverIndexOf(dampedLeft, tabWidthPx, items.size)
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                val nextRaw = rawDragLeftPx + dragAmount
                                rawDragLeftPx = nextRaw
                                val dampedLeft = rubberBand(nextRaw, maxLeftPx)
                                activeDragLeftPx = dampedLeft
                                val idx = hoverIndexOf(dampedLeft, tabWidthPx, items.size)
                                if (dragHoverIndex != idx) {
                                    dragHoverIndex = idx
                                    try {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    } catch (_: Exception) {
                                    }
                                }
                            },
                            onDragEnd = {
                                val targetIdx = dragHoverIndex
                                val finalDragLeft = activeDragLeftPx
                                isDraggingNav = false
                                dragHoverIndex = null
                                val currentItems = itemsState
                                val resolvedTargetIdx = if (targetIdx != null && targetIdx in currentItems.indices) {
                                    val targetTab = currentItems[targetIdx].tab
                                    if (targetTab == currentTabState) {
                                        onScrollToTopState(targetTab)
                                    } else {
                                        onTabClickState(targetTab)
                                    }
                                    targetIdx
                                } else {
                                    selectedIndexState
                                }
                                settleJobHolder[0]?.cancel()
                                settleJobHolder[0] = scope.launch {
                                    if (!finalDragLeft.isNaN()) {
                                        indicatorLeftAnim.snapTo(finalDragLeft)
                                    }
                                    activeDragLeftPx = Float.NaN
                                    if (tabWidthPx > 0f) {
                                        indicatorLeftAnim.animateTo(
                                            targetValue = resolvedTargetIdx * tabWidthPx,
                                            animationSpec = tween(
                                                durationMillis = NAV_CAPSULE_GLIDE_DURATION_MS,
                                                easing = NavCapsuleGlideEasing
                                            )
                                        )
                                    }
                                }
                            },
                            onDragCancel = {
                                val finalDragLeft = activeDragLeftPx
                                isDraggingNav = false
                                dragHoverIndex = null
                                settleJobHolder[0]?.cancel()
                                settleJobHolder[0] = scope.launch {
                                    if (!finalDragLeft.isNaN()) {
                                        indicatorLeftAnim.snapTo(finalDragLeft)
                                    }
                                    activeDragLeftPx = Float.NaN
                                    if (tabWidthPx > 0f) {
                                        indicatorLeftAnim.animateTo(
                                            targetValue = selectedIndexState * tabWidthPx,
                                            animationSpec = tween(
                                                durationMillis = NAV_CAPSULE_GLIDE_DURATION_MS,
                                                easing = NavCapsuleGlideEasing
                                            )
                                        )
                                    }
                                }
                            }
                        )
                    },
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Bottom
            ) {
                items.forEachIndexed { index, item ->
                    val isSelected = if (isDraggingNav && dragHoverIndex != null) {
                        dragHoverIndex == index
                    } else {
                        currentTab == item.tab
                    }
                    val isDragTarget = isDraggingNav && dragHoverIndex == index
                    if (index == elevatedIndex) {
                        LiquidGlassCenterElevatedTabItem(
                            item = item,
                            isSelected = isSelected,
                            isDragTarget = isDragTarget,
                            isCurrentTab = currentTab == item.tab,
                            isDark = isDark,
                            activeContentColor = activeContentColor,
                            inactiveContentColor = inactiveContentColor,
                            onTabClick = onTabClick,
                            onScrollToTop = onScrollToTop
                        )
                    } else {
                        LiquidGlassNavTabItem(
                            item = item,
                            isSelected = isSelected,
                            isDragTarget = isDragTarget,
                            isCurrentTab = currentTab == item.tab,
                            activeContentColor = activeContentColor,
                            inactiveContentColor = inactiveContentColor,
                            iconSize = iconSize,
                            selectedIconOffset = selectedIconOffset,
                            dragIconOffset = dragIconOffset,
                            topDockOffset = elevatedProtrusion + dockInnerPad,
                            bottomDockPad = dockInnerPad,
                            tabShape = tabShape,
                            onTabClick = onTabClick,
                            onScrollToTop = onScrollToTop
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> RowScope.LiquidGlassCenterElevatedTabItem(
    item: NavItem<T>,
    isSelected: Boolean,
    isDragTarget: Boolean,
    isCurrentTab: Boolean,
    isDark: Boolean,
    activeContentColor: Color,
    inactiveContentColor: Color,
    onTabClick: (T) -> Unit,
    onScrollToTop: (T) -> Unit
) {
    val spacing = MaterialTheme.spacing
    val isActiveState by rememberUpdatedState(isSelected)
    val isActiveProvider = remember { { isActiveState } }
    val orbModifier = remember(isDark, isActiveProvider) {
        Modifier.iosLiquidGlassCenterOrb(
            isDark = isDark,
            isActiveProvider = isActiveProvider
        )
    }

    val labelColorState = animateColorAsState(
        targetValue = if (isSelected) activeContentColor else inactiveContentColor,
        animationSpec = tween(durationMillis = NAV_CONTENT_ANIM_DURATION_MS),
        label = "centerLabelColor"
    )
    val orbScaleState = animateFloatAsState(
        targetValue = when {
            isDragTarget -> 1.10f
            isSelected -> 1.06f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "centerOrbScale"
    )
    val orbOffsetYState = animateDpAsState(
        targetValue = when {
            isDragTarget -> (-3).dp
            isSelected -> (-1.5).dp
            else -> 0.dp
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "centerOrbOffsetY"
    )

    val label = stringResource(id = item.labelRes)
    val painter = rememberVectorPainter(image = item.icon)
    val baseCaptionStyle = MaterialTheme.typography.caption
    val labelStyle = remember(baseCaptionStyle, isSelected) {
        baseCaptionStyle.copy(fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium)
    }
    val orbSize = (42.dp * spacing.scaleFactor).coerceIn(38.dp, 46.dp)
    val orbIconSize = spacing.iconRegular

    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (isCurrentTab) {
                    onScrollToTop(item.tab)
                } else {
                    onTabClick(item.tab)
                }
            },
        contentAlignment = Alignment.TopCenter
    ) {
        // Viên tròn xanh gọn nhẹ nhô lên tinh tế phía trên thanh Dock
        Box(
            modifier = Modifier
                .padding(top = 1.dp)
                .graphicsLayer {
                    translationY = orbOffsetYState.value.toPx()
                    val s = orbScaleState.value
                    scaleX = s
                    scaleY = s
                }
                .size(orbSize)
                .then(orbModifier),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .semantics {
                        contentDescription = label
                        role = Role.Image
                    }
                    .size(orbIconSize)
                    .drawBehind {
                        with(painter) {
                            draw(
                                size = this@drawBehind.size,
                                colorFilter = ColorFilter.tint(Color.White)
                            )
                        }
                    }
            )
        }

        // Nhãn "Điều hành" thẳng hàng đáy cùng 4 mục còn lại
        BasicText(
            text = label,
            style = labelStyle,
            color = { labelColorState.value },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = spacing.space10)
        )
    }
}

@Composable
private fun <T> RowScope.LiquidGlassNavTabItem(
    item: NavItem<T>,
    isSelected: Boolean,
    isDragTarget: Boolean,
    isCurrentTab: Boolean,
    activeContentColor: Color,
    inactiveContentColor: Color,
    iconSize: Dp,
    selectedIconOffset: Dp,
    dragIconOffset: Dp,
    topDockOffset: Dp,
    bottomDockPad: Dp,
    tabShape: RoundedCornerShape,
    onTabClick: (T) -> Unit,
    onScrollToTop: (T) -> Unit
) {
    val spacing = MaterialTheme.spacing
    val contentColorState = animateColorAsState(
        targetValue = if (isSelected) activeContentColor else inactiveContentColor,
        animationSpec = tween(durationMillis = NAV_CONTENT_ANIM_DURATION_MS),
        label = "tabColor"
    )
    val iconScaleState = animateFloatAsState(
        targetValue = when {
            isDragTarget -> NAV_ICON_DRAG_SCALE
            isSelected -> NAV_ICON_SELECTED_SCALE
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "iconScale"
    )
    val iconOffsetYState = animateDpAsState(
        targetValue = when {
            isDragTarget -> dragIconOffset
            isSelected -> selectedIconOffset
            else -> 0.dp
        },
        animationSpec = tween(durationMillis = NAV_CONTENT_ANIM_DURATION_MS),
        label = "iconOffsetY"
    )
    val label = stringResource(id = item.labelRes)
    val painter = rememberVectorPainter(image = item.icon)
    val baseCaptionStyle = MaterialTheme.typography.caption
    val labelStyle = remember(baseCaptionStyle, isSelected) {
        baseCaptionStyle.copy(fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium)
    }

    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .padding(top = topDockOffset, bottom = bottomDockPad)
            .clip(tabShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (isCurrentTab) {
                    onScrollToTop(item.tab)
                } else {
                    onTabClick(item.tab)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .semantics {
                        contentDescription = label
                        role = Role.Image
                    }
                    // Đọc toàn bộ animation (offset, scale, tint color) trong graphicsLayer/drawBehind => 0 recomposition mỗi frame
                    .graphicsLayer {
                        translationY = iconOffsetYState.value.toPx()
                        val s = iconScaleState.value
                        scaleX = s
                        scaleY = s
                    }
                    .size(iconSize)
                    .drawBehind {
                        with(painter) {
                            draw(
                                size = this@drawBehind.size,
                                colorFilter = ColorFilter.tint(contentColorState.value)
                            )
                        }
                    }
            )
            Spacer(modifier = Modifier.height(spacing.space2))
            BasicText(
                text = label,
                style = labelStyle,
                color = { contentColorState.value },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
