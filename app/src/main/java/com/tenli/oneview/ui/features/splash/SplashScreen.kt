package com.tenli.oneview.ui.features.splash

import android.content.res.Configuration
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tenli.oneview.R
import com.tenli.oneview.ui.component.rememberIsEnglish
import com.tenli.oneview.ui.theme.BrandLighter
import com.tenli.oneview.ui.theme.BrandPrimary
import com.tenli.oneview.ui.theme.appColors
import com.tenli.oneview.ui.theme.spacing
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Tỉ lệ kích thước phần logo `logo_pwa` bên trong khung `provider.iconView` của splash tĩnh.
 * Khớp chính xác với `android:inset="28%"` trong `res/drawable/splash_icon_wrapper.xml`:
 * `1f - 2f * 0.28f = 0.44f`.
 */
const val SPLASH_ICON_CONTENT_RATIO = 0.44f

/**
 * Thông số hình học của logo trên màn hình splash tĩnh hệ thống (tọa độ theo hệ quy chiếu Window)
 * dùng để bàn giao mượt sang `TenliSplashOverlay` mà không bị chớp hay nhảy vị trí.
 */
@Immutable
data class SplashHandoffMetrics(
    val iconCenterX: Float,
    val iconCenterY: Float,
    val logoSizePx: Float
)

private val SplashLogoSize = 86.dp
private val SplashGlideEasing = CubicBezierEasing(0.32f, 0f, 0.16f, 1f)
private val SplashEaseOutExpo = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
private val SplashExitEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

private val SplashSkyGlow = Color(0xFF38BDF8)
private val SplashIndigoGlow = Color(0xFF1D4ED8)
private val SplashStaticDarkBg = Color(0xFF081020)
private val SplashDarkBgTop = Color(0xFF070E1D)
private val SplashDarkBgMid = Color(0xFF0B162C)
private val SplashDarkBgBottom = Color(0xFF081020)
private val SplashLightBgTop = Color(0xFFFFFFFF)
private val SplashLightBgMid = Color(0xFFF6FAFF)
private val SplashLightBgBottom = Color(0xFFEDF4FF)

private const val SPLASH_HANDOFF_TIMEOUT_MS = 350L
private const val SPLASH_LOGO_GLIDE_DURATION_MS = 560
private const val SPLASH_HOLD_DURATION_MS = 440L
private const val SPLASH_EXIT_DURATION_MS = 400

/**
 * Màn hình Splash động nối tiếp liền mạch từ màn hình splash tĩnh của hệ thống:
 * 1. Khởi đầu ở đúng tọa độ tâm và kích thước pixel của logo tĩnh (`handoffMetrics`).
 * 2. Trượt mượt logo lên đúng vị trí phía trên của màn hình động trong khi nền gradient,
 *    vòng thấu kính AI Vision, sóng lan tỏa, tiêu đề "Tenli OneView" và thông điệp hai nhịp
 *    **"Nhìn xa hơn, hiểu sâu hơn"** lần lượt bung nở.
 * 3. Giữ ngắn rồi zoom-fade mượt mở màn hình chính đang được pre-warm sẵn bên dưới.
 */
@Composable
fun TenliSplashOverlay(
    onFinished: () -> Unit,
    handoffMetrics: SplashHandoffMetrics? = null,
    isSystemSplashExited: Boolean = true,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val isDark = colors.isDark
    val isEn = rememberIsEnglish()
    val density = LocalDensity.current
    val isSystemDark =
        (LocalConfiguration.current.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    val staticSplashBgColor = if (isSystemDark) SplashStaticDarkBg else Color.White
    val targetLogoSizePx = with(density) { SplashLogoSize.toPx() }

    val currentOnFinished by rememberUpdatedState(onFinished)
    val currentHandoffMetricsState = rememberUpdatedState(handoffMetrics)
    val currentSystemSplashExitedState = rememberUpdatedState(isSystemSplashExited)

    // Tọa độ tâm màn hình & tâm vị trí đích của logo (hệ tọa độ Window) để tính đúng khoảng dịch chuyển
    var overlayCenterX by remember { mutableFloatStateOf(Float.NaN) }
    var overlayCenterY by remember { mutableFloatStateOf(Float.NaN) }
    var targetLogoCenterX by remember { mutableFloatStateOf(Float.NaN) }
    var targetLogoCenterY by remember { mutableFloatStateOf(Float.NaN) }

    // Các kênh hoạt ảnh tách rời để biên đạo mượt 60/120Hz (chỉ đọc trong graphicsLayer / drawBehind / Canvas => 0 recomposition mỗi frame)
    val logoMoveProgress = remember { Animatable(0f) }
    val bgBlendProgress = remember { Animatable(0f) }
    val logoBackdropAlpha = remember { Animatable(0f) }
    val ringSweep = remember { Animatable(0f) }
    val ringRotation = remember { Animatable(-70f) }
    val ripple1 = remember { Animatable(0f) }
    val ripple2 = remember { Animatable(0f) }
    val auraPulse = remember { Animatable(0f) }

    val brandProgress = remember { Animatable(0f) }
    val dividerProgress = remember { Animatable(0f) }
    val sloganPart1 = remember { Animatable(0f) }
    val sloganPart2 = remember { Animatable(0f) }
    val sheenProgress = remember { Animatable(-0.35f) }
    val footerAlpha = remember { Animatable(0f) }

    val exitProgress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        // Đợi splash tĩnh bàn giao tọa độ/kích thước logo (có timeout an toàn phòng OEM bỏ qua callback)
        if (!currentSystemSplashExitedState.value) {
            withTimeoutOrNull(SPLASH_HANDOFF_TIMEOUT_MS) {
                snapshotFlow { currentSystemSplashExitedState.value }.first { it }
            }
        }
        // Đồng bộ đúng 1 nhịp VSync để frame bàn giao vẽ trùng khít ngay lúc provider.remove() chạy rồi mới trượt logo lên
        withFrameNanos { }

        coroutineScope {
            // Nhịp 1 (0ms): Logo trượt mượt từ đúng tâm splash tĩnh lên vị trí đích phía trên + hòa nền gradient
            launch {
                logoMoveProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = SPLASH_LOGO_GLIDE_DURATION_MS,
                        easing = SplashGlideEasing
                    )
                )
            }
            launch {
                bgBlendProgress.animateTo(1f, tween(460, easing = FastOutSlowInEasing))
            }
            launch {
                delay(140L)
                logoBackdropAlpha.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
            }

            // Nhịp 2 (180ms): Khi logo tiến vào vị trí đích, vầng sáng AI & vòng thấu kính quang học khóa nét đồng tâm
            launch {
                delay(180L)
                auraPulse.animateTo(1f, tween(720, easing = SplashEaseOutExpo))
            }
            launch {
                delay(240L)
                ringSweep.animateTo(1f, tween(640, easing = SplashEaseOutExpo))
            }
            launch {
                delay(240L)
                ringRotation.animateTo(110f, tween(1250, easing = SplashEaseOutExpo))
            }
            launch {
                delay(420L)
                ripple1.animateTo(1f, tween(1100, easing = SplashEaseOutExpo))
            }
            launch {
                delay(640L)
                ripple2.animateTo(1f, tween(1100, easing = SplashEaseOutExpo))
            }

            // Nhịp 3 (320ms): Logo đã mở khoảng trống phía dưới -> hiện "Tenli OneView", đường sáng & chân trang
            launch {
                delay(320L)
                brandProgress.animateTo(1f, tween(500, easing = SplashEaseOutExpo))
            }
            launch {
                delay(520L)
                dividerProgress.animateTo(1f, tween(440, easing = SplashEaseOutExpo))
            }
            launch {
                delay(540L)
                footerAlpha.animateTo(1f, tween(440, easing = FastOutSlowInEasing))
            }

            // Nhịp 4 (660ms & 900ms): Hai nhịp thông điệp "Nhìn xa hơn," -> "hiểu sâu hơn" + vệt sáng lướt qua
            launch {
                delay(660L)
                sloganPart1.animateTo(1f, tween(460, easing = SplashEaseOutExpo))
            }
            launch {
                delay(900L)
                sloganPart2.animateTo(1f, tween(480, easing = SplashEaseOutExpo))
            }
            launch {
                delay(1060L)
                sheenProgress.animateTo(1.35f, tween(660, easing = LinearEasing))
            }
        }

        // Giữ ngắn cho người dùng cảm nhận trọn vẹn slogan rồi zoom-fade mượt mở màn hình chính
        delay(SPLASH_HOLD_DURATION_MS)
        exitProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = SPLASH_EXIT_DURATION_MS, easing = SplashExitEasing)
        )
        currentOnFinished()
    }

    val bgBrush = remember(isDark) {
        if (isDark) {
            Brush.verticalGradient(
                0.0f to SplashDarkBgTop,
                0.52f to SplashDarkBgMid,
                1.0f to SplashDarkBgBottom
            )
        } else {
            Brush.verticalGradient(
                0.0f to SplashLightBgTop,
                0.55f to SplashLightBgMid,
                1.0f to SplashLightBgBottom
            )
        }
    }

    val brandTitle = remember(colors.textTitle, colors.accent) {
        buildAnnotatedString {
            withStyle(SpanStyle(color = colors.textTitle, fontWeight = FontWeight.Bold)) {
                append("Tenli ")
            }
            withStyle(SpanStyle(color = colors.accent, fontWeight = FontWeight.ExtraBold)) {
                append("OneView")
            }
        }
    }

    val sloganFirst = if (isEn) "See farther," else "Nhìn xa hơn,"
    val sloganSecond = if (isEn) "understand deeper" else "hiểu sâu hơn"
    val primaryAccent = if (isDark) SplashSkyGlow else BrandPrimary
    val secondaryAccent = if (isDark) BrandLighter else SplashIndigoGlow

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                val center = coords.boundsInWindow().center
                overlayCenterX = center.x
                overlayCenterY = center.y
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .graphicsLayer {
                val exit = exitProgress.value
                alpha = (1f - exit).coerceIn(0f, 1f)
                val zoom = 1f + exit * 0.06f
                scaleX = zoom
                scaleY = zoom
            }
            .background(staticSplashBgColor)
            .drawBehind {
                val blend = bgBlendProgress.value
                if (blend > 0.005f) {
                    drawRect(brush = bgBrush, alpha = blend)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // Khối nội dung trung tâm (Logo + vòng quang học đồng tâm tuyệt đối + Tenli OneView + "Nhìn xa hơn, hiểu sâu hơn")
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.space24)
                .graphicsLayer {
                    translationY = -20.dp.toPx()
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Neo cố định để đo chính xác vị trí đích của logo trong Window (không áp dụng animation translation lên node này)
            Box(
                modifier = Modifier
                    .size(104.dp)
                    .onGloballyPositioned { coords ->
                        val center = coords.boundsInWindow().center
                        targetLogoCenterX = center.x
                        targetLogoCenterY = center.y
                    },
                contentAlignment = Alignment.Center
            ) {
                // Logo + vầng sáng radial + sóng mở rộng chân trời AI + vòng định vị quang học đồng tâm 100%,
                // khởi phát ở đúng tâm logo của splash tĩnh và trượt mượt lên vị trí đích.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val remain = 1f - logoMoveProgress.value
                            val metrics = currentHandoffMetricsState.value
                            val startX = metrics?.iconCenterX ?: overlayCenterX
                            val startY = metrics?.iconCenterY ?: overlayCenterY
                            if (!targetLogoCenterX.isNaN() && !targetLogoCenterY.isNaN() &&
                                !startX.isNaN() && !startY.isNaN()
                            ) {
                                translationX = (startX - targetLogoCenterX) * remain
                                translationY = (startY - targetLogoCenterY) * remain
                            }
                        }
                        .drawBehind {
                            val center = Offset(size.width * 0.5f, size.height * 0.5f)

                            // 1. Vầng sáng bầu khí quyển (Ambient AI Glow)
                            val pulse = auraPulse.value
                            if (pulse > 0.01f) {
                                val auraRadius = (138.dp + 54.dp * pulse).toPx()
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = if (isDark) {
                                            listOf(
                                                BrandPrimary.copy(alpha = 0.30f * pulse),
                                                SplashSkyGlow.copy(alpha = 0.13f * pulse),
                                                Color.Transparent
                                            )
                                        } else {
                                            listOf(
                                                SplashSkyGlow.copy(alpha = 0.20f * pulse),
                                                BrandPrimary.copy(alpha = 0.08f * pulse),
                                                Color.Transparent
                                            )
                                        },
                                        center = center,
                                        radius = auraRadius
                                    ),
                                    radius = auraRadius,
                                    center = center
                                )
                            }

                            // 2. Hai vòng sóng chân trời lan tỏa từ đúng tâm logo ("Nhìn xa hơn")
                            fun drawHorizonRipple(progress: Float, endDp: Float, strokeDp: Float) {
                                if (progress <= 0.005f || progress >= 0.995f) return
                                val startR = 54.dp.toPx()
                                val endR = endDp.dp.toPx()
                                val r = startR + (endR - startR) * progress
                                val fade = (1f - progress) * (1f - progress)
                                drawCircle(
                                    color = primaryAccent.copy(alpha = (if (isDark) 0.36f else 0.24f) * fade),
                                    radius = r,
                                    center = center,
                                    style = Stroke(width = strokeDp.dp.toPx() * (1f - 0.4f * progress))
                                )
                            }
                            drawHorizonRipple(ripple1.value, endDp = 178f, strokeDp = 2.0f)
                            drawHorizonRipple(ripple2.value, endDp = 228f, strokeDp = 1.4f)

                            // 3. Vòng định vị quang học AI Vision xoay mượt quanh logo
                            val sweep = ringSweep.value
                            if (sweep > 0.01f) {
                                val ringRadius = 64.dp.toPx()
                                val topLeft = Offset(center.x - ringRadius, center.y - ringRadius)
                                val arcSize = Size(ringRadius * 2f, ringRadius * 2f)
                                val rot = ringRotation.value
                                val ringAlpha = (if (isDark) 0.58f else 0.44f) * sweep

                                drawCircle(
                                    color = primaryAccent.copy(alpha = (if (isDark) 0.15f else 0.11f) * sweep),
                                    radius = ringRadius,
                                    center = center,
                                    style = Stroke(width = 1.dp.toPx())
                                )

                                drawArc(
                                    brush = Brush.sweepGradient(
                                        colors = listOf(Color.Transparent, SplashSkyGlow, BrandPrimary),
                                        center = center
                                    ),
                                    startAngle = rot,
                                    sweepAngle = 115f * sweep,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    alpha = ringAlpha,
                                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                                )
                                drawArc(
                                    brush = Brush.sweepGradient(
                                        colors = listOf(Color.Transparent, BrandPrimary, SplashSkyGlow),
                                        center = center
                                    ),
                                    startAngle = rot + 180f,
                                    sweepAngle = 115f * sweep,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    alpha = ringAlpha * 0.85f,
                                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }

                            // 4. Nền tròn mềm sau logo hiện dần khi logo trượt tới vị trí đích (không cắt viền logo lúc scale)
                            val backdrop = logoBackdropAlpha.value
                            if (backdrop > 0.005f) {
                                drawCircle(
                                    color = if (isDark) {
                                        Color.White.copy(alpha = 0.05f * backdrop)
                                    } else {
                                        Color.White.copy(alpha = 0.85f * backdrop)
                                    },
                                    radius = 48.dp.toPx(),
                                    center = center
                                )
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.logo_pwa),
                        contentDescription = "Tenli OneView",
                        modifier = Modifier
                            .size(SplashLogoSize)
                            .graphicsLayer {
                                val move = logoMoveProgress.value
                                val metrics = currentHandoffMetricsState.value
                                val startScale = if (metrics != null && metrics.logoSizePx > 0f && targetLogoSizePx > 0f) {
                                    (metrics.logoSizePx / targetLogoSizePx).coerceIn(0.65f, 1.8f)
                                } else {
                                    1f
                                }
                                val s = startScale + (1f - startScale) * move
                                scaleX = s
                                scaleY = s
                            }
                    )
                }
            }

            Spacer(modifier = Modifier.height(spacing.space24))

            // Tên thương hiệu "Tenli OneView" trượt lên & hội tụ sắc nét
            Text(
                text = brandTitle,
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 29.sp,
                    letterSpacing = (-0.4).sp
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer {
                    val p = brandProgress.value
                    alpha = p
                    translationY = (1f - p) * 16.dp.toPx()
                    val s = 0.96f + 0.04f * p
                    scaleX = s
                    scaleY = s
                }
            )

            Spacer(modifier = Modifier.height(spacing.space12))

            // Đường sáng quang học bung từ giữa ra hai bên
            Canvas(
                modifier = Modifier
                    .width(56.dp)
                    .height(2.5.dp)
            ) {
                val p = dividerProgress.value
                if (p > 0.01f) {
                    val halfW = (size.width * 0.5f) * p
                    val cx = size.width * 0.5f
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, SplashSkyGlow, BrandPrimary, Color.Transparent),
                            startX = cx - halfW,
                            endX = cx + halfW
                        ),
                        start = Offset(cx - halfW, size.height * 0.5f),
                        end = Offset(cx + halfW, size.height * 0.5f),
                        strokeWidth = size.height,
                        cap = StrokeCap.Round
                    )
                }
            }

            Spacer(modifier = Modifier.height(spacing.space14))

            // Thông điệp 2 nhịp: "Nhìn xa hơn," -> "hiểu sâu hơn" kèm vệt sáng lướt tinh tế
            Box(contentAlignment = Alignment.Center) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = sloganFirst,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.25.sp
                        ),
                        color = colors.textSubtle,
                        modifier = Modifier.graphicsLayer {
                            val p = sloganPart1.value
                            alpha = p
                            translationY = (1f - p) * 12.dp.toPx()
                        }
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = sloganSecond,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.25.sp
                        ),
                        color = secondaryAccent,
                        modifier = Modifier.graphicsLayer {
                            val p = sloganPart2.value
                            alpha = p
                            translationY = (1f - p) * 12.dp.toPx()
                        }
                    )
                }

                // Vệt ánh sáng lướt ngang nhẹ qua slogan tạo hiệu ứng cao cấp
                Canvas(
                    modifier = Modifier
                        .width(230.dp)
                        .height(26.dp)
                ) {
                    val sp = sheenProgress.value
                    if (sp > -0.3f && sp < 1.3f) {
                        val bandW = size.width * 0.32f
                        val centerX = sp * size.width
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = if (isDark) 0.18f else 0.55f),
                                    Color.Transparent
                                ),
                                startX = centerX - bandW,
                                endX = centerX + bandW
                            ),
                            topLeft = Offset(centerX - bandW, 0f),
                            size = Size(bandW * 2f, size.height)
                        )
                    }
                }
            }
        }

        // Chân trang tinh gọn đồng bộ phong cách Tenli ("🇻🇳 MAKE IN VIETNAM")
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = spacing.space24)
                .graphicsLayer { alpha = footerAlpha.value * 0.72f },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(text = "🇻🇳", style = MaterialTheme.typography.bodyMedium)
            Spacer(modifier = Modifier.width(spacing.space6))
            Text(
                text = "MAKE IN VIETNAM",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.2.sp
                ),
                color = colors.textSubtle
            )
        }
    }
}
