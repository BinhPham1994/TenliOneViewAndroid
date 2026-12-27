package com.tenli.oneview.ui.component

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.State
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.tenli.oneview.data.local.UserPermissionManager
import com.tenli.oneview.data.local.UserPermissionState
import com.tenli.oneview.data.local.UserSession
import com.tenli.oneview.model.network.AIServiceModel
import com.tenli.oneview.model.network.CameraModel
import com.tenli.oneview.model.network.EventData
import com.tenli.oneview.ui.features.home.TimeFilter
import com.tenli.oneview.ui.features.home.findAllBoxes
import com.tenli.oneview.ui.theme.BrandAccent
import com.tenli.oneview.ui.theme.BrandContainer
import com.tenli.oneview.ui.theme.BrandPrimary
import com.tenli.oneview.ui.theme.ErrorRed
import com.tenli.oneview.ui.theme.LocalAppColors
import com.tenli.oneview.ui.theme.LucideIcons
import com.tenli.oneview.ui.theme.SuccessGreen
import com.tenli.oneview.ui.theme.SuccessGreenDeep
import com.tenli.oneview.ui.theme.VioletAccent
import com.tenli.oneview.ui.theme.WarningOrange
import com.tenli.oneview.ui.theme.appColors
import com.tenli.oneview.ui.theme.spacing
import com.tenli.oneview.ui.utils.AiModuleOption
import com.tenli.oneview.ui.utils.AiTypeHelper
import com.tenli.oneview.ui.utils.LocaleManager
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JavaTextStyle
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

// =====================================================================================
// Popup thông báo phía trên màn hình
// =====================================================================================

/**
 * Phân loại màu nền Popup Top đồng bộ 100% với `src/assets/styles/notifications.css` (lines 176-230) trên PWA:
 * 1. ERROR (Đỏ): #EF4444 (.ant-message-error)
 * 2. WARNING (Cam): #C94A08 (.ant-message-warning)
 * 3. SUCCESS (Xanh lá): #15803D (.ant-message-success)
 * 4. INFO (Xanh dương / Mặc định): #0980EE (.ant-message-info)
 */
enum class MobileTopPopupType(
    val bgColor: Color,
    val shadowColor: Color
) {
    ERROR(
        bgColor = ErrorRed,
        shadowColor = ErrorRed.copy(alpha = 0.45f)
    ),
    WARNING(
        bgColor = PopupWarningBg,
        shadowColor = PopupWarningBg.copy(alpha = 0.50f)
    ),
    SUCCESS(
        bgColor = SuccessGreenDeep,
        shadowColor = SuccessGreenDeep.copy(alpha = 0.50f)
    ),
    INFO(
        bgColor = BrandAccent,
        shadowColor = BrandAccent.copy(alpha = 0.45f)
    )
}

data class MobileTopPopupMessage(
    val id: Long = System.nanoTime(),
    val text: String,
    val type: MobileTopPopupType = MobileTopPopupType.INFO,
    val durationMs: Long = 2600L
)

object MobileTopPopupManager {
    private val _currentMessage = MutableStateFlow<MobileTopPopupMessage?>(null)
    val currentMessage: StateFlow<MobileTopPopupMessage?> = _currentMessage.asStateFlow()

    @Volatile
    private var lastErrorShownAtMs: Long = 0L
    @Volatile
    private var lastErrorText: String = ""
    private const val ERROR_DEDUP_WINDOW_MS = 2500L

    fun show(
        text: String,
        type: MobileTopPopupType = MobileTopPopupType.INFO,
        durationMs: Long = 2600L
    ) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val now = System.currentTimeMillis()
        if (type == MobileTopPopupType.ERROR) {
            val active = _currentMessage.value
            if (active != null &&
                active.type == MobileTopPopupType.ERROR &&
                lastErrorText == trimmed &&
                now - lastErrorShownAtMs < ERROR_DEDUP_WINDOW_MS
            ) {
                return
            }
            lastErrorShownAtMs = now
            lastErrorText = trimmed
        }
        _currentMessage.value = MobileTopPopupMessage(
            id = System.nanoTime(),
            text = trimmed,
            type = type,
            durationMs = durationMs
        )
    }

    fun error(text: String, durationMs: Long = 3000L) {
        show(text = text, type = MobileTopPopupType.ERROR, durationMs = durationMs)
    }

    fun warning(text: String, durationMs: Long = 2600L) {
        show(text = text, type = MobileTopPopupType.WARNING, durationMs = durationMs)
    }

    fun success(text: String, durationMs: Long = 2600L) {
        show(text = text, type = MobileTopPopupType.SUCCESS, durationMs = durationMs)
    }

    fun info(text: String, durationMs: Long = 2600L) {
        show(text = text, type = MobileTopPopupType.INFO, durationMs = durationMs)
    }

    fun dismiss() {
        _currentMessage.value = null
    }

    /** Đóng popup nếu đang hiển thị lỗi (giữ nguyên thông báo thành công như sau khi đổi mật khẩu). */
    fun dismissIfError() {
        if (_currentMessage.value?.type == MobileTopPopupType.ERROR) {
            _currentMessage.value = null
        }
    }
}

@Composable
fun MobileTopPopupHost(
    modifier: Modifier = Modifier
) {
    val activeMessage by MobileTopPopupManager.currentMessage.collectAsStateWithLifecycle()
    // Giữ message cuối để còn hiển thị trong lúc animation thoát (holder thường, không phải state → không gây recompose thêm)
    val lastRendered = remember { arrayOfNulls<MobileTopPopupMessage>(1) }
    activeMessage?.let { lastRendered[0] = it }

    LaunchedEffect(activeMessage?.id) {
        val current = activeMessage ?: return@LaunchedEffect
        delay(current.durationMs)
        if (MobileTopPopupManager.currentMessage.value?.id == current.id) {
            MobileTopPopupManager.dismiss()
        }
    }

    val spacing = MaterialTheme.spacing
    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = spacing.space8, start = spacing.space16, end = spacing.space16),
        contentAlignment = Alignment.TopCenter
    ) {
        AnimatedVisibility(
            visible = activeMessage != null,
            enter = PopupEnterTransition,
            exit = PopupExitTransition
        ) {
            val msg = activeMessage ?: lastRendered[0]
            if (msg != null) {
                MobileTopPopupCard(msg)
            }
        }
    }
}

@Composable
private fun MobileTopPopupCard(msg: MobileTopPopupMessage) {
    val spacing = MaterialTheme.spacing
    val contentColor = MaterialTheme.appColors.onAccent
    val shape = remember(spacing.radiusCompact) { RoundedCornerShape(spacing.radiusCompact) }
    Row(
        modifier = Modifier
            .widthIn(max = spacing.dialogMaxWidth)
            .shadow(
                elevation = spacing.space10,
                shape = shape,
                ambientColor = msg.type.shadowColor,
                spotColor = msg.type.shadowColor
            )
            .clip(shape)
            .background(msg.type.bgColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { MobileTopPopupManager.dismiss() }
            )
            .padding(horizontal = spacing.space18, vertical = spacing.space8),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.space10)
    ) {
        MobileTopPopupFilledIcon(
            type = msg.type,
            circleColor = contentColor,
            cutoutColor = msg.type.bgColor
        )

        Text(
            text = msg.text,
            color = contentColor,
            style = MaterialTheme.typography.bodySmall.merge(PopupTextStyle),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MobileTopPopupFilledIcon(
    type: MobileTopPopupType,
    circleColor: Color,
    cutoutColor: Color
) {
    Spacer(
        modifier = Modifier
            .size(MaterialTheme.spacing.iconSmall)
            .drawWithCache {
                val w = size.width
                val h = size.height
                val radius = minOf(w, h) / 2f
                val strokeW = w * 0.12f
                val center = Offset(w / 2f, h / 2f)
                val checkPath = if (type == MobileTopPopupType.SUCCESS) {
                    Path().apply {
                        moveTo(w * 0.29f, h * 0.52f)
                        lineTo(w * 0.44f, h * 0.67f)
                        lineTo(w * 0.72f, h * 0.36f)
                    }
                } else {
                    null
                }
                val checkStroke = if (type == MobileTopPopupType.SUCCESS) {
                    Stroke(
                        width = strokeW,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                } else {
                    null
                }
                val dotRadius = strokeW * 0.58f
                val warnStart = Offset(w * 0.5f, h * 0.28f)
                val warnEnd = Offset(w * 0.5f, h * 0.55f)
                val warnDot = Offset(w * 0.5f, h * 0.72f)
                val errTopLeft = Offset(w * 0.35f, h * 0.35f)
                val errBottomRight = Offset(w * 0.65f, h * 0.65f)
                val errTopRight = Offset(w * 0.65f, h * 0.35f)
                val errBottomLeft = Offset(w * 0.35f, h * 0.65f)
                val infoDot = Offset(w * 0.5f, h * 0.30f)
                val infoStart = Offset(w * 0.5f, h * 0.47f)
                val infoEnd = Offset(w * 0.5f, h * 0.72f)

                onDrawBehind {
                    // Solid white circle matching `.ant-message-custom-content .anticon svg { fill: #ffffff }`
                    drawCircle(
                        color = circleColor,
                        radius = radius,
                        center = center
                    )

                    when (type) {
                        MobileTopPopupType.SUCCESS -> {
                            if (checkPath != null && checkStroke != null) {
                                drawPath(
                                    path = checkPath,
                                    color = cutoutColor,
                                    style = checkStroke
                                )
                            }
                        }

                        MobileTopPopupType.WARNING -> {
                            drawLine(
                                color = cutoutColor,
                                start = warnStart,
                                end = warnEnd,
                                strokeWidth = strokeW,
                                cap = StrokeCap.Round
                            )
                            drawCircle(
                                color = cutoutColor,
                                radius = dotRadius,
                                center = warnDot
                            )
                        }

                        MobileTopPopupType.ERROR -> {
                            drawLine(
                                color = cutoutColor,
                                start = errTopLeft,
                                end = errBottomRight,
                                strokeWidth = strokeW,
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = cutoutColor,
                                start = errTopRight,
                                end = errBottomLeft,
                                strokeWidth = strokeW,
                                cap = StrokeCap.Round
                            )
                        }

                        MobileTopPopupType.INFO -> {
                            drawCircle(
                                color = cutoutColor,
                                radius = dotRadius,
                                center = infoDot
                            )
                            drawLine(
                                color = cutoutColor,
                                start = infoStart,
                                end = infoEnd,
                                strokeWidth = strokeW,
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }
            }
    )
}

