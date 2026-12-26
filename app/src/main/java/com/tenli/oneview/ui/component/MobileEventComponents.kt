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
import com.tenli.oneview.ui.navigation.LocalAnimatedVisibilityScope
import com.tenli.oneview.ui.navigation.LocalSharedTransitionScope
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
// Hằng số dùng chung trong file
// =====================================================================================

private val UUID_REGEX = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")

/** Màu nền popup cảnh báo (.ant-message-warning #C94A08) – palette chưa có tông cam cháy này. */
private val PopupWarningBg = Color(0xFFC94A08)

/** Nền thẻ sự kiện đang được chọn trong Dark mode (#1E3A5F). Light mode dùng [BrandContainer]. */
private val SelectedCardBgDark = Color(0xFF1E3A5F)

/** Bóng chữ nhẹ trên popup màu (giữ độ đọc tốt trên nền đỏ/cam/xanh) */
private val PopupTextStyle = TextStyle(
    fontWeight = FontWeight.SemiBold,
    letterSpacing = 0.2.sp,
    shadow = Shadow(color = Color.Black.copy(alpha = 0.20f), offset = Offset(0f, 2f), blurRadius = 4f)
)

/** Gradient tối phía dưới thẻ Grid để chữ trắng luôn đọc được trên ảnh (tạo 1 lần, dùng lại cho mọi item). */
private val GridBottomScrimBrush = Brush.verticalGradient(
    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.5f), Color.Black.copy(alpha = 0.9f))
)

/** Độ rộng ảnh thumbnail ở chế độ List (theo thiết kế @365dp, nhân với hệ số co giãn màn hình). */
private val ListThumbnailBaseWidth = 156.dp
private const val THUMBNAIL_ASPECT_RATIO = 16f / 9f

/** Ảnh crop khuôn mặt trên thẻ Grid: tỉ lệ 4:5, co giãn cân đối theo chiều cao thẻ (~42% chiều cao khả dụng, giới hạn 44..80dp). */
private const val FACE_CROP_ASPECT_RATIO = 4f / 5f
private const val FACE_CROP_HEIGHT_FRACTION = 0.42f
private val FaceCropMinHeight = 44.dp
private val FaceCropMaxHeight = 80.dp
private const val FACE_CROP_REQUEST_WIDTH_PX = 160
private const val FACE_CROP_REQUEST_HEIGHT_PX = 200

/** Kích thước decode ảnh (px) – giới hạn để tiết kiệm RAM trong list dài */
private const val LIST_THUMB_WIDTH_PX = 420
private const val LIST_THUMB_HEIGHT_PX = 236
private const val GRID_IMAGE_WIDTH_PX = 800
private const val GRID_IMAGE_HEIGHT_PX = 450

/** Độ dày khung bounding box (px) vẽ trên ảnh Grid */
private const val BOUNDING_BOX_STROKE_PX = 3.5f
private val BoundingBoxStroke = Stroke(width = BOUNDING_BOX_STROKE_PX)

/** Chuỗi số 2 chữ số (00..59) tính sẵn cho bộ chọn giờ/phút (tránh String.format khi cuộn) */
private val TwoDigitNumbers = Array(60) { it.toString().padStart(2, '0') }

/** Số dòng tối đa hiển thị trong dropdown trước khi phải cuộn */
private const val DROPDOWN_MAX_VISIBLE_ITEMS = 6

// --- Animation overlay (scrim fade trước, sheet trượt lên sau) ---
private val OverlayEnterEasing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
private val OverlayExitEasing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
private val ScrimEnterTransition: EnterTransition = fadeIn(animationSpec = tween(durationMillis = 200))
private val ScrimExitTransition: ExitTransition = fadeOut(animationSpec = tween(durationMillis = 260))
private val SheetEnterTransition: EnterTransition = slideInVertically(
    initialOffsetY = { fullHeight -> fullHeight },
    animationSpec = tween(durationMillis = 360, easing = OverlayEnterEasing)
)
private val SheetExitTransition: ExitTransition = slideOutVertically(
    targetOffsetY = { fullHeight -> fullHeight },
    animationSpec = tween(durationMillis = 300, easing = OverlayExitEasing)
)
private const val SCRIM_LEAD_MS = 130L
private const val SHEET_EXIT_LEAD_MS = 80L
private const val SCRIM_EXIT_MS = 280L

// --- Animation popup top ---
private val PopupEnterTransition: EnterTransition = slideInVertically(
    initialOffsetY = { -it / 2 },
    animationSpec = tween(durationMillis = 200, easing = OverlayEnterEasing)
) + scaleIn(
    initialScale = 0.96f,
    animationSpec = tween(durationMillis = 200, easing = OverlayEnterEasing)
) + fadeIn(animationSpec = tween(durationMillis = 160))
private val PopupExitTransition: ExitTransition = slideOutVertically(
    targetOffsetY = { -it / 2 },
    animationSpec = tween(durationMillis = 170)
) + scaleOut(
    targetScale = 0.96f,
    animationSpec = tween(durationMillis = 170)
) + fadeOut(animationSpec = tween(durationMillis = 150))

// --- Định dạng thời gian (java.time: thread-safe, tạo 1 lần) ---
private val TimeSecondsFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")
private val HourMinuteFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val DayMonthYearFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

private fun formatMillis(millis: Long, formatter: DateTimeFormatter): String =
    formatter.format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))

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

// =====================================================================================
// Overlay toàn màn hình (bottom sheet / dialog tùy biến)
// =====================================================================================

private class MobileOverlayEntry(
    val key: Any,
    var dismissible: Boolean,
    var onDismissRequest: () -> Unit,
    var content: @Composable () -> Unit
) {
    var isScrimVisible by mutableStateOf(false)
    var isSheetVisible by mutableStateOf(false)
    var isClosing by mutableStateOf(false)
}

class MobileOverlayHostState {
    private val entries = mutableStateListOf<MobileOverlayEntry>()

    fun show(
        key: Any,
        dismissible: Boolean = true,
        onDismissRequest: () -> Unit = {},
        content: @Composable () -> Unit
    ) {
        val idx = entries.indexOfFirst { it.key == key }
        if (idx >= 0) {
            entries[idx].dismissible = dismissible
            entries[idx].onDismissRequest = onDismissRequest
            entries[idx].content = content
            entries[idx].isClosing = false
            entries[idx].isScrimVisible = true
            entries[idx].isSheetVisible = true
        } else {
            entries.add(MobileOverlayEntry(key, dismissible, onDismissRequest, content))
        }
    }

    fun hide(key: Any) {
        val idx = entries.indexOfFirst { it.key == key }
        if (idx >= 0) {
            entries[idx].isClosing = true
            entries[idx].isSheetVisible = false
        }
    }

    val hasOverlays: Boolean
        get() = entries.isNotEmpty()

    @Composable
    fun Content() {
        entries.forEach { entry ->
            androidx.compose.runtime.key(entry.key) {
                LaunchedEffect(entry.key, entry.isClosing) {
                    if (!entry.isClosing) {
                        // Hiển thị lớp nền tối trước, sau đó mới trượt Bottom Sheet từ dưới lên
                        entry.isScrimVisible = true
                        delay(SCRIM_LEAD_MS)
                        if (!entry.isClosing) {
                            entry.isSheetVisible = true
                        }
                    } else {
                        // Khi đóng: trượt Bottom Sheet xuống trước một nhịp rồi làm mờ dần nền tối
                        entry.isSheetVisible = false
                        delay(SHEET_EXIT_LEAD_MS)
                        entry.isScrimVisible = false
                        delay(SCRIM_EXIT_MS)
                        entries.remove(entry)
                    }
                }

                OverlayLayers(
                    isScrimVisible = entry.isScrimVisible,
                    isSheetVisible = entry.isSheetVisible,
                    dismissible = entry.dismissible,
                    onDismissRequest = entry.onDismissRequest,
                    content = entry.content
                )
            }
        }
    }
}

/**
 * Lớp nền mờ (fade) + nội dung sheet (trượt từ dưới lên + hỗ trợ vuốt từ trên xuống để đóng khi [dismissible] = true) –
 * dùng chung cho host và chế độ fallback.
 */
@Composable
private fun OverlayLayers(
    isScrimVisible: Boolean,
    isSheetVisible: Boolean,
    dismissible: Boolean = true,
    onDismissRequest: () -> Unit = {},
    content: @Composable () -> Unit
) {
    val scrimColor = MaterialTheme.appColors.scrim
    val density = LocalDensity.current
    val dismissThresholdPx = remember(density) { with(density) { 68.dp.toPx() } }
    val dismissVelocityPx = remember(density) { with(density) { 420.dp.toPx() } }
    val scope = rememberCoroutineScope()
    val currentOnDismiss by rememberUpdatedState(onDismissRequest)

    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var isDismissedBySwipe by remember { mutableStateOf(false) }
    var reboundJob by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(isSheetVisible) {
        if (isSheetVisible) {
            reboundJob?.cancel()
            reboundJob = null
            dragOffsetY = 0f
            isDragging = false
            isDismissedBySwipe = false
        }
    }

    val finishDrag: (Float) -> Unit = remember(scope, dismissThresholdPx, dismissVelocityPx) {
        { velocityY ->
            isDragging = false
            val shouldDismiss =
                dragOffsetY >= dismissThresholdPx ||
                    (dragOffsetY > 12f && velocityY >= dismissVelocityPx)
            if (shouldDismiss && !isDismissedBySwipe) {
                reboundJob?.cancel()
                reboundJob = null
                isDismissedBySwipe = true
                currentOnDismiss()
            } else if (dragOffsetY > 0f && !isDismissedBySwipe) {
                val startOffset = dragOffsetY
                reboundJob?.cancel()
                reboundJob = scope.launch {
                    animate(
                        initialValue = startOffset,
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
                    ) { value, _ ->
                        if (!isDragging && !isDismissedBySwipe) {
                            dragOffsetY = value
                        }
                    }
                }
            }
        }
    }

    val nestedScrollConnection = remember(finishDrag) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && dragOffsetY > 0f && available.y < 0f) {
                    reboundJob?.cancel()
                    val consumedY = maxOf(available.y, -dragOffsetY)
                    dragOffsetY = (dragOffsetY + consumedY).coerceAtLeast(0f)
                    return Offset(0f, consumedY)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f && !isDismissedBySwipe) {
                    reboundJob?.cancel()
                    isDragging = true
                    dragOffsetY = (dragOffsetY + available.y).coerceAtLeast(0f)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (dragOffsetY > 0f) {
                    finishDrag(available.y)
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    AnimatedVisibility(
        visible = isScrimVisible,
        enter = ScrimEnterTransition,
        exit = ScrimExitTransition
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = (1f - (dragOffsetY / (dismissThresholdPx * 3.5f))).coerceIn(0.25f, 1f)
                }
                .background(scrimColor)
        )
    }
    AnimatedVisibility(
        visible = isSheetVisible,
        enter = SheetEnterTransition,
        exit = SheetExitTransition
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (dismissible) {
                        Modifier
                            .nestedScroll(nestedScrollConnection)
                            .pointerInput(Unit) {
                                val velocityTracker = VelocityTracker()
                                detectVerticalDragGestures(
                                    onDragStart = {
                                        reboundJob?.cancel()
                                        velocityTracker.resetTracking()
                                        isDragging = true
                                    },
                                    onVerticalDrag = { change, dragAmount ->
                                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                                        if ((dragAmount > 0f || dragOffsetY > 0f) && !isDismissedBySwipe) {
                                            change.consume()
                                            isDragging = true
                                            dragOffsetY = (dragOffsetY + dragAmount).coerceAtLeast(0f)
                                        }
                                    },
                                    onDragEnd = {
                                        val velocityY = velocityTracker.calculateVelocity().y
                                        finishDrag(velocityY)
                                    },
                                    onDragCancel = {
                                        finishDrag(0f)
                                    }
                                )
                            }
                            .graphicsLayer {
                                translationY = dragOffsetY
                            }
                    } else {
                        Modifier
                    }
                )
        ) {
            content()
        }
    }
}

val LocalMobileOverlayHost = staticCompositionLocalOf<MobileOverlayHostState?> { null }

@Composable
fun MobileFullScreenOverlay(
    onDismissRequest: () -> Unit,
    dismissible: Boolean = true,
    content: @Composable () -> Unit
) {
    val host = LocalMobileOverlayHost.current
    val currentOnDismiss by rememberUpdatedState(onDismissRequest)
    val currentDismissible by rememberUpdatedState(dismissible)
    val currentContentState = rememberUpdatedState(content)
    val key = remember { Any() }

    androidx.activity.compose.BackHandler(enabled = true) {
        if (currentDismissible) {
            currentOnDismiss()
        }
    }

    if (host != null) {
        DisposableEffect(host, key, dismissible) {
            host.show(
                key = key,
                dismissible = dismissible,
                onDismissRequest = {
                    if (currentDismissible) {
                        currentOnDismiss()
                    }
                },
                content = {
                    currentContentState.value.invoke()
                }
            )
            onDispose {
                host.hide(key)
            }
        }
    } else {
        var isScrimVisible by remember { mutableStateOf(false) }
        var isSheetVisible by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            isScrimVisible = true
            delay(SCRIM_LEAD_MS)
            isSheetVisible = true
        }
        Box(modifier = Modifier.fillMaxSize()) {
            OverlayLayers(
                isScrimVisible = isScrimVisible,
                isSheetVisible = isSheetVisible,
                dismissible = dismissible,
                onDismissRequest = {
                    if (currentDismissible) {
                        currentOnDismiss()
                    }
                },
                content = content
            )
        }
    }
}

fun isUuidString(value: String?): Boolean {
    if (value.isNullOrBlank()) return false
    return UUID_REGEX.matches(value.trim())
}

// =====================================================================================
// Theme / ngôn ngữ
// =====================================================================================

/**
 * Trạng thái Dark mode hiện tại của app (đã tính theo cài đặt người dùng + hệ thống trong [com.tenli.oneview.ui.theme.TenliAIoTTheme]).
 * Đọc trực tiếp từ CompositionLocal nên không phát sinh thêm flow collector mỗi lần gọi.
 */
@Composable
@ReadOnlyComposable
fun rememberIsDarkTheme(): Boolean = LocalAppColors.current.isDark

/**
 * Ngôn ngữ hiện tại có phải tiếng Anh không – được cung cấp 1 lần ở gốc cây UI bởi [ProvideAppLanguage].
 * `null` = chưa có provider (khi đó [rememberIsEnglish] tự collect flow như cũ).
 */
val LocalIsEnglish = staticCompositionLocalOf<Boolean?> { null }

/**
 * Thu thập [LocaleManager.languageFlow] DUY NHẤT 1 lần và cung cấp cho toàn bộ cây con qua [LocalIsEnglish].
 * Nên bọc ở gốc UI (MainActivity: `TenliAIoTTheme { ProvideAppLanguage { ... } }`) để mọi item trong list
 * gọi [rememberIsEnglish] chỉ còn là 1 lần đọc CompositionLocal (không tạo coroutine/collector riêng).
 */
@Composable
fun ProvideAppLanguage(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val langCode by LocaleManager.languageFlow.collectAsStateWithLifecycle(
        initialValue = remember(context) { LocaleManager.getLocale(context) }
    )
    CompositionLocalProvider(LocalIsEnglish provides langCode.startsWith("en"), content = content)
}

@Composable
fun rememberIsEnglish(): Boolean {
    LocalIsEnglish.current?.let { return it }
    // Fallback khi chưa bọc ProvideAppLanguage: tự collect flow (giữ hành vi cũ)
    val context = LocalContext.current
    val langCode by LocaleManager.languageFlow.collectAsStateWithLifecycle(
        initialValue = remember(context) { LocaleManager.getLocale(context) }
    )
    return langCode.startsWith("en")
}

// =====================================================================================
// Top bar
// =====================================================================================

/**
 * Top bar matching `.mobile-top-bar` in `mobile.css`
 */
@Composable
fun MobileTopBar(
    title: String,
    leftAction: @Composable (() -> Unit)? = null,
    rightAction: @Composable (() -> Unit)? = null,
    endReservedWidth: Dp = MaterialTheme.spacing.iconButtonLarge
) {
    val spacing = MaterialTheme.spacing
    val colors = MaterialTheme.appColors

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(spacing.touchTarget)
            .background(colors.pageBg)
            .padding(horizontal = spacing.space10),
        contentAlignment = Alignment.Center
    ) {
        if (leftAction != null) {
            Box(modifier = Modifier.align(Alignment.CenterStart)) {
                leftAction()
            }
        }

        Text(
            text = title,
            color = colors.textTitle,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            // Chừa chỗ cho nút trái/phải để tiêu đề luôn nằm giữa
            modifier = Modifier.padding(start = spacing.iconButtonLarge, end = endReservedWidth)
        )

        if (rightAction != null) {
            Box(modifier = Modifier.align(Alignment.CenterEnd)) {
                rightAction()
            }
        }
    }
}

/**
 * Tiêu đề cụm chuẩn hóa toàn ứng dụng theo chuẩn màn Cài đặt:
 * - Chữ `bodyMedium` (SemiBold), màu `textMuted`
 * - Lề trái `14dp` (lùi `4dp` so với mép thẻ `10dp`), cách nội dung bên dưới `6dp`
 * - Hỗ trợ nút hành động bên phải (vd. "Xem tất cả >") với chiều cao khớp dòng chữ để giữ đúng khoảng cách `6dp`.
 */
@Composable
fun MobileSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    actionColor: Color = MaterialTheme.appColors.activeContent,
    onTitleClick: (() -> Unit)? = null,
    onActionClick: (() -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    horizontalStartPadding: Dp = MaterialTheme.spacing.space14,
    horizontalEndPadding: Dp = MaterialTheme.spacing.space10,
    bottomPadding: Dp = MaterialTheme.spacing.space6,
    maxLines: Int = 1
) {
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val hasAction = !actionText.isNullOrEmpty() && onActionClick != null

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = horizontalStartPadding,
                end = if (hasAction) spacing.space6 else horizontalEndPadding,
                bottom = bottomPadding
            ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.textMuted,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .then(
                    if (onTitleClick != null) {
                        Modifier
                            .clip(RoundedCornerShape(spacing.radiusSmall))
                            .clickable(onClick = onTitleClick)
                    } else {
                        Modifier
                    }
                )
        )

        if (hasAction) {
            Spacer(modifier = Modifier.width(spacing.space6))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(spacing.radiusSmall))
                    .clickable(onClick = onActionClick!!)
                    .padding(start = spacing.space6, top = spacing.space2, bottom = spacing.space2),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.space2)
            ) {
                Text(
                    text = actionText!!,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = actionColor
                )
                Icon(
                    imageVector = LucideIcons.ChevronRight,
                    contentDescription = null,
                    tint = actionColor,
                    modifier = Modifier.size(spacing.iconXSmall)
                )
            }
        } else if (trailingContent != null) {
            Spacer(modifier = Modifier.width(spacing.space6))
            trailingContent()
        }
    }
}

@Composable
fun MobileTopActionButton(
    icon: ImageVector,
    contentDescription: String? = null,
    hasActiveDot: Boolean = false,
    iconTint: Color = MaterialTheme.appColors.iconDefault,
    onClick: () -> Unit
) {
    val spacing = MaterialTheme.spacing
    val colors = MaterialTheme.appColors

    TopBarIconBox(onClick = onClick, cornerRadius = spacing.radiusSmall) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(spacing.iconRegular)
        )
        if (hasActiveDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = spacing.space5, end = spacing.space5)
                    .size(spacing.statusDot)
                    .clip(CircleShape)
                    .background(colors.accent)
            )
        }
    }
}

@Composable
fun MobileViewToggleButton(
    isListView: Boolean,
    onToggle: () -> Unit,
    size: Dp = MaterialTheme.spacing.iconButton
) {
    val spacing = MaterialTheme.spacing
    TopBarIconBox(onClick = onToggle, cornerRadius = spacing.radiusSmall, size = size) {
        Icon(
            imageVector = if (isListView) LucideIcons.LayoutGrid else LucideIcons.List,
            contentDescription = if (isListView) "Grid View" else "List View",
            tint = MaterialTheme.appColors.iconDefault,
            modifier = Modifier.size(spacing.iconRegular)
        )
    }
}

/** Vùng chạm vuông bo góc cho nút icon trên top bar */
@Composable
private fun TopBarIconBox(
    onClick: () -> Unit,
    cornerRadius: Dp,
    size: Dp = MaterialTheme.spacing.iconButton,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
        content = content
    )
}

/**
 * Một mục chip hiển thị bộ lọc đang bật (bấm dấu × để gỡ ngay trong 1 chạm).
 */
@Immutable
data class ActiveFilterChipItem(
    val key: String,
    val label: String,
    val onRemove: () -> Unit
)

/**
 * Dải chip nằm ngang gọn gàng dưới TopBar hiển thị trực quan các bộ lọc đang áp dụng.
 * Tự ẩn mượt mà khi không có bộ lọc nào bật; hiển thị thêm nút "Xóa tất cả" khi có từ 2 điều kiện trở lên.
 */
@Composable
fun ActiveFilterChipsRow(
    chips: List<ActiveFilterChipItem>,
    onClearAll: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isEn = rememberIsEnglish()
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val pillShape = remember { RoundedCornerShape(50) }

    AnimatedVisibility(
        visible = chips.isNotEmpty(),
        enter = fadeIn(animationSpec = tween(160)) + slideInVertically(
            initialOffsetY = { -it / 3 },
            animationSpec = tween(180)
        ),
        exit = fadeOut(animationSpec = tween(130)),
        modifier = modifier
    ) {
        val scrollState = androidx.compose.foundation.rememberScrollState()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .padding(
                    start = spacing.space10,
                    end = spacing.space10,
                    top = spacing.space2,
                    bottom = spacing.space8
                ),
            horizontalArrangement = Arrangement.spacedBy(spacing.space6),
            verticalAlignment = Alignment.CenterVertically
        ) {
            chips.forEach { chip ->
                androidx.compose.runtime.key(chip.key) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = spacing.space32)
                            .clip(pillShape)
                            .background(colors.accent.copy(alpha = if (colors.isDark) 0.18f else 0.11f))
                            .clickable(onClick = chip.onRemove)
                            .padding(
                                start = spacing.space10,
                                end = spacing.space6,
                                top = spacing.space4,
                                bottom = spacing.space4
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.space4)
                    ) {
                        Text(
                            text = chip.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.activeContent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 180.dp)
                        )
                        Box(
                            modifier = Modifier
                                .size(spacing.space20)
                                .clip(CircleShape)
                                .background(colors.accent.copy(alpha = if (colors.isDark) 0.24f else 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = LucideIcons.X,
                                contentDescription = if (isEn) "Remove filter ${chip.label}" else "Bỏ lọc ${chip.label}",
                                tint = colors.activeContent,
                                modifier = Modifier.size(spacing.iconTiny)
                            )
                        }
                    }
                }
            }

            if (chips.size >= 2 && onClearAll != null) {
                Row(
                    modifier = Modifier
                        .heightIn(min = spacing.space32)
                        .clip(pillShape)
                        .background(colors.surface)
                        .clickable(onClick = onClearAll)
                        .padding(horizontal = spacing.space10, vertical = spacing.space4),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isEn) "Clear all" else "Xóa tất cả",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = colors.textSubtle,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

// =====================================================================================
// Thẻ sự kiện (dùng trong list dài: Home, Event, EventDetail) – giữ thật nhẹ
// =====================================================================================

/** Dữ liệu hiển thị tính sẵn 1 lần cho mỗi sự kiện (không phụ thuộc ngôn ngữ). */
@Immutable
private class EventCardImages(
    val cameraName: String,
    val snapshotUrl: String?,
    val fullImageUrl: String?,
    val faceCropUrl: String?
)

private fun resolveCardImages(
    event: EventData,
    cameraName: String,
    domain: String,
    isListView: Boolean
): EventCardImages {
    val resolvedCameraName = cameraName.takeIf {
        it.isNotBlank() && !isUuidString(it) && !it.equals("Camera", ignoreCase = true)
    }
        ?: event.data?.cameraName?.takeIf { it.isNotBlank() && !isUuidString(it) }
        ?: event.cameraName?.takeIf { it.isNotBlank() && !isUuidString(it) }
        ?: ""
    val faceUrl = AiTypeHelper.getFaceCropUrl(event, domain)
    val fullUrl = AiTypeHelper.getFullImageUrl(event, domain)
    val snapUrl = if (isListView || fullUrl.isEmpty()) {
        AiTypeHelper.getSnapshotUrl(event, domain)
    } else {
        ""
    }
    val fullImageUrl = fullUrl.ifEmpty { snapUrl }.ifEmpty { null }
    return EventCardImages(
        cameraName = resolvedCameraName,
        snapshotUrl = if (isListView) (faceUrl ?: snapUrl.ifEmpty { fullUrl }).ifEmpty { null } else null,
        fullImageUrl = fullImageUrl,
        faceCropUrl = faceUrl?.takeIf { it.isNotBlank() && it != fullImageUrl }
    )
}

/** Gắn shared element (ảnh sự kiện → màn chi tiết) khi được bật và có scope điều hướng. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun Modifier.eventImageSharedElement(enabled: Boolean, eventId: Any?): Modifier {
    if (!enabled) return this
    val sharedTransitionScope = LocalSharedTransitionScope.current ?: return this
    val animatedVisibilityScope = LocalAnimatedVisibilityScope.current ?: return this
    return with(sharedTransitionScope) {
        this@eventImageSharedElement.sharedElement(
            sharedContentState = rememberSharedContentState(key = "event_image_$eventId"),
            animatedVisibilityScope = animatedVisibilityScope
        )
    }
}

/**
 * Hiệu ứng nhấn gọn nhẹ chạy trong `Modifier.Node` / pha draw:
 * - Khi cuộn danh sách: 0 `Animatable`, 0 `Channel`, 0 `LaunchedEffect`, 0 recomposition trên mỗi thẻ.
 * - Khi người dùng thực sự chạm xuống: khởi tạo `Animatable` lười biếng và thu nhẹ + phủ sáng mượt 120Hz trực tiếp trên draw pass.
 */
data class CardPressIndication(
    val pressedScale: Float = 0.982f,
    val pressOverlayColor: Color = Color.Transparent,
    val cornerRadius: Dp = 0.dp,
    val pressDownDurationMs: Int = 45,
    val releaseDurationMs: Int = 160
) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        CardPressIndicationNode(
            interactionSource = interactionSource,
            pressedScale = pressedScale,
            pressOverlayColor = pressOverlayColor,
            cornerRadius = cornerRadius,
            pressDownDurationMs = pressDownDurationMs,
            releaseDurationMs = releaseDurationMs
        )
}

private class CardPressIndicationNode(
    private val interactionSource: InteractionSource,
    private val pressedScale: Float,
    private val pressOverlayColor: Color,
    private val cornerRadius: Dp,
    private val pressDownDurationMs: Int,
    private val releaseDurationMs: Int
) : Modifier.Node(), DrawModifierNode {
    private var pressAnim: Animatable<Float, AnimationVector1D>? = null
    private var animJob: kotlinx.coroutines.Job? = null

    override fun onAttach() {
        coroutineScope.launch {
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> animatePress(1f, pressDownDurationMs)
                    is PressInteraction.Release, is PressInteraction.Cancel -> animatePress(0f, releaseDurationMs)
                }
            }
        }
    }

    private fun animatePress(target: Float, durationMs: Int) {
        val anim = pressAnim ?: Animatable(0f).also {
            pressAnim = it
            invalidateDraw()
        }
        animJob?.cancel()
        animJob = coroutineScope.launch {
            anim.animateTo(targetValue = target, animationSpec = tween(durationMillis = durationMs))
        }
    }

    override fun ContentDrawScope.draw() {
        val progress = pressAnim?.value ?: 0f
        if (progress <= 0.001f) {
            drawContent()
            return
        }
        val s = 1f - (1f - pressedScale) * progress
        scale(scaleX = s, scaleY = s) {
            this@draw.drawContent()
            if (pressOverlayColor.alpha > 0f) {
                val radiusPx = if (cornerRadius > 0.dp) cornerRadius.toPx() else 0f
                val tint = pressOverlayColor.copy(alpha = pressOverlayColor.alpha * progress)
                if (radiusPx > 0f) {
                    drawRoundRect(
                        color = tint,
                        cornerRadius = CornerRadius(radiusPx, radiusPx)
                    )
                } else {
                    drawRect(color = tint)
                }
            }
        }
    }
}

/**
 * Cloned from `MobileEventCard.vue` supporting both List View (`isListView = true`) and Grid/Card View (`isListView = false`).
 */
@Composable
fun MobileEventCard(
    event: EventData,
    cameraName: String,
    modifier: Modifier = Modifier,
    isListView: Boolean = true,
    isSelected: Boolean = false,
    enableSharedElement: Boolean = false,
    showGridBadge: Boolean = true,
    imageWidthPx: Int = GRID_IMAGE_WIDTH_PX,
    imageHeightPx: Int = GRID_IMAGE_HEIGHT_PX,
    onClick: () -> Unit
) {
    val isEn = rememberIsEnglish()
    val colors = MaterialTheme.appColors
    val domain = UserSession.domain
    val eventKey = "${event.serviceId}_${event.id}_${event.time}"

    val images = remember(eventKey, cameraName, domain, isListView) {
        resolveCardImages(event, cameraName, domain, isListView)
    }

    if (isListView) {
        val context = LocalContext.current
        val currentOnClick by rememberUpdatedState(onClick)
        val fullPrewarmUrl = images.fullImageUrl?.takeIf { it.isNotEmpty() && it != images.snapshotUrl }
        val handleCardClick: () -> Unit = remember(context, fullPrewarmUrl) {
            {
                if (fullPrewarmUrl != null) {
                    coil.Coil.imageLoader(context).enqueue(
                        ImageRequest.Builder(context)
                            .data(fullPrewarmUrl)
                            .size(1280, 720)
                            .precision(Precision.INEXACT)
                            .allowHardware(true)
                            .memoryCacheKey("${fullPrewarmUrl}_1280x720")
                            .diskCacheKey(fullPrewarmUrl.substringBefore('?'))
                            .build()
                    )
                }
                currentOnClick()
            }
        }
        val baseBgColor = when {
            !isSelected -> colors.surface
            colors.isDark -> SelectedCardBgDark
            else -> BrandContainer
        }
        EventListCard(
            event = event,
            eventKey = eventKey,
            images = images,
            modifier = modifier,
            isEn = isEn,
            baseBgColor = baseBgColor,
            enableSharedElement = enableSharedElement,
            onClick = handleCardClick
        )
    } else {
        EventGridCard(
            event = event,
            eventKey = eventKey,
            images = images,
            modifier = modifier,
            isEn = isEn,
            enableSharedElement = enableSharedElement,
            showBadge = showGridBadge,
            imageWidthPx = imageWidthPx,
            imageHeightPx = imageHeightPx,
            onClick = onClick
        )
    }
}

/** Horizontal List Card matching `.mobile-event-card-horizontal` */
@Composable
private fun EventListCard(
    event: EventData,
    eventKey: String,
    images: EventCardImages,
    modifier: Modifier = Modifier,
    isEn: Boolean,
    baseBgColor: Color,
    enableSharedElement: Boolean,
    onClick: () -> Unit
) {
    val spacing = MaterialTheme.spacing
    val colors = MaterialTheme.appColors
    val typography = MaterialTheme.typography
    val prefixSuffixColor = colors.textBody
    val strongCameraColor = colors.textTitle

    val sentenceParts = remember(eventKey, images.cameraName, isEn) {
        AiTypeHelper.getEventSentenceParts(event, images.cameraName, isEn)
    }
    val relativeTime = remember(event.time, isEn) {
        AiTypeHelper.formatRelativeTime(event.time, isEn)
    }
    // Line 3: Camera clause ("tại CameraName")
    val suffixAnnotated = remember(sentenceParts.cameraName, isEn, prefixSuffixColor, strongCameraColor) {
        buildAnnotatedString {
            val trimmed = sentenceParts.cameraName.trim()
            if (trimmed.isEmpty() || isUuidString(trimmed) || trimmed.equals("camera", ignoreCase = true)) {
                withStyle(SpanStyle(color = prefixSuffixColor)) {
                    append(if (isEn) "at camera" else "tại camera")
                }
            } else {
                withStyle(SpanStyle(color = prefixSuffixColor)) {
                    append(if (isEn) "at " else "tại ")
                }
                withStyle(SpanStyle(color = strongCameraColor, fontWeight = FontWeight.SemiBold)) {
                    append(trimmed)
                }
            }
        }
    }

    val cardShape = remember(spacing) { RoundedCornerShape(spacing.radiusCompact) }
    val thumbShape = remember(spacing) { RoundedCornerShape(spacing.radiusSmall) }
    val pillShape = remember(spacing) { RoundedCornerShape(spacing.radiusXSmall) }
    val thumbWidth = ListThumbnailBaseWidth * spacing.scaleFactor
    val pressIndication = remember(spacing.radiusCompact, colors.isDark) {
        CardPressIndication(
            pressedScale = 0.982f,
            pressOverlayColor = if (colors.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f),
            cornerRadius = spacing.radiusCompact
        )
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = null,
                indication = pressIndication,
                onClick = onClick
            )
            .clip(cardShape)
            .background(baseBgColor)
            .padding(start = spacing.space8, top = spacing.space8, bottom = spacing.space8, end = spacing.space12),
        verticalAlignment = Alignment.CenterVertically
    ) {
        VideoFrameImage(
            url = images.snapshotUrl,
            modifier = Modifier
                .width(thumbWidth)
                .aspectRatio(THUMBNAIL_ASPECT_RATIO)
                .clip(thumbShape)
                .eventImageSharedElement(enableSharedElement, event.id),
            contentScale = ContentScale.Crop,
            targetWidthPx = LIST_THUMB_WIDTH_PX,
            targetHeightPx = LIST_THUMB_HEIGHT_PX
        )

        Spacer(modifier = Modifier.width(spacing.space12))

        Column(
            modifier = Modifier
                .weight(1f)
                // Cao tối thiểu bằng thumbnail để dòng thời gian luôn nằm sát đáy
                .heightIn(min = thumbWidth / THUMBNAIL_ASPECT_RATIO),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.space3)) {
                // Line 1: Prefix (e.g., "Phát hiện khuôn mặt", "Phát hiện vi phạm")
                if (sentenceParts.prefix.isNotEmpty()) {
                    Text(
                        text = sentenceParts.prefix,
                        color = prefixSuffixColor,
                        style = typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Line 2: Highlighted pill subject
                if (sentenceParts.subject.isNotEmpty()) {
                    Text(
                        text = sentenceParts.subject,
                        color = colors.onAccent,
                        style = typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clip(pillShape)
                            .background(sentenceParts.color)
                            .padding(horizontal = spacing.space6, vertical = spacing.space2)
                    )
                }

                Text(
                    text = suffixAnnotated,
                    style = typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Bottom row: Relative time ("5 phút trước")
            Text(
                text = relativeTime,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Grid / Large 16:9 Card View matching `.mobile-event-card` */
@Composable
private fun EventGridCard(
    event: EventData,
    eventKey: String,
    images: EventCardImages,
    modifier: Modifier = Modifier,
    isEn: Boolean,
    enableSharedElement: Boolean,
    showBadge: Boolean = true,
    imageWidthPx: Int = GRID_IMAGE_WIDTH_PX,
    imageHeightPx: Int = GRID_IMAGE_HEIGHT_PX,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val spacing = MaterialTheme.spacing
    val colors = MaterialTheme.appColors
    val typography = MaterialTheme.typography
    val onMedia = colors.onMedia

    // Bỏ qua toàn bộ tính toán nhãn/màu khi thẻ không hiển thị badge (phần lớn thẻ trên kệ bài AI Trang chủ)
    val badgePair = remember(eventKey, isEn, showBadge) {
        if (showBadge) {
            AiTypeHelper.getEventBadgeLabel(event, isEn) to AiTypeHelper.getAiColor(event)
        } else {
            null
        }
    }
    val badgeLabel = badgePair?.first.orEmpty()
    val badgeColor = badgePair?.second ?: Color.Transparent
    val (formattedTime, formattedDate) = remember(event.time, isEn) {
        formatGridEventTimeAndDate(event.time, isEn)
    }
    val boxes = remember(eventKey) { findAllBoxes(event) }

    val cardShape = remember(spacing) { RoundedCornerShape(spacing.radiusCompact) }
    val faceShape = remember(spacing) { RoundedCornerShape(spacing.radiusTiny) }
    val pillShape = remember(spacing) { RoundedCornerShape(spacing.radiusXSmall) }
    val pressIndication = remember(spacing.radiusCompact) {
        CardPressIndication(
            pressedScale = 0.982f,
            pressOverlayColor = Color.White.copy(alpha = 0.14f),
            cornerRadius = spacing.radiusCompact
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(THUMBNAIL_ASPECT_RATIO)
            .clickable(
                interactionSource = null,
                indication = pressIndication,
                onClick = onClick
            )
            .clip(cardShape)
            .eventImageSharedElement(enableSharedElement, event.id)
    ) {
        VideoFrameImage(
            url = images.fullImageUrl,
            modifier = Modifier
                .fillMaxSize()
                .then(if (boxes.isEmpty()) Modifier else Modifier.boundingBoxes(boxes)),
            contentScale = ContentScale.Crop,
            targetWidthPx = imageWidthPx,
            targetHeightPx = imageHeightPx
        )

        // Face crop overlay on TopEnd: co giãn tỉ lệ theo kích thước thẻ (tránh quá khổ trên thẻ cuộn ngang Trang chủ)
        val faceCropUrl = images.faceCropUrl
        if (faceCropUrl != null) {
            val faceCropRequest = remember(faceCropUrl) {
                ImageRequest.Builder(context)
                    .data(faceCropUrl)
                    .size(FACE_CROP_REQUEST_WIDTH_PX, FACE_CROP_REQUEST_HEIGHT_PX)
                    .precision(Precision.INEXACT)
                    .allowHardware(true)
                    .allowRgb565(true)
                    .crossfade(false)
                    .memoryCacheKey("${faceCropUrl}_${FACE_CROP_REQUEST_WIDTH_PX}x${FACE_CROP_REQUEST_HEIGHT_PX}")
                    .diskCacheKey(faceCropUrl.substringBefore('?'))
                    .build()
            }
            AsyncImage(
                model = faceCropRequest,
                contentDescription = "Face Crop",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(spacing.space6)
                    .layout { measurable, constraints ->
                        val maxAllowedH = minOf(FaceCropMaxHeight.roundToPx(), constraints.maxHeight)
                        val minAllowedH = minOf(FaceCropMinHeight.roundToPx(), maxAllowedH)
                        val targetH = (constraints.maxHeight * FACE_CROP_HEIGHT_FRACTION)
                            .roundToInt()
                            .coerceIn(minAllowedH, maxAllowedH)
                        val targetW = (targetH * FACE_CROP_ASPECT_RATIO)
                            .roundToInt()
                            .coerceIn(0, constraints.maxWidth)
                        val placeable = measurable.measure(Constraints.fixed(targetW, targetH))
                        layout(placeable.width, placeable.height) {
                            placeable.placeRelative(0, 0)
                        }
                    }
                    .clip(faceShape)
                    .background(colors.mediaOverlay)
                    .border(spacing.borderMedium, onMedia.copy(alpha = 0.45f), faceShape)
            )
        }

        // Bottom gradient overlay
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(GridBottomScrimBrush)
                .padding(top = spacing.space24, bottom = spacing.space8, start = spacing.space10, end = spacing.space10),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.space3)
            ) {
                if (showBadge && badgeLabel.isNotBlank()) {
                    Text(
                        text = badgeLabel,
                        color = onMedia,
                        style = typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clip(pillShape)
                            .background(badgeColor)
                            .padding(horizontal = spacing.space8, vertical = spacing.space2)
                    )
                }
                if (images.cameraName.isNotEmpty()) {
                    Text(
                        text = images.cameraName,
                        color = onMedia,
                        style = typography.bodySmall,
                        fontWeight = if (showBadge) FontWeight.Normal else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(spacing.space10))

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(spacing.space2)
            ) {
                Text(
                    text = formattedTime,
                    color = onMedia,
                    style = typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = formattedDate,
                    color = onMedia.copy(alpha = 0.8f),
                    style = typography.labelSmall
                )
            }
        }
    }
}

/** Vẽ các khung bounding box (toạ độ chuẩn hoá 0..1) lên trên ảnh – chỉ chạy ở pha draw. */
private fun Modifier.boundingBoxes(boxes: List<List<Float>>): Modifier = drawWithContent {
    drawContent()
    boxes.forEach { boxArr ->
        if (boxArr.size >= 4) {
            val minX = boxArr[0]
            val minY = boxArr[1]
            val maxX = boxArr[2]
            val maxY = boxArr[3]
            drawRect(
                color = ErrorRed,
                topLeft = Offset(minX * size.width, minY * size.height),
                size = Size((maxX - minX) * size.width, (maxY - minY) * size.height),
                style = BoundingBoxStroke
            )
        }
    }
}

private val gridEventTimeCache = android.util.LruCache<Long, Pair<String, String>>(256)
@Volatile private var gridCachedTodayEpochDay: Long = Long.MIN_VALUE
@Volatile private var gridCachedTodayStartMs: Long = 0L
@Volatile private var gridCachedTodayEndMs: Long = 0L

private fun formatGridEventTimeAndDate(timeSeconds: Double, isEn: Boolean): Pair<String, String> {
    if (timeSeconds <= 0) return Pair("", "")
    val timeMs = if (timeSeconds < 1e11) (timeSeconds * 1000).toLong() else timeSeconds.toLong()
    val timeSec = timeMs / 1000L

    val nowMs = System.currentTimeMillis()
    if (nowMs < gridCachedTodayStartMs || nowMs >= gridCachedTodayEndMs) {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val epochDay = today.toEpochDay()
        if (epochDay != gridCachedTodayEpochDay) {
            gridEventTimeCache.evictAll()
            gridCachedTodayEpochDay = epochDay
        }
        gridCachedTodayStartMs = today.atStartOfDay(zone).toInstant().toEpochMilli()
        gridCachedTodayEndMs = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    }

    val cacheKey = (timeSec shl 1) or (if (isEn) 1L else 0L)
    gridEventTimeCache.get(cacheKey)?.let { return it }

    val zone = ZoneId.systemDefault()
    val dateTime = Instant.ofEpochMilli(timeMs).atZone(zone)
    val isToday = timeMs in gridCachedTodayStartMs until gridCachedTodayEndMs
    val dateLabel = if (isToday) {
        if (isEn) "Today" else "Hôm nay"
    } else {
        DayMonthYearFormatter.format(dateTime)
    }

    val result = Pair(TimeSecondsFormatter.format(dateTime), dateLabel)
    gridEventTimeCache.put(cacheKey, result)
    return result
}

// =====================================================================================
// Bottom sheet bộ lọc
// =====================================================================================

/** Các ô chọn trong bộ lọc – mỗi ô có 1 dropdown neo ngay bên dưới/bên trên. */
private enum class FilterPicker { SCOPE, TIME, STREAM_CHANNEL, CAMERA, EVENT }

/**
 * Cloned from `MobileFilterBottomSheet.vue`
 */
@Composable
fun MobileFilterBottomSheet(
    title: String = "Bộ lọc",
    showScope: Boolean = true,
    aiServices: List<AIServiceModel> = emptyList(),
    selectedServiceId: Int? = null,
    showTime: Boolean = true,
    selectedTimeFilter: TimeFilter = TimeFilter.TODAY,
    showPlaybackChannel: Boolean = false,
    selectedPlaybackChannel: String = "main",
    defaultPlaybackChannel: String = "main",
    onApplyPlayback: ((timeFilter: TimeFilter, playbackChannel: String) -> Unit)? = null,
    showCamera: Boolean = false,
    cameras: List<CameraModel> = emptyList(),
    selectedCameraUuid: String? = null,
    showEventType: Boolean = false,
    activeModules: List<AiModuleOption>? = null,
    permissionState: UserPermissionState? = null,
    selectedAiType: String? = null,
    allowAllEventTypes: Boolean = true,
    onDismiss: () -> Unit,
    onApply: (serviceId: Int?, timeFilter: TimeFilter, cameraUuid: String?, aiType: String?) -> Unit = { _, _, _, _ -> },
    onReset: () -> Unit
) {
    val isEn = rememberIsEnglish()
    val isDark = rememberIsDarkTheme()
    val spacing = MaterialTheme.spacing
    val colors = MaterialTheme.appColors
    val resolvedActiveModules: List<AiModuleOption> = activeModules ?: if (showEventType) {
        (permissionState ?: UserPermissionManager.permissionState.collectAsStateWithLifecycle().value).activeAiModules
    } else {
        emptyList()
    }
    val sheetShape = remember(spacing.radiusLarge) {
        RoundedCornerShape(topStart = spacing.radiusLarge, topEnd = spacing.radiusLarge)
    }
    val cardShape = remember(spacing.radiusMedium) { RoundedCornerShape(spacing.radiusMedium) }

    var draftServiceId by remember(selectedServiceId) { mutableStateOf(selectedServiceId) }
    var draftTimeFilter by remember(selectedTimeFilter) { mutableStateOf(selectedTimeFilter) }
    var draftPlaybackChannel by remember(selectedPlaybackChannel) {
        mutableStateOf(if (selectedPlaybackChannel == "sub") "sub" else "main")
    }
    var draftCameraUuid by remember(selectedCameraUuid) { mutableStateOf(selectedCameraUuid) }
    var draftAiType by remember(selectedAiType) { mutableStateOf(selectedAiType) }
    var customPickerVersion by remember { mutableIntStateOf(0) }
    var showCustomDateModal by remember { mutableStateOf(false) }
    var showCustomRangeModal by remember { mutableStateOf(false) }

    // Dropdown đang mở (null = không có)
    var activePicker by remember { mutableStateOf<FilterPicker?>(null) }
    var rootCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val rowRects = remember { mutableStateMapOf<FilterPicker, Rect>() }

    val textColor = colors.textTitle
    val secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant

    val allSystemsLabel = if (isEn) "All systems" else "Tất cả hệ thống"
    val allCamerasLabel = if (isEn) "All cameras" else "Tất cả camera"
    val allEventsLabel = if (isEn) "All events" else "Tất cả sự kiện"

    val dismissPickerOrSheet: () -> Unit = {
        if (activePicker != null) activePicker = null else onDismiss()
    }
    val togglePicker: (FilterPicker) -> Unit = { picker ->
        activePicker = if (activePicker == picker) null else picker
    }

    /** Ghi lại vị trí ô (so với root) để neo dropdown; chỉ ghi khi thay đổi để tránh recompose thừa. */
    fun anchorOf(picker: FilterPicker): Modifier = Modifier.onGloballyPositioned { coords ->
        val root = rootCoords
        if (root != null && root.isAttached && coords.isAttached) {
            val rect = root.localBoundingBoxOf(coords, clipBounds = false)
            if (rowRects[picker] != rect) rowRects[picker] = rect
        }
    }

    MobileFullScreenOverlay(onDismissRequest = dismissPickerOrSheet) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { rootCoords = it }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = dismissPickerOrSheet
                )
        ) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = spacing.contentMaxWidth)
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { activePicker = null }
                    ),
                shape = sheetShape,
                color = colors.surfaceGrouped
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = spacing.space16)
                        .padding(top = spacing.space10, bottom = spacing.space20),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Drag handle
                    Box(
                        modifier = Modifier
                            .width(spacing.sheetHandleWidth)
                            .height(spacing.sheetHandleHeight)
                            .clip(CircleShape)
                            .background(colors.handle)
                    )

                    Spacer(modifier = Modifier.height(spacing.space10))

                    // Header: Icon ở giữa trên cùng, nút đóng (X) ở góc phải trên
                    Box(modifier = Modifier.fillMaxWidth()) {
                        IconBadge(
                            icon = LucideIcons.ListFilter,
                            backgroundColor = colors.accent,
                            size = spacing.avatarLarge,
                            iconSize = spacing.space28,
                            cornerRadius = spacing.radiusMedium,
                            tint = Color.White,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = spacing.space4)
                        )

                        SheetCloseButton(
                            onClick = {
                                activePicker = null
                                onDismiss()
                            },
                            modifier = Modifier.align(Alignment.TopEnd)
                        )
                    }

                    Spacer(modifier = Modifier.height(spacing.space14))

                    Text(
                        text = if (isEn && title == "Bộ lọc") "Filter" else title,
                        color = colors.textStrong,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.space8)
                            .padding(bottom = spacing.space16)
                    )

                    // Unified Filter Card
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(colors.surfaceRaised)
                            .padding(vertical = spacing.space4)
                    ) {
                        // 1. Scope / Chi nhánh
                        if (showScope && aiServices.isNotEmpty()) {
                            val scopeLabel = remember(aiServices, draftServiceId, allSystemsLabel) {
                                aiServices.find { it.id == draftServiceId }?.name ?: allSystemsLabel
                            }
                            FilterCellRow(
                                icon = LucideIcons.MapPin,
                                badgeColor = BrandAccent,
                                label = scopeLabel,
                                textColor = textColor,
                                secondaryColor = secondaryColor,
                                isExpanded = activePicker == FilterPicker.SCOPE,
                                onClick = { togglePicker(FilterPicker.SCOPE) },
                                modifier = anchorOf(FilterPicker.SCOPE)
                            )
                        }

                        // 2. Time Range
                        if (showTime) {
                            val timeLabel = remember(draftTimeFilter, customPickerVersion, isEn) {
                                TimeFilter.formatDisplayLabel(draftTimeFilter, isEn)
                            }
                            FilterCellRow(
                                icon = LucideIcons.Clock,
                                badgeColor = WarningOrange,
                                label = timeLabel,
                                textColor = textColor,
                                secondaryColor = secondaryColor,
                                isExpanded = activePicker == FilterPicker.TIME,
                                onClick = { togglePicker(FilterPicker.TIME) },
                                modifier = anchorOf(FilterPicker.TIME)
                            )
                        }

                        // 2b. Stream Channel (Luồng chính / Luồng phụ - dùng ở tab Xem lại)
                        if (showPlaybackChannel) {
                            val channelLabel = if (draftPlaybackChannel == "sub") {
                                if (isEn) "Sub Stream" else "Luồng phụ"
                            } else {
                                if (isEn) "Main Stream" else "Luồng chính"
                            }
                            FilterCellRow(
                                icon = LucideIcons.Video,
                                badgeColor = BrandAccent,
                                label = channelLabel,
                                textColor = textColor,
                                secondaryColor = secondaryColor,
                                isExpanded = activePicker == FilterPicker.STREAM_CHANNEL,
                                onClick = { togglePicker(FilterPicker.STREAM_CHANNEL) },
                                modifier = anchorOf(FilterPicker.STREAM_CHANNEL)
                            )
                        }

                        // 3. Camera
                        if (showCamera) {
                            val cameraLabel = remember(cameras, draftCameraUuid) {
                                cameras.find { cameraKey(it) == draftCameraUuid }?.name
                            } ?: allCamerasLabel
                            FilterCellRow(
                                icon = LucideIcons.Video,
                                badgeColor = SuccessGreen,
                                label = cameraLabel,
                                textColor = textColor,
                                secondaryColor = secondaryColor,
                                isExpanded = activePicker == FilterPicker.CAMERA,
                                onClick = { togglePicker(FilterPicker.CAMERA) },
                                modifier = anchorOf(FilterPicker.CAMERA)
                            )
                        }

                        // 4. AI Event Type
                        if (showEventType) {
                            val moduleLabel = remember(resolvedActiveModules, draftAiType, isEn, allEventsLabel) {
                                draftAiType?.let { selected ->
                                    resolvedActiveModules.find { it.sensorType == selected }?.let {
                                        if (isEn) it.labelEn else it.labelVi
                                    } ?: AiTypeHelper.getTypeName(selected, isEn)
                                } ?: allEventsLabel
                            }
                            FilterCellRow(
                                icon = LucideIcons.ListFilter,
                                badgeColor = VioletAccent,
                                label = moduleLabel,
                                textColor = textColor,
                                secondaryColor = secondaryColor,
                                isExpanded = activePicker == FilterPicker.EVENT,
                                onClick = { togglePicker(FilterPicker.EVENT) },
                                modifier = anchorOf(FilterPicker.EVENT)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(spacing.space16))

                    // Footer Buttons: Reset & Apply
                    FilterFooterButtons(
                        resetText = if (isEn) "Reset" else "Đặt lại",
                        applyText = if (isEn) "Apply" else "Áp dụng",
                        onReset = {
                            activePicker = null
                            draftServiceId = null
                            draftTimeFilter = TimeFilter.TODAY
                            draftPlaybackChannel = if (defaultPlaybackChannel == "sub") "sub" else "main"
                            draftCameraUuid = null
                            if (allowAllEventTypes) {
                                draftAiType = null
                            }
                            onReset()
                            onDismiss()
                        },
                        onApply = {
                            activePicker = null
                            if (onApplyPlayback != null) {
                                onApplyPlayback(draftTimeFilter, draftPlaybackChannel)
                            } else {
                                onApply(draftServiceId, draftTimeFilter, draftCameraUuid, draftAiType)
                            }
                            onDismiss()
                        }
                    )
                }
            }

            // Anchored Dropdown Menu right at the clicked filter cell (matching BaseSelect in MobileFilterBottomSheet.vue)
            val currentPicker = activePicker
            val anchorRect = if (currentPicker != null) rowRects[currentPicker] else null
            val rootHeightPx = rootCoords?.size?.height?.toFloat() ?: 0f

            if (currentPicker != null && anchorRect != null && rootHeightPx > 0f) {
                when (currentPicker) {
                    FilterPicker.SCOPE -> {
                        val options = remember(aiServices, allSystemsLabel) {
                            buildList<Pair<Int?, String>> {
                                add(null to allSystemsLabel)
                                aiServices.forEach { add(it.id to it.name) }
                            }
                        }
                        AnchoredFilterDropdownMenu(
                            anchorRect = anchorRect,
                            rootHeightPx = rootHeightPx,
                            options = options,
                            selectedKey = draftServiceId,
                            onSelect = {
                                draftServiceId = it
                                draftCameraUuid = null
                                activePicker = null
                            }
                        )
                    }
                    FilterPicker.TIME -> {
                        val options = remember(isEn) {
                            listOf(
                                TimeFilter.TODAY to (if (isEn) "Today" else "Hôm nay"),
                                TimeFilter.YESTERDAY to (if (isEn) "Yesterday" else "Hôm qua"),
                                TimeFilter.LAST_7_DAYS to (if (isEn) "Last 7 days" else "7 ngày qua"),
                                TimeFilter.CUSTOM_DATE to (if (isEn) "Select date" else "Tùy chọn ngày"),
                                TimeFilter.CUSTOM_RANGE to (if (isEn) "Custom" else "Tùy chỉnh")
                            )
                        }
                        AnchoredFilterDropdownMenu(
                            anchorRect = anchorRect,
                            rootHeightPx = rootHeightPx,
                            options = options,
                            selectedKey = draftTimeFilter,
                            onSelect = { selected ->
                                activePicker = null
                                when (selected) {
                                    TimeFilter.CUSTOM_DATE -> showCustomDateModal = true
                                    TimeFilter.CUSTOM_RANGE -> showCustomRangeModal = true
                                    else -> draftTimeFilter = selected
                                }
                            }
                        )
                    }
                    FilterPicker.STREAM_CHANNEL -> {
                        val options = remember(isEn) {
                            listOf(
                                "main" to (if (isEn) "Main Stream" else "Luồng chính"),
                                "sub" to (if (isEn) "Sub Stream" else "Luồng phụ")
                            )
                        }
                        AnchoredFilterDropdownMenu(
                            anchorRect = anchorRect,
                            rootHeightPx = rootHeightPx,
                            options = options,
                            selectedKey = draftPlaybackChannel,
                            onSelect = { selected ->
                                draftPlaybackChannel = selected
                                activePicker = null
                            }
                        )
                    }
                    FilterPicker.CAMERA -> {
                        val options = remember(cameras, allCamerasLabel) {
                            buildList<Pair<String?, String>> {
                                add(null to allCamerasLabel)
                                cameras.forEach { cam -> add(cameraKey(cam) to cam.name) }
                            }
                        }
                        AnchoredFilterDropdownMenu(
                            anchorRect = anchorRect,
                            rootHeightPx = rootHeightPx,
                            options = options,
                            selectedKey = draftCameraUuid,
                            onSelect = {
                                draftCameraUuid = it
                                activePicker = null
                            }
                        )
                    }
                    FilterPicker.EVENT -> {
                        val options = remember(resolvedActiveModules, draftAiType, isEn, allowAllEventTypes) {
                            buildList<Pair<String?, String>> {
                                val addedKeys = HashSet<String>()
                                if (allowAllEventTypes) {
                                    add(null to allEventsLabel)
                                }
                                resolvedActiveModules.forEach { mod ->
                                    if (addedKeys.add(mod.sensorType.lowercase())) {
                                        add(mod.sensorType to (if (isEn) mod.labelEn else mod.labelVi))
                                    }
                                }
                                if (allowAllEventTypes) {
                                    // Bổ sung các eventType riêng bật theo cấu hình dự án (vd. sensor-absence-tracking-camera, sensor-person-in, sensor-person-out, sensor-gesture-camera),
                                    // loại trừ các type chỉ là bài AI chứ không phải type sự kiện (vd. sensor-person-in-out)
                                    val coveredEventTypes = resolvedActiveModules.flatMap { it.eventTypes }.map { it.lowercase() }.toSet()
                                    AiTypeHelper.currentModulesConfig?.enabledSensorTypes?.forEach { rawType ->
                                        val clean = rawType.trim()
                                        val lower = clean.lowercase()
                                        if (clean.isNotEmpty() &&
                                            AiTypeHelper.isAiTypeEnabled(clean) &&
                                            !AiTypeHelper.isNonEventTaskType(clean) &&
                                            lower !in coveredEventTypes &&
                                            addedKeys.add(lower)
                                        ) {
                                            add(clean to AiTypeHelper.getTypeName(clean, isEn))
                                        }
                                    }
                                    val selectedExtra = draftAiType?.trim()
                                    if (!selectedExtra.isNullOrEmpty() &&
                                        !AiTypeHelper.isNonEventTaskType(selectedExtra) &&
                                        addedKeys.add(selectedExtra.lowercase())
                                    ) {
                                        add(selectedExtra to AiTypeHelper.getTypeName(selectedExtra, isEn))
                                    }
                                }
                            }
                        }
                        AnchoredFilterDropdownMenu(
                            anchorRect = anchorRect,
                            rootHeightPx = rootHeightPx,
                            options = options,
                            selectedKey = draftAiType,
                            onSelect = {
                                draftAiType = it
                                activePicker = null
                            }
                        )
                    }
                }
            }

            if (showCustomDateModal) {
                CustomDatePickerDialogModal(
                    initialMillis = TimeFilter.customDateStartMs,
                    isEn = isEn,
                    isDark = isDark,
                    onDismiss = { showCustomDateModal = false },
                    onConfirm = { pickedMillis ->
                        TimeFilter.setCustomDate(pickedMillis)
                        draftTimeFilter = TimeFilter.CUSTOM_DATE
                        customPickerVersion++
                        showCustomDateModal = false
                    }
                )
            }

            if (showCustomRangeModal) {
                CustomRangePickerDialogModal(
                    initialFromMillis = TimeFilter.customRangeFromMs,
                    initialToMillis = TimeFilter.customRangeToMs,
                    isEn = isEn,
                    isDark = isDark,
                    onDismiss = { showCustomRangeModal = false },
                    onConfirm = { fromMillis, toMillis ->
                        TimeFilter.setCustomRange(fromMillis, toMillis)
                        draftTimeFilter = TimeFilter.CUSTOM_RANGE
                        customPickerVersion++
                        showCustomRangeModal = false
                    }
                )
            }
        }
    }
}

/** Khóa định danh camera dùng trong bộ lọc (uuid nếu có, ngược lại id) */
private fun cameraKey(camera: CameraModel): String = camera.extra?.uuid ?: camera.id.toString()

/** Hàng 2 nút [Đặt lại] (nền thẻ) + [Áp dụng] (nền chính) ở cuối bộ lọc */
@Composable
private fun FilterFooterButtons(
    resetText: String,
    applyText: String,
    onReset: () -> Unit,
    onApply: () -> Unit
) {
    val spacing = MaterialTheme.spacing
    val colors = MaterialTheme.appColors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing.space10)
    ) {
        FilterFooterButton(
            text = resetText,
            containerColor = colors.buttonSecondaryBg,
            contentColor = colors.textStrong,
            fontWeight = FontWeight.SemiBold,
            onClick = onReset
        )
        FilterFooterButton(
            text = applyText,
            containerColor = colors.accent,
            contentColor = colors.onAccent,
            fontWeight = FontWeight.Bold,
            onClick = onApply
        )
    }
}

@Composable
private fun RowScope.FilterFooterButton(
    text: String,
    containerColor: Color,
    contentColor: Color,
    fontWeight: FontWeight,
    onClick: () -> Unit
) {
    val spacing = MaterialTheme.spacing
    Box(
        modifier = Modifier
            .weight(1f)
            .heightIn(min = spacing.iconButtonLarge)
            .clip(RoundedCornerShape(spacing.radiusCompact))
            .background(containerColor)
            .clickable(onClick = onClick)
            .padding(horizontal = spacing.space8),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = contentColor,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = fontWeight,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun FilterCellRow(
    icon: ImageVector,
    badgeColor: Color,
    label: String,
    textColor: Color,
    secondaryColor: Color,
    isExpanded: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = MaterialTheme.spacing
    val colors = MaterialTheme.appColors
    val activeRowBg = if (isExpanded) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f) else Color.Transparent

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(spacing.listItemHeight)
            .background(activeRowBg)
            .clickable(onClick = onClick)
            .padding(horizontal = spacing.space14),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(
            icon = icon,
            backgroundColor = badgeColor
        )
        Spacer(modifier = Modifier.width(spacing.space12))
        Text(
            text = label,
            color = textColor,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(spacing.space8))
        Icon(
            imageVector = LucideIcons.ChevronDown,
            contentDescription = null,
            tint = if (isExpanded) colors.accent else secondaryColor,
            modifier = Modifier
                .size(spacing.iconSmall)
                .rotate(if (isExpanded) 180f else 0f)
        )
    }
}

@Composable
internal fun <K> AnchoredFilterDropdownMenu(
    anchorRect: Rect,
    rootHeightPx: Float,
    options: List<Pair<K, String>>,
    selectedKey: K,
    onSelect: (K) -> Unit
) {
    val density = LocalDensity.current
    val spacing = MaterialTheme.spacing
    val colors = MaterialTheme.appColors
    val accent = colors.accent
    val itemTextColor = colors.textTitle
    val selectedItemBg = accent.copy(alpha = if (colors.isDark) 0.16f else 0.09f)
    val menuShape = remember(spacing.radiusCompact) { RoundedCornerShape(spacing.radiusCompact) }
    val itemShape = remember(spacing.radiusSmall) { RoundedCornerShape(spacing.radiusSmall) }

    val itemHeightDp = spacing.buttonHeightSmall
    val verticalPaddingDp = spacing.space8
    val maxDropdownHeightDp = itemHeightDp * DROPDOWN_MAX_VISIBLE_ITEMS
    val gapPx = with(density) { spacing.space4.toPx() }
    val screenEdgeMarginPx = with(density) { spacing.space14.toPx() }

    val naturalHeightDp = (itemHeightDp * options.size + verticalPaddingDp).coerceAtMost(maxDropdownHeightDp)
    val naturalHeightPx = with(density) { naturalHeightDp.toPx() }

    val spaceBelowPx = (rootHeightPx - anchorRect.bottom - gapPx - screenEdgeMarginPx).coerceAtLeast(0f)
    val spaceAbovePx = (anchorRect.top - gapPx - screenEdgeMarginPx).coerceAtLeast(0f)

    val openDownward = spaceBelowPx >= naturalHeightPx || spaceBelowPx >= spaceAbovePx

    val maxAllowedHeightPx = if (openDownward) {
        spaceBelowPx.coerceAtMost(naturalHeightPx)
    } else {
        spaceAbovePx.coerceAtMost(naturalHeightPx)
    }

    val topOffsetPx = if (openDownward) {
        anchorRect.bottom + gapPx
    } else {
        (anchorRect.top - gapPx - maxAllowedHeightPx).coerceAtLeast(screenEdgeMarginPx)
    }

    val widthDp = with(density) { anchorRect.width.toDp() }
    val maxHeightDp = with(density) { maxAllowedHeightPx.toDp() }.coerceAtLeast(itemHeightDp + verticalPaddingDp)

    Surface(
        shape = menuShape,
        color = colors.surfaceMenu,
        shadowElevation = spacing.space12,
        border = BorderStroke(spacing.borderMedium, colors.border),
        modifier = Modifier
            .offset {
                IntOffset(
                    x = anchorRect.left.roundToInt(),
                    y = topOffsetPx.roundToInt()
                )
            }
            .width(widthDp)
            .heightIn(max = maxHeightDp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.space4)
        ) {
            itemsIndexed(
                items = options,
                key = { index, (optionKey, _) -> "${optionKey ?: "__all__"}#$index" }
            ) { _, (key, label) ->
                val isSelected = key == selectedKey
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(itemHeightDp)
                        .clip(itemShape)
                        .background(if (isSelected) selectedItemBg else Color.Transparent)
                        .clickable { onSelect(key) }
                        .padding(horizontal = spacing.space12),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = label,
                        color = if (isSelected) accent else itemTextColor,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (isSelected) {
                        Spacer(modifier = Modifier.width(spacing.space8))
                        Icon(
                            imageVector = LucideIcons.Check,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(spacing.iconSmall)
                        )
                    }
                }
            }
        }
    }
}

// =====================================================================================
// Chọn ngày / khoảng thời gian tùy chỉnh (Compose Popup đồng bộ style hệ thống)
// =====================================================================================

private fun formatSelectedDateSubtitle(date: LocalDate, isEn: Boolean): String {
    val formattedDate = DayMonthYearFormatter.format(date)
    val dayOfWeekLabel = if (isEn) {
        date.dayOfWeek.getDisplayName(JavaTextStyle.SHORT, Locale.ENGLISH)
    } else {
        when (date.dayOfWeek.value) {
            1 -> "Thứ 2"
            2 -> "Thứ 3"
            3 -> "Thứ 4"
            4 -> "Thứ 5"
            5 -> "Thứ 6"
            6 -> "Thứ 7"
            else -> "Chủ nhật"
        }
    }
    return "$dayOfWeekLabel, $formattedDate"
}

private fun formatMonthYearTitle(yearMonth: YearMonth, isEn: Boolean): String {
    return if (isEn) {
        val monthName = yearMonth.month.getDisplayName(JavaTextStyle.FULL, Locale.ENGLISH)
        "$monthName ${yearMonth.year}"
    } else {
        "Tháng ${yearMonth.monthValue}, ${yearMonth.year}"
    }
}

@Composable
fun AppDatePickerPopup(
    initialMillis: Long,
    preserveTimeOfDay: Boolean,
    isEn: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val spacing = MaterialTheme.spacing
    val colors = MaterialTheme.appColors
    val typography = MaterialTheme.typography
    val zone = remember { ZoneId.systemDefault() }
    val initialDate = remember(initialMillis, zone) {
        Instant.ofEpochMilli(initialMillis).atZone(zone).toLocalDate()
    }
    var selectedDate by remember(initialDate) { mutableStateOf(initialDate) }
    var displayedMonth by remember(initialDate) { mutableStateOf(YearMonth.from(initialDate)) }
    val today = remember(zone) { LocalDate.now(zone) }
    val weekDays = remember(isEn) {
        if (isEn) listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su")
        else listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = spacing.space16)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = spacing.dialogMaxWidth)
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                shape = RoundedCornerShape(spacing.radiusLarge),
                color = colors.surfaceGrouped,
                shadowElevation = spacing.space16,
                border = BorderStroke(spacing.borderThin, colors.border)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.space16)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.space10),
                            modifier = Modifier.weight(1f)
                        ) {
                            IconBadge(
                                icon = LucideIcons.Calendar,
                                backgroundColor = WarningOrange,
                                size = spacing.iconButton,
                                iconSize = spacing.iconRegular,
                                cornerRadius = spacing.radiusSmall,
                                tint = Color.White
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(spacing.space2)) {
                                Text(
                                    text = if (isEn) "Select Date" else "Chọn ngày",
                                    style = typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textStrong,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = formatSelectedDateSubtitle(selectedDate, isEn),
                                    style = typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.activeContent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        SheetCloseButton(onClick = onDismiss)
                    }

                    Spacer(modifier = Modifier.height(spacing.space14))

                    // Calendar Card
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(spacing.radiusMedium))
                            .background(colors.surfaceRaised)
                            .padding(spacing.space12)
                    ) {
                        // Month navigation
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(spacing.iconButtonSmall)
                                    .clip(RoundedCornerShape(spacing.radiusSmall))
                                    .background(colors.controlBg)
                                    .clickable { displayedMonth = displayedMonth.minusMonths(1) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = LucideIcons.ChevronLeft,
                                    contentDescription = if (isEn) "Previous month" else "Tháng trước",
                                    tint = colors.textStrong,
                                    modifier = Modifier.size(spacing.iconSmallMedium)
                                )
                            }

                            Text(
                                text = formatMonthYearTitle(displayedMonth, isEn),
                                style = typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.textStrong,
                                textAlign = TextAlign.Center
                            )

                            Box(
                                modifier = Modifier
                                    .size(spacing.iconButtonSmall)
                                    .clip(RoundedCornerShape(spacing.radiusSmall))
                                    .background(colors.controlBg)
                                    .clickable { displayedMonth = displayedMonth.plusMonths(1) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = LucideIcons.ChevronRight,
                                    contentDescription = if (isEn) "Next month" else "Tháng sau",
                                    tint = colors.textStrong,
                                    modifier = Modifier.size(spacing.iconSmallMedium)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(spacing.space12))

                        // Weekday labels
                        Row(modifier = Modifier.fillMaxWidth()) {
                            weekDays.forEachIndexed { index, dayLabel ->
                                Text(
                                    text = dayLabel,
                                    style = typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (index >= 5) colors.activeContent.copy(alpha = 0.85f) else colors.textMuted,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(spacing.space6))

                        // 6x7 Calendar Grid (Monday first)
                        val firstOfMonth = remember(displayedMonth) { displayedMonth.atDay(1) }
                        val gridStartDate = remember(firstOfMonth) {
                            firstOfMonth.minusDays((firstOfMonth.dayOfWeek.value - 1).toLong())
                        }
                        val dayCellShape = RoundedCornerShape(spacing.radiusSmall)

                        for (row in 0 until 6) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                for (col in 0 until 7) {
                                    val cellDate = gridStartDate.plusDays((row * 7 + col).toLong())
                                    val isCurrentMonth =
                                        cellDate.month == displayedMonth.month && cellDate.year == displayedMonth.year
                                    val isSelected = cellDate == selectedDate
                                    val isToday = cellDate == today

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .padding(spacing.space2)
                                            .clip(dayCellShape)
                                            .background(
                                                when {
                                                    isSelected -> BrandPrimary
                                                    isToday -> BrandPrimary.copy(alpha = if (colors.isDark) 0.18f else 0.10f)
                                                    else -> Color.Transparent
                                                }
                                            )
                                            .then(
                                                if (isToday && !isSelected) {
                                                    Modifier.border(
                                                        width = spacing.borderThin,
                                                        color = BrandPrimary.copy(alpha = 0.45f),
                                                        shape = dayCellShape
                                                    )
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .clickable {
                                                selectedDate = cellDate
                                                if (!isCurrentMonth) {
                                                    displayedMonth = YearMonth.from(cellDate)
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = cellDate.dayOfMonth.toString(),
                                            style = typography.bodyMedium,
                                            fontWeight = when {
                                                isSelected || isToday -> FontWeight.Bold
                                                isCurrentMonth -> FontWeight.Medium
                                                else -> FontWeight.Normal
                                            },
                                            color = when {
                                                isSelected -> Color.White
                                                isToday -> colors.activeContent
                                                isCurrentMonth -> colors.textStrong
                                                else -> colors.textPlaceholder.copy(alpha = 0.45f)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(spacing.space16))

                    SheetActionButtons(
                        cancelText = if (isEn) "Cancel" else "Hủy",
                        confirmText = if (isEn) "Confirm" else "Xác nhận",
                        onCancel = onDismiss,
                        onConfirm = {
                            val c = Calendar.getInstance().apply {
                                if (preserveTimeOfDay) timeInMillis = initialMillis
                                set(Calendar.YEAR, selectedDate.year)
                                set(Calendar.MONTH, selectedDate.monthValue - 1)
                                set(Calendar.DAY_OF_MONTH, selectedDate.dayOfMonth)
                            }
                            onConfirm(c.timeInMillis)
                        },
                        confirmColor = BrandPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun AppTimePickerPopup(
    initialMillis: Long,
    isEn: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val spacing = MaterialTheme.spacing
    val colors = MaterialTheme.appColors
    val typography = MaterialTheme.typography
    val initialCal = remember(initialMillis) {
        Calendar.getInstance().apply { timeInMillis = initialMillis }
    }
    var selectedHour by remember(initialMillis) { mutableIntStateOf(initialCal.get(Calendar.HOUR_OF_DAY)) }
    var selectedMinute by remember(initialMillis) { mutableIntStateOf(initialCal.get(Calendar.MINUTE)) }

    val hourListState = rememberLazyListState(
        initialFirstVisibleItemIndex = (selectedHour - 2).coerceAtLeast(0)
    )
    val minuteListState = rememberLazyListState(
        initialFirstVisibleItemIndex = (selectedMinute - 2).coerceAtLeast(0)
    )
    val hours = remember { (0..23).toList() }
    val minutes = remember { (0..59).toList() }
    val timeItemShape = remember(spacing.radiusSmall) { RoundedCornerShape(spacing.radiusSmall) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = spacing.space16)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = spacing.dialogMaxWidth)
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                shape = RoundedCornerShape(spacing.radiusLarge),
                color = colors.surfaceGrouped,
                shadowElevation = spacing.space16,
                border = BorderStroke(spacing.borderThin, colors.border)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.space16)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.space10),
                            modifier = Modifier.weight(1f)
                        ) {
                            IconBadge(
                                icon = LucideIcons.Clock,
                                backgroundColor = WarningOrange,
                                size = spacing.iconButton,
                                iconSize = spacing.iconRegular,
                                cornerRadius = spacing.radiusSmall,
                                tint = Color.White
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(spacing.space2)) {
                                Text(
                                    text = if (isEn) "Select Time" else "Chọn thời gian",
                                    style = typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textStrong,
                                    maxLines = 1
                                )
                                Text(
                                    text = "${TwoDigitNumbers[selectedHour.coerceIn(0, 23)]}:${TwoDigitNumbers[selectedMinute.coerceIn(0, 59)]}",
                                    style = typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.activeContent,
                                    maxLines = 1
                                )
                            }
                        }
                        SheetCloseButton(onClick = onDismiss)
                    }

                    Spacer(modifier = Modifier.height(spacing.space14))

                    // Time columns card
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(spacing.radiusMedium))
                            .background(colors.surfaceRaised)
                            .padding(spacing.space12),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.space8)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (isEn) "Hour" else "Giờ",
                                style = typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textMuted
                            )
                            Spacer(modifier = Modifier.height(spacing.space6))
                            LazyColumn(
                                state = hourListState,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(spacing.buttonHeightSmall * 5),
                                verticalArrangement = Arrangement.spacedBy(spacing.space4)
                            ) {
                                items(hours, key = { it }) { hour ->
                                    val isSelected = hour == selectedHour
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(spacing.buttonHeightSmall)
                                            .clip(timeItemShape)
                                            .background(if (isSelected) BrandPrimary else Color.Transparent)
                                            .clickable { selectedHour = hour },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = TwoDigitNumbers[hour],
                                            style = typography.bodyMedium,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) Color.White else colors.textStrong
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = ":",
                            style = typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.textStrong
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (isEn) "Minute" else "Phút",
                                style = typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textMuted
                            )
                            Spacer(modifier = Modifier.height(spacing.space6))
                            LazyColumn(
                                state = minuteListState,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(spacing.buttonHeightSmall * 5),
                                verticalArrangement = Arrangement.spacedBy(spacing.space4)
                            ) {
                                items(minutes, key = { it }) { minute ->
                                    val isSelected = minute == selectedMinute
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(spacing.buttonHeightSmall)
                                            .clip(timeItemShape)
                                            .background(if (isSelected) BrandPrimary else Color.Transparent)
                                            .clickable { selectedMinute = minute },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = TwoDigitNumbers[minute],
                                            style = typography.bodyMedium,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) Color.White else colors.textStrong
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(spacing.space16))

                    SheetActionButtons(
                        cancelText = if (isEn) "Cancel" else "Hủy",
                        confirmText = if (isEn) "Confirm" else "Xác nhận",
                        onCancel = onDismiss,
                        onConfirm = {
                            val c = Calendar.getInstance().apply {
                                timeInMillis = initialMillis
                                set(Calendar.HOUR_OF_DAY, selectedHour)
                                set(Calendar.MINUTE, selectedMinute)
                                set(Calendar.SECOND, 0)
                            }
                            onConfirm(c.timeInMillis)
                        },
                        confirmColor = BrandPrimary
                    )
                }
            }
        }
    }
}

@Composable
fun CustomDatePickerDialogModal(
    initialMillis: Long,
    isEn: Boolean,
    @Suppress("UNUSED_PARAMETER") isDark: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val spacing = MaterialTheme.spacing
    val colors = MaterialTheme.appColors
    val typography = MaterialTheme.typography
    var selectedMillis by remember(initialMillis) { mutableLongStateOf(initialMillis) }
    var showDatePopup by remember { mutableStateOf(false) }

    MobileNativeBottomSheet(
        title = if (isEn) "Select Date" else "Tùy chọn ngày",
        icon = LucideIcons.Clock,
        iconColor = WarningOrange,
        onDismiss = onDismiss
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = spacing.inputHeight)
                .clip(RoundedCornerShape(spacing.radiusCompact))
                .background(colors.surfaceRaised)
                .clickable { showDatePopup = true }
                .padding(horizontal = spacing.space14),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.space10)
        ) {
            Icon(
                imageVector = LucideIcons.Clock,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(spacing.iconSmallMedium)
            )
            Text(
                text = formatMillis(selectedMillis, DayMonthYearFormatter),
                color = MaterialTheme.colorScheme.onBackground,
                style = typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(spacing.space20))

        SheetActionButtons(
            cancelText = if (isEn) "Cancel" else "Hủy",
            confirmText = if (isEn) "Confirm" else "Xác nhận",
            onCancel = onDismiss,
            onConfirm = { onConfirm(selectedMillis) },
            confirmColor = BrandPrimary
        )
    }

    if (showDatePopup) {
        AppDatePickerPopup(
            initialMillis = selectedMillis,
            preserveTimeOfDay = false,
            isEn = isEn,
            onDismiss = { showDatePopup = false },
            onConfirm = { pickedMillis ->
                selectedMillis = pickedMillis
                showDatePopup = false
            }
        )
    }
}

private enum class RangePickerModalTarget {
    FROM_DATE,
    FROM_TIME,
    TO_DATE,
    TO_TIME
}

@Composable
fun CustomRangePickerDialogModal(
    initialFromMillis: Long,
    initialToMillis: Long,
    isEn: Boolean,
    @Suppress("UNUSED_PARAMETER") isDark: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Long, Long) -> Unit
) {
    val spacing = MaterialTheme.spacing
    var fromMillis by remember(initialFromMillis) { mutableLongStateOf(initialFromMillis) }
    var toMillis by remember(initialToMillis) { mutableLongStateOf(initialToMillis) }
    var activePopupTarget by remember { mutableStateOf<RangePickerModalTarget?>(null) }

    MobileNativeBottomSheet(
        title = if (isEn) "Custom Time Range" else "Tùy chỉnh thời gian",
        icon = LucideIcons.Clock,
        iconColor = WarningOrange,
        onDismiss = onDismiss
    ) {
        RangeDateTimeRow(
            label = if (isEn) "From" else "Từ thời gian",
            millis = fromMillis,
            onPickDate = { activePopupTarget = RangePickerModalTarget.FROM_DATE },
            onPickTime = { activePopupTarget = RangePickerModalTarget.FROM_TIME }
        )

        Spacer(modifier = Modifier.height(spacing.space12))

        RangeDateTimeRow(
            label = if (isEn) "To" else "Đến thời gian",
            millis = toMillis,
            onPickDate = { activePopupTarget = RangePickerModalTarget.TO_DATE },
            onPickTime = { activePopupTarget = RangePickerModalTarget.TO_TIME }
        )

        Spacer(modifier = Modifier.height(spacing.space20))

        SheetActionButtons(
            cancelText = if (isEn) "Cancel" else "Hủy",
            confirmText = if (isEn) "Confirm" else "Xác nhận",
            onCancel = onDismiss,
            onConfirm = { onConfirm(fromMillis, toMillis) },
            confirmColor = BrandPrimary
        )
    }

    when (activePopupTarget) {
        RangePickerModalTarget.FROM_DATE -> {
            AppDatePickerPopup(
                initialMillis = fromMillis,
                preserveTimeOfDay = true,
                isEn = isEn,
                onDismiss = { activePopupTarget = null },
                onConfirm = { pickedMillis ->
                    fromMillis = pickedMillis
                    activePopupTarget = null
                }
            )
        }
        RangePickerModalTarget.FROM_TIME -> {
            AppTimePickerPopup(
                initialMillis = fromMillis,
                isEn = isEn,
                onDismiss = { activePopupTarget = null },
                onConfirm = { pickedMillis ->
                    fromMillis = pickedMillis
                    activePopupTarget = null
                }
            )
        }
        RangePickerModalTarget.TO_DATE -> {
            AppDatePickerPopup(
                initialMillis = toMillis,
                preserveTimeOfDay = true,
                isEn = isEn,
                onDismiss = { activePopupTarget = null },
                onConfirm = { pickedMillis ->
                    toMillis = pickedMillis
                    activePopupTarget = null
                }
            )
        }
        RangePickerModalTarget.TO_TIME -> {
            AppTimePickerPopup(
                initialMillis = toMillis,
                isEn = isEn,
                onDismiss = { activePopupTarget = null },
                onConfirm = { pickedMillis ->
                    toMillis = pickedMillis
                    activePopupTarget = null
                }
            )
        }
        null -> Unit
    }
}

/** Nhãn + 2 ô chọn [ngày | giờ] (chia theo weight để vừa cả màn hình 320dp) */
@Composable
private fun RangeDateTimeRow(
    label: String,
    millis: Long,
    onPickDate: () -> Unit,
    onPickTime: () -> Unit
) {
    val spacing = MaterialTheme.spacing
    Text(
        text = label,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.labelMedium
    )
    Spacer(modifier = Modifier.height(spacing.space6))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing.space8)
    ) {
        PickerField(
            text = formatMillis(millis, DayMonthYearFormatter),
            onClick = onPickDate,
            modifier = Modifier.weight(1.4f)
        )
        PickerField(
            text = formatMillis(millis, HourMinuteFormatter),
            onClick = onPickTime,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun PickerField(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = MaterialTheme.spacing
    Box(
        modifier = modifier
            .heightIn(min = spacing.iconButtonLarge)
            .clip(RoundedCornerShape(spacing.radiusCompact))
            .background(MaterialTheme.appColors.surfaceRaised)
            .clickable(onClick = onClick)
            .padding(horizontal = spacing.space12),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = text,
            color = MaterialTheme.colorScheme.onBackground,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
