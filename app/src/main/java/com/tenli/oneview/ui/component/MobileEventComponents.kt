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
import androidx.compose.foundation.layout.fillMaxHeight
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
// Hằng số dùng chung trong file
// =====================================================================================

private val UUID_REGEX = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")

/** Màu nền popup cảnh báo (.ant-message-warning #C94A08) – palette chưa có tông cam cháy này. */
internal val PopupWarningBg = Color(0xFFC94A08)

/** Nền thẻ sự kiện đang được chọn trong Dark mode (#1E3A5F). Light mode dùng [BrandContainer]. */
private val SelectedCardBgDark = Color(0xFF1E3A5F)

/** Bóng chữ nhẹ trên popup màu (giữ độ đọc tốt trên nền đỏ/cam/xanh) */
internal val PopupTextStyle = TextStyle(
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

/** Độ dày & màu khung bounding box (px) đồng bộ với màn hình Chi tiết sự kiện */
private const val BOUNDING_BOX_STROKE_PX = 4f
private val BoundingBoxStroke = Stroke(width = BOUNDING_BOX_STROKE_PX)
private val GridBoundingBoxPalette = listOf(
    Color(0xFFFF4D4F),
    Color(0xFF38DD0F),
    Color(0xFF1890FF),
    Color(0xFFFAAD14),
    Color(0xFF13C2C2),
    Color(0xFFEB2F96)
)
private const val GRID_BOTTOM_SCRIM_HEIGHT_FRACTION = 0.42f

/** Chuỗi số 2 chữ số (00..59) tính sẵn cho bộ chọn giờ/phút (tránh String.format khi cuộn) */
internal val TwoDigitNumbers = Array(60) { it.toString().padStart(2, '0') }

/** Số dòng tối đa hiển thị trong dropdown trước khi phải cuộn */
internal const val DROPDOWN_MAX_VISIBLE_ITEMS = 6

// --- Animation overlay (scrim fade trước, sheet trượt lên sau) ---
internal val OverlayEnterEasing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
internal val OverlayExitEasing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
internal val ScrimEnterTransition: EnterTransition = fadeIn(animationSpec = tween(durationMillis = 200))
internal val ScrimExitTransition: ExitTransition = fadeOut(animationSpec = tween(durationMillis = 260))
internal val SheetEnterTransition: EnterTransition = slideInVertically(
    initialOffsetY = { fullHeight -> fullHeight },
    animationSpec = tween(durationMillis = 360, easing = OverlayEnterEasing)
)
internal val SheetExitTransition: ExitTransition = slideOutVertically(
    targetOffsetY = { fullHeight -> fullHeight },
    animationSpec = tween(durationMillis = 300, easing = OverlayExitEasing)
)
internal const val SCRIM_LEAD_MS = 130L
internal const val SHEET_EXIT_LEAD_MS = 80L
internal const val SCRIM_EXIT_MS = 280L

// --- Animation popup top ---
internal val PopupEnterTransition: EnterTransition = slideInVertically(
    initialOffsetY = { -it / 2 },
    animationSpec = tween(durationMillis = 200, easing = OverlayEnterEasing)
) + scaleIn(
    initialScale = 0.96f,
    animationSpec = tween(durationMillis = 200, easing = OverlayEnterEasing)
) + fadeIn(animationSpec = tween(durationMillis = 160))
internal val PopupExitTransition: ExitTransition = slideOutVertically(
    targetOffsetY = { -it / 2 },
    animationSpec = tween(durationMillis = 170)
) + scaleOut(
    targetScale = 0.96f,
    animationSpec = tween(durationMillis = 170)
) + fadeOut(animationSpec = tween(durationMillis = 150))

// --- Định dạng thời gian (java.time: thread-safe, tạo 1 lần) ---
internal val TimeSecondsFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")
internal val HourMinuteFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
internal val DayMonthYearFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

internal fun formatMillis(millis: Long, formatter: DateTimeFormatter): String =
    formatter.format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))

// =====================================================================================

/**
 * Lớp nền mờ (fade) + nội dung sheet (trượt từ dưới lên + hỗ trợ vuốt từ trên xuống để đóng khi [dismissible] = true) –
 * dùng chung cho host và chế độ fallback.
 */
@Composable
internal fun OverlayLayers(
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
        SideEffect {
            host.updateDismissible(key, dismissible)
        }
        DisposableEffect(host, key) {
            host.show(
                key = key,
                dismissible = currentDismissible,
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
    val pillShape = remember(spacing.radiusSmall) { RoundedCornerShape(spacing.radiusSmall) }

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
                            .background(colors.accent)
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
                            color = colors.onAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 180.dp)
                        )
                        Box(
                            modifier = Modifier
                                .size(spacing.space20)
                                .clip(CircleShape)
                                .background(colors.onAccent.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = LucideIcons.X,
                                contentDescription = if (isEn) "Remove filter ${chip.label}" else "Bỏ lọc ${chip.label}",
                                tint = colors.onAccent,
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
                .clip(thumbShape),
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
    ) {
        VideoFrameImage(
            url = images.fullImageUrl,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            targetWidthPx = imageWidthPx,
            targetHeightPx = imageHeightPx
        )

        // Lớp gradient tối đáy nằm DƯỚI khung bounding box để khung đỏ ở mép dưới (vd. biển số xe) không bị phủ đen làm mờ
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(GRID_BOTTOM_SCRIM_HEIGHT_FRACTION)
                .background(GridBottomScrimBrush)
        )

        // Vẽ khung bounding box trên lớp gradient (và dưới chữ/badge) để độ rõ đồng nhất với màn Chi tiết sự kiện
        if (boxes.isNotEmpty()) {
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .boundingBoxes(boxes)
            )
        }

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

        // Bottom text/badge overlay (nằm trên khung bounding box để chữ luôn rõ nét)
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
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
    boxes.forEachIndexed { index, boxArr ->
        if (boxArr.size >= 4) {
            val minX = boxArr[0]
            val minY = boxArr[1]
            val maxX = boxArr[2]
            val maxY = boxArr[3]
            drawRect(
                color = GridBoundingBoxPalette[index % GridBoundingBoxPalette.size],
                topLeft = Offset(minX * size.width, minY * size.height),
                size = Size((maxX - minX) * size.width, (maxY - minY) * size.height),
                style = BoundingBoxStroke
            )
        }
    }
}

private val gridEventTimeCache = android.util.LruCache<Long, Pair<String, String>>(256)
@Volatile private var gridCachedTodayEpochDay: Long = Long.MIN_VALUE
@Volatile private var gridCachedZoneId: String = ""
@Volatile private var gridCachedTodayStartMs: Long = 0L
@Volatile private var gridCachedTodayEndMs: Long = 0L

private fun formatGridEventTimeAndDate(timeSeconds: Double, isEn: Boolean): Pair<String, String> {
    if (timeSeconds <= 0) return Pair("", "")
    val timeMs = if (timeSeconds < 1e11) (timeSeconds * 1000).toLong() else timeSeconds.toLong()
    val timeSec = timeMs / 1000L

    val zone = ZoneId.systemDefault()
    val zoneId = zone.id
    val nowMs = System.currentTimeMillis()
    if (zoneId != gridCachedZoneId || nowMs < gridCachedTodayStartMs || nowMs >= gridCachedTodayEndMs) {
        val today = LocalDate.now(zone)
        val epochDay = today.toEpochDay()
        if (epochDay != gridCachedTodayEpochDay || zoneId != gridCachedZoneId) {
            gridEventTimeCache.evictAll()
            gridCachedTodayEpochDay = epochDay
            gridCachedZoneId = zoneId
        }
        gridCachedTodayStartMs = today.atStartOfDay(zone).toInstant().toEpochMilli()
        gridCachedTodayEndMs = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    }

    val cacheKey = (timeSec shl 1) or (if (isEn) 1L else 0L)
    gridEventTimeCache.get(cacheKey)?.let { return it }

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

