package com.tenli.oneview.ui.features.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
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
import kotlinx.coroutines.launch

private val SplashEaseOutExpo = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
private val SplashExitEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

private val SplashSkyGlow = Color(0xFF38BDF8)
private val SplashIndigoGlow = Color(0xFF1D4ED8)
private val SplashDarkBgTop = Color(0xFF070E1D)
private val SplashDarkBgMid = Color(0xFF0B162C)
private val SplashDarkBgBottom = Color(0xFF081020)
private val SplashLightBgTop = Color(0xFFFFFFFF)
private val SplashLightBgMid = Color(0xFFF6FAFF)
private val SplashLightBgBottom = Color(0xFFEDF4FF)

private const val SPLASH_HOLD_DURATION_MS = 460L
private const val SPLASH_EXIT_DURATION_MS = 420

/**
 * Màn hình Splash động với hiệu ứng thấu kính AI Vision, sóng lan tỏa, tiêu đề "Tenli OneView"
 * và thông điệp hai nhịp **"Nhìn xa hơn, hiểu sâu hơn"**.
 *
 * Chạy phủ lên trên màn hình chính đang tự pre-warm phía dưới nên khi hiệu ứng kết thúc sẽ chuyển cảnh
 * mượt mà tức thì, không chớp trắng hay khựng khung hình.
 */
@Composable
fun TenliSplashOverlay(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val isDark = colors.isDark
    val isEn = rememberIsEnglish()
    val currentOnFinished by rememberUpdatedState(onFinished)

    // Các kênh hoạt ảnh tách rời để biên đạo nhịp nhàng ở 60/120Hz (đọc trong graphicsLayer / Canvas => 0 recomposition mỗi frame)
    val logoScale = remember { Animatable(0.74f) }
    val logoAlpha = remember { Animatable(0f) }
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
        coroutineScope {
            // Nhịp 1 (0ms): Logo bật nét vào tâm + vòng thấu kính AI quét khóa nét + vầng sáng thở
            launch {
                logoAlpha.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
            }
            launch {
                logoScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessLow
                    )
                )
            }
            launch {
                auraPulse.animateTo(1f, tween(760, easing = SplashEaseOutExpo))
            }
            launch {
                ringSweep.animateTo(1f, tween(680, easing = SplashEaseOutExpo))
            }
            launch {
                ringRotation.animateTo(110f, tween(1350, easing = SplashEaseOutExpo))
            }
            launch {
                delay(180L)
                ripple1.animateTo(1f, tween(1150, easing = SplashEaseOutExpo))
            }
            launch {
                delay(420L)
                ripple2.animateTo(1f, tween(1150, easing = SplashEaseOutExpo))
            }

            // Nhịp 2 (320ms): Hiện thương hiệu "Tenli OneView" + đường sáng mảnh
            launch {
                delay(300L)
                brandProgress.animateTo(1f, tween(520, easing = SplashEaseOutExpo))
            }
            launch {
                delay(520L)
                dividerProgress.animateTo(1f, tween(460, easing = SplashEaseOutExpo))
            }
            launch {
                delay(540L)
                footerAlpha.animateTo(1f, tween(460, easing = FastOutSlowInEasing))
            }

            // Nhịp 3 (680ms & 940ms): Hai nhịp thông điệp "Nhìn xa hơn," -> "hiểu sâu hơn" + vệt sáng lướt qua
            launch {
                delay(660L)
                sloganPart1.animateTo(1f, tween(480, easing = SplashEaseOutExpo))
            }
            launch {
                delay(920L)
                sloganPart2.animateTo(1f, tween(500, easing = SplashEaseOutExpo))
            }
            launch {
                delay(1080L)
                sheenProgress.animateTo(1.35f, tween(680, easing = LinearEasing))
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
            .background(bgBrush),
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
            // Logo tròn + vầng sáng radial + sóng mở rộng chân trời AI + vòng định vị quang học đồng tâm 100%
            Box(
                modifier = Modifier
                    .size(104.dp)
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
                    }
                    .graphicsLayer {
                        val s = logoScale.value
                        scaleX = s
                        scaleY = s
                        alpha = logoAlpha.value
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .background(
                            if (isDark) Color.White.copy(alpha = 0.05f)
                            else Color.White.copy(alpha = 0.85f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.logo_pwa),
                        contentDescription = "Tenli OneView",
                        modifier = Modifier.size(86.dp)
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
