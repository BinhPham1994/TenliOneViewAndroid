package com.tenli.oneview.ui.features.event.detail

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.view.OrientationEventListener
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.Coil
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.memory.MemoryCache
import coil.request.ImageRequest
import coil.size.Precision
import com.tenli.oneview.R
import com.tenli.oneview.data.local.MonitorCacheManager
import com.tenli.oneview.data.local.UserSession
import com.tenli.oneview.model.network.EventData
import com.tenli.oneview.ui.component.AnchoredFilterDropdownMenu
import com.tenli.oneview.ui.component.AppConfirmDialog
import com.tenli.oneview.ui.component.CommonEmptyState
import com.tenli.oneview.ui.component.CustomDatePickerDialogModal
import com.tenli.oneview.ui.component.CustomRangePickerDialogModal
import com.tenli.oneview.ui.component.EventCardSkeletonList
import com.tenli.oneview.ui.component.FilterCellRow
import com.tenli.oneview.ui.component.LiveStreamPlayer
import com.tenli.oneview.ui.component.MediaStageEmptyState
import com.tenli.oneview.ui.component.MobileEventCard
import com.tenli.oneview.ui.component.MobileSectionHeader
import com.tenli.oneview.ui.component.MobileTopPopupManager
import com.tenli.oneview.ui.component.SheetCloseButton
import com.tenli.oneview.ui.component.VideoFrameImage
import com.tenli.oneview.ui.component.VideoPlayer
import com.tenli.oneview.ui.component.WaveDotsLoading
import com.tenli.oneview.ui.component.ZoomableMediaBox
import com.tenli.oneview.ui.component.rememberIsEnglish
import com.tenli.oneview.ui.features.event.buildCameraNameMap
import com.tenli.oneview.ui.features.event.cameraUuidOrNull
import com.tenli.oneview.ui.features.event.formatEventTimeOnly
import com.tenli.oneview.ui.features.event.isPlateBlacklisted
import com.tenli.oneview.ui.features.event.uniqueKey
import com.tenli.oneview.ui.theme.BrandActiveNavDark
import com.tenli.oneview.ui.theme.BrandLight
import com.tenli.oneview.ui.theme.LucideIcons
import com.tenli.oneview.ui.theme.OrangeDeep
import com.tenli.oneview.ui.theme.Slate900
import com.tenli.oneview.ui.theme.WarningAmberDeep
import com.tenli.oneview.ui.theme.WarningOrange
import com.tenli.oneview.ui.theme.appColors
import com.tenli.oneview.ui.theme.caption
import com.tenli.oneview.ui.theme.spacing
import com.tenli.oneview.ui.utils.AiTypeHelper
import com.tenli.oneview.ui.utils.MediaActionHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun EventInfoBoard(
    display: EventDetailDisplay,
    isEn: Boolean,
    isDownloading: Boolean,
    isSharing: Boolean,
    isRelatedPlatesOpen: Boolean,
    expandedCropUrl: String?,
    onCropClick: (String) -> Unit,
    onCropDismiss: () -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    onToggleRelatedPlates: () -> Unit,
    onReport: () -> Unit
) {
    val context = LocalContext.current
    val spacing = MaterialTheme.spacing
    val colors = MaterialTheme.appColors

    val legacyStoragePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onDownload()
        } else {
            MobileTopPopupManager.warning(
                if (isEn) "Storage permission is required to save media" else "Cần cấp quyền bộ nhớ để lưu vào Thư viện"
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.space16, vertical = spacing.space12),
        verticalArrangement = Arrangement.spacedBy(spacing.space2)
    ) {
        // 1. Biển số xe (if present)
        if (display.plateNumber.isNotEmpty()) {
            EventInfoDataRow(label = if (isEn) "License plate" else "Biển số xe") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.space8)
                ) {
                    PlateBadgePill(plate = display.plateNumber, isBlacklist = display.isPlateBlacklist)
                    val copyBtnShape = remember(spacing.radiusTiny) { RoundedCornerShape(spacing.radiusTiny) }
                    Box(
                        modifier = Modifier
                            .size(spacing.space24 + spacing.space2)
                            .clip(copyBtnShape)
                            .background(colors.controlBg)
                            .clickable {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                clipboard?.setPrimaryClip(ClipData.newPlainText("plate", display.plateNumber))
                                MobileTopPopupManager.success(
                                    if (isEn) "Copied: ${display.plateNumber}" else "Đã sao chép biển số: ${display.plateNumber}"
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = LucideIcons.Copy,
                            contentDescription = "Copy plate",
                            tint = colors.textMuted,
                            modifier = Modifier.size(spacing.iconXSmall)
                        )
                    }
                }
            }
        }

        // 1b. Mã đơn hàng (QR) — đồng bộ BaseAiEventDetailModal.vue (.qrcode-data-item)
        if (display.isQrOrder) {
            EventInfoDataRow(label = if (isEn) "Order / QR Code" else "Mã đơn hàng (QR)") {
                if (display.qrCodeText.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.space8)
                    ) {
                        ColoredLabelBadge(text = display.qrCodeText, color = display.qrBadgeColor)
                        val copyBtnShape = remember(spacing.radiusTiny) { RoundedCornerShape(spacing.radiusTiny) }
                        Box(
                            modifier = Modifier
                                .size(spacing.space24 + spacing.space2)
                                .clip(copyBtnShape)
                                .background(colors.controlBg)
                                .clickable {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    clipboard?.setPrimaryClip(ClipData.newPlainText("order_code", display.qrCodeText))
                                    MobileTopPopupManager.success(
                                        if (isEn) "Copied order code: ${display.qrCodeText}"
                                        else "Đã sao chép mã đơn hàng: ${display.qrCodeText}"
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = LucideIcons.Copy,
                                contentDescription = if (isEn) "Copy order code" else "Sao chép mã đơn hàng",
                                tint = colors.textMuted,
                                modifier = Modifier.size(spacing.iconXSmall)
                            )
                        }
                    }
                } else {
                    InfoValueText(
                        text = if (isEn) "Unread QR code" else "Chưa đọc được mã",
                        color = colors.textMuted,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // 1c. Mã Container & Mã ISO — đồng bộ BaseAiEventDetailModal.vue (.container-data-item / .container-iso-data-item)
        if (display.isContainer) {
            EventInfoDataRow(label = if (isEn) "Container Code" else "Mã Container") {
                if (display.containerCodeText.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.space8)
                    ) {
                        ColoredLabelBadge(text = display.containerCodeText, color = display.containerBadgeColor)
                        val copyBtnShape = remember(spacing.radiusTiny) { RoundedCornerShape(spacing.radiusTiny) }
                        Box(
                            modifier = Modifier
                                .size(spacing.space24 + spacing.space2)
                                .clip(copyBtnShape)
                                .background(colors.controlBg)
                                .clickable {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    clipboard?.setPrimaryClip(ClipData.newPlainText("container_code", display.containerCodeText))
                                    MobileTopPopupManager.success(
                                        if (isEn) "Copied container code: ${display.containerCodeText}"
                                        else "Đã sao chép mã container: ${display.containerCodeText}"
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = LucideIcons.Copy,
                                contentDescription = if (isEn) "Copy container code" else "Sao chép mã container",
                                tint = colors.textMuted,
                                modifier = Modifier.size(spacing.iconXSmall)
                            )
                        }
                    }
                } else {
                    InfoValueText(
                        text = if (isEn) "Unread code" else "Chưa đọc được mã",
                        color = colors.textMuted,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            if (display.containerIsoCode.isNotEmpty()) {
                EventInfoDataRow(label = if (isEn) "ISO Code" else "Mã ISO") {
                    val isoShape = remember(spacing.radiusXSmall) { RoundedCornerShape(spacing.radiusXSmall) }
                    Box(
                        modifier = Modifier
                            .clip(isoShape)
                            .background(colors.controlBg)
                            .border(spacing.borderThin, colors.border, isoShape)
                            .padding(horizontal = spacing.space8, vertical = spacing.space3)
                    ) {
                        Text(
                            text = display.containerIsoCode,
                            color = colors.textStrong,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // 2. Face Recognition: Định danh + Nhóm (FaceEventDetailFrame.vue)
        display.face?.let { face ->
            EventInfoDataRow(label = if (isEn) "Identity" else "Định danh") {
                if (face.showNameBadge) {
                    ColoredLabelBadge(text = face.profileName, color = face.groupColor)
                } else {
                    InfoValueText(text = face.profileName)
                }
            }
            EventInfoDataRow(label = if (isEn) "Group" else "Nhóm") {
                InfoValueText(text = face.groupName)
            }
        }

        // 3. Uniform Detection: Định danh + Trang phục (UniformEventDetailFrame.vue)
        display.uniform?.let { uniform ->
            EventInfoDataRow(label = if (isEn) "Identity" else "Định danh") {
                if (uniform.isIdentified) {
                    ColoredLabelBadge(text = uniform.personName, color = uniform.color)
                } else {
                    InfoValueText(text = uniform.personName, color = colors.textMuted, fontWeight = FontWeight.Medium)
                }
            }
            if (uniform.uniformLabel.isNotEmpty()) {
                EventInfoDataRow(label = if (isEn) "Uniform" else "Trang phục") {
                    ColoredLabelBadge(text = uniform.uniformLabel, color = uniform.color)
                }
            }
        }

        // 4. Fire & Smoke: Loại cảnh báo (FireEventDetailFrame.vue)
        display.fireAlertLabel?.let { label ->
            EventInfoDataRow(label = if (isEn) "Alert type" else "Loại cảnh báo") {
                InfoValueText(text = label)
            }
        }

        // 5. Crowd Detection: Số lượng người / Ngưỡng cảnh báo (CrowdEventDetailFrame.vue)
        display.crowd?.let { crowd ->
            EventInfoDataRow(label = if (isEn) "People count" else "Số lượng người") {
                InfoValueText(text = crowd.countText, color = colors.success, fontWeight = FontWeight.Bold)
            }
            crowd.thresholdText?.let { threshold ->
                EventInfoDataRow(label = if (isEn) "Threshold" else "Ngưỡng cảnh báo") {
                    InfoValueText(text = threshold)
                }
            }
        }

        // 6. Vehicle Attributes (Loại phương tiện, Màu xe, Hãng xe, Tốc độ) & 7. Khu vực (Zone)
        OptionalInfoRow(label = if (isEn) "Vehicle type" else "Loại phương tiện", value = display.vehicleType)
        OptionalInfoRow(label = if (isEn) "Vehicle color" else "Màu xe", value = display.vehicleColor)
        OptionalInfoRow(label = if (isEn) "Brand" else "Hãng xe", value = display.vehicleBrand)
        OptionalInfoRow(label = if (isEn) "Speed" else "Tốc độ", value = display.vehicleSpeed)
        OptionalInfoRow(label = if (isEn) "Zone" else "Khu vực", value = display.zoneName)

        // 8. Thời gian (.time-data-item)
        EventInfoDataRow(label = if (isEn) "Time" else "Thời gian") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.space6)
            ) {
                InfoValueText(text = display.formattedTime, fontWeight = FontWeight.Bold)
                if (display.formattedDate.isNotEmpty()) {
                    InfoValueText(text = display.formattedDate, color = colors.textMuted, fontWeight = FontWeight.Medium)
                }
            }
        }

        // 9. Vị trí (.location-data-item)
        EventInfoDataRow(label = if (isEn) "Location" else "Vị trí") {
            InfoValueText(
                text = display.locationText,
                textAlign = TextAlign.End,
                maxLines = 2,
                modifier = Modifier.widthIn(max = LocationMaxWidth)
            )
        }

        // 10. Ảnh minh chứng (.crop-data-item)
        if (display.cropUrls.isNotEmpty()) {
            EventInfoDataRow(label = if (isEn) "Target photo" else "Ảnh minh chứng") {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(spacing.space8),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    display.cropUrls.forEach { url ->
                        EvidenceCropThumbnail(
                            url = url,
                            isExpanded = expandedCropUrl == url,
                            onClick = { onCropClick(url) },
                            onDismiss = onCropDismiss
                        )
                    }
                }
            }
        }

        // 11. Hành động (.action-data-item)
        EventInfoDataRow(label = if (isEn) "Actions" else "Hành động") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.space8),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Download Image / Video directly to Gallery (.download-btn)
                PwaActionButton(
                    icon = LucideIcons.Download,
                    bgColor = if (isDownloading) colors.accent.copy(alpha = 0.55f) else colors.accent,
                    onClick = {
                        if (!isDownloading) {
                            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                                ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                                ) != PackageManager.PERMISSION_GRANTED
                            ) {
                                legacyStoragePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                            } else {
                                onDownload()
                            }
                        }
                    }
                )

                // Share Event with Annotated Photo (.share-btn)
                PwaActionButton(
                    icon = LucideIcons.Share2,
                    bgColor = if (isSharing) colors.success.copy(alpha = 0.55f) else colors.success,
                    onClick = {
                        if (!isSharing) onShare()
                    }
                )

                // Related License Plates Toggle Button (.lpr-btn)
                if (display.canShowRelatedPlates) {
                    PwaActionButton(
                        icon = LucideIcons.Barcode,
                        bgColor = if (isRelatedPlatesOpen) WarningAmberDeep else colors.warning,
                        onClick = onToggleRelatedPlates
                    )
                }

                // Report Wrong Event Button (.report-btn)
                PwaActionButton(
                    icon = LucideIcons.AlertTriangle,
                    bgColor = colors.error,
                    onClick = onReport
                )
            }
        }
    }
}

/** Ảnh minh chứng 48dp, chạm để phóng to trong popup (giới hạn kích thước giải mã theo popup) */
@Composable
internal fun EvidenceCropThumbnail(
    url: String,
    isExpanded: Boolean,
    onClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val spacing = MaterialTheme.spacing
    val colors = MaterialTheme.appColors
    val thumbShape = remember(spacing.radiusSmall) { RoundedCornerShape(spacing.radiusSmall) }
    val thumbSize = spacing.space48

    // Không giải mã ảnh gốc: giới hạn theo kích thước popup lớn nhất, chỉ thu nhỏ (không phóng to ảnh nhỏ)
    val decodeSizePx = remember(density) { with(density) { CropPopupMaxWidth.roundToPx() } }
    val request = remember(url, decodeSizePx) {
        ImageRequest.Builder(context)
            .data(url)
            .size(decodeSizePx)
            .precision(Precision.INEXACT)
            .allowHardware(true)
            .crossfade(false)
            .memoryCacheKey("${url}_crop_$decodeSizePx")
            .diskCacheKey(url.substringBefore('?'))
            .build()
    }

    val currentPainter = rememberAsyncImagePainter(model = request)
    if (currentPainter.state is AsyncImagePainter.State.Success) {
        var keepPopupMounted by remember(url) { mutableStateOf(false) }
        var animateIn by remember(url) { mutableStateOf(false) }

        LaunchedEffect(isExpanded) {
            if (isExpanded) {
                keepPopupMounted = true
                animateIn = true
            } else if (keepPopupMounted) {
                animateIn = false
                delay(180)
                keepPopupMounted = false
            }
        }

        Box {
            Image(
                painter = currentPainter,
                contentDescription = "Evidence Crop",
                modifier = Modifier
                    .size(thumbSize)
                    .clip(thumbShape)
                    .background(colors.thumbnailBg)
                    .border(width = spacing.borderThick, color = colors.border, shape = thumbShape)
                    .clickable(onClick = onClick),
                contentScale = ContentScale.Crop
            )

            if (keepPopupMounted) {
                val popupScaleState = animateFloatAsState(
                    targetValue = if (animateIn) 1f else 0.65f,
                    animationSpec = tween(
                        durationMillis = if (animateIn) 240 else 170,
                        easing = if (animateIn) PopupInEasing else StandardEasing
                    ),
                    label = "cropZoomScale"
                )
                val popupAlphaState = animateFloatAsState(
                    targetValue = if (animateIn) 1f else 0f,
                    animationSpec = tween(durationMillis = if (animateIn) 200 else 160),
                    label = "cropZoomAlpha"
                )
                val shadowPadPx = with(density) { spacing.space10.roundToPx() }
                val popupShape = remember(spacing.radiusCompact) { RoundedCornerShape(spacing.radiusCompact) }

                Popup(
                    alignment = Alignment.CenterEnd,
                    offset = IntOffset(x = shadowPadPx, y = 0),
                    onDismissRequest = onDismiss
                ) {
                    val intrinsicSize = currentPainter.intrinsicSize
                    val isSizeValid = intrinsicSize != Size.Unspecified && intrinsicSize.width > 0f && intrinsicSize.height > 0f
                    val imgModifier = if (isSizeValid) {
                        Modifier
                            .widthIn(max = CropPopupMaxWidth)
                            .heightIn(max = CropPopupMaxHeight)
                            .aspectRatio(intrinsicSize.width / intrinsicSize.height, matchHeightConstraintsFirst = false)
                    } else {
                        Modifier.size(CropPopupFallbackSize)
                    }

                    Box(
                        modifier = Modifier
                            .padding(spacing.space10)
                            .graphicsLayer {
                                val scale = popupScaleState.value
                                scaleX = scale
                                scaleY = scale
                                alpha = popupAlphaState.value
                                transformOrigin = TransformOrigin(1f, 0.5f)
                            }
                    ) {
                        Image(
                            painter = currentPainter,
                            contentDescription = "Zoomed Crop",
                            modifier = imgModifier
                                .shadow(spacing.space16, popupShape)
                                .clip(popupShape)
                                .background(Slate900)
                                .clickable(onClick = onDismiss),
                            contentScale = ContentScale.Fit
                        )
                    }
                }
            }
        }
    } else {
        Box(
            modifier = Modifier
                .size(thumbSize)
                .clip(thumbShape)
                .background(colors.thumbnailBg)
        )
    }
}

// =============================================================================================
// Related license plates (.related-plates-section)
// =============================================================================================

@Composable
internal fun RelatedPlatesSection(
    plates: List<EventData>,
    isLoading: Boolean,
    activeEventId: Int,
    isEn: Boolean,
    onClose: () -> Unit,
    onSelect: (EventData) -> Unit
) {
    val spacing = MaterialTheme.spacing
    val colors = MaterialTheme.appColors
    val closeBtnShape = remember(spacing.radiusTiny) { RoundedCornerShape(spacing.radiusTiny) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = spacing.space18)
    ) {
        MobileSectionHeader(
            title = if (isEn) "Related license plates" else "Biển số liên quan",
            trailingContent = {
                Box(
                    modifier = Modifier
                        .size(spacing.space24)
                        .clip(closeBtnShape)
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = LucideIcons.X,
                        contentDescription = "Close related plates",
                        tint = colors.textMuted,
                        modifier = Modifier.size(spacing.iconXSmall)
                    )
                }
            }
        )

        SectionCard {
            when {
                isLoading -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(PlatesLoadingHeight),
                    contentAlignment = Alignment.Center
                ) {
                    WaveDotsLoading()
                }

                plates.isEmpty() -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = spacing.space24),
                    contentAlignment = Alignment.Center
                ) {
                    CommonEmptyState(
                        text = if (isEn) "No related license plates found" else "Không tìm thấy biển số liên quan"
                    )
                }

                else -> LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(spacing.space12),
                    horizontalArrangement = Arrangement.spacedBy(spacing.space10)
                ) {
                    items(
                        items = plates,
                        key = { "plate_${it.uniqueKey()}" },
                        contentType = { "related_plate_card" }
                    ) { plateEv ->
                        RelatedPlateCard(
                            plateEvent = plateEv,
                            isActive = plateEv.id == activeEventId,
                            onClick = { onSelect(plateEv) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RelatedPlateCard(plateEvent: EventData, isActive: Boolean, onClick: () -> Unit) {
    val spacing = MaterialTheme.spacing
    val colors = MaterialTheme.appColors
    val cardShape = remember(spacing.radiusCompact) { RoundedCornerShape(spacing.radiusCompact) }
    val thumbShape = remember(spacing.radiusSmall) { RoundedCornerShape(spacing.radiusSmall) }
    val plateText = remember(plateEvent) { plateEvent.data?.plate?.plate ?: plateEvent.data?.plate?.number ?: "---" }
    val timeText = remember(plateEvent) { formatEventTimeOnly(plateEvent.time) }
    val snapshotUrl = remember(plateEvent) {
        AiTypeHelper.getFullImageUrl(plateEvent, UserSession.domain)
            .ifEmpty { AiTypeHelper.getSnapshotUrl(plateEvent, UserSession.domain) }
    }

    Column(
        modifier = Modifier
            .width(RelatedPlateCardWidth)
            .clip(cardShape)
            .background(
                if (isActive) colors.accent.copy(alpha = if (colors.isDark) 0.14f else 0.10f)
                else colors.surfaceRaised
            )
            .border(
                width = if (isActive) spacing.borderThick else spacing.borderMedium,
                color = if (isActive) colors.accent else colors.border,
                shape = cardShape
            )
            .clickable(onClick = onClick)
            .padding(spacing.space8),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.space6)
    ) {
        VideoFrameImage(
            url = snapshotUrl.ifEmpty { null },
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(thumbShape),
            contentScale = ContentScale.Crop,
            targetWidthPx = 360,
            targetHeightPx = 202
        )
        PlateBadgePill(plate = plateText, isBlacklist = plateEvent.isPlateBlacklisted)
        Text(
            text = timeText,
            style = MaterialTheme.typography.caption,
            color = colors.textMuted,
            fontWeight = FontWeight.Medium
        )
    }
}

// =============================================================================================
// Related events header button & bottom sheet overlay (covering content below 16:9 media frame)
// =============================================================================================


@Composable
internal fun SectionCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val spacing = MaterialTheme.spacing
    val cardShape = remember(spacing.radiusMedium) { RoundedCornerShape(spacing.radiusMedium) }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.space10)
            .padding(bottom = spacing.space20),
        color = MaterialTheme.appColors.surface,
        shape = cardShape,
        content = content
    )
}

/** 1 dòng "nhãn — giá trị" trong bảng thông tin sự kiện */
@Composable
internal fun EventInfoDataRow(
    label: String,
    content: @Composable () -> Unit
) {
    val spacing = MaterialTheme.spacing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = spacing.space32)
            .padding(vertical = spacing.space5),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = MaterialTheme.appColors.textMuted,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.width(spacing.space12))
        // weight(fill = false): giá trị dài tự co lại thay vì đẩy tràn nhãn trên máy màn nhỏ
        Box(modifier = Modifier.weight(1f, fill = false), contentAlignment = Alignment.CenterEnd) {
            content()
        }
    }
}

/** Dòng thông tin chỉ hiển thị khi có giá trị */
@Composable
internal fun OptionalInfoRow(label: String, value: String) {
    if (value.isEmpty()) return
    EventInfoDataRow(label = label) {
        InfoValueText(text = value)
    }
}

/** Giá trị trong bảng thông tin (mặc định: chữ đậm màu textStrong) */
@Composable
internal fun InfoValueText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.appColors.textStrong,
    fontWeight: FontWeight = FontWeight.SemiBold,
    textAlign: TextAlign? = null,
    maxLines: Int = 2
) {
    Text(
        text = text,
        color = color,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = fontWeight,
        textAlign = textAlign,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

/** Nhãn chữ trắng trên nền màu (tên người theo màu nhóm, nhãn đồng phục) */
@Composable
internal fun ColoredLabelBadge(text: String, color: Color) {
    val spacing = MaterialTheme.spacing
    val badgeShape = remember(spacing.radiusXSmall) { RoundedCornerShape(spacing.radiusXSmall) }
    Box(
        modifier = Modifier
            .clip(badgeShape)
            .background(color)
            .padding(horizontal = spacing.space8, vertical = spacing.space3)
    ) {
        Text(
            text = text,
            color = MaterialTheme.appColors.onAccent,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun PwaActionButton(
    icon: ImageVector,
    bgColor: Color,
    onClick: () -> Unit
) {
    val spacing = MaterialTheme.spacing
    val btnShape = remember(spacing.radiusSmall) { RoundedCornerShape(spacing.radiusSmall) }
    Box(
        modifier = Modifier
            .size(spacing.space32 + spacing.space2)
            .clip(btnShape)
            .background(bgColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.appColors.onAccent,
            modifier = Modifier.size(spacing.iconSmallMedium)
        )
    }
}

@Composable
internal fun PlateBadgePill(
    plate: String,
    isBlacklist: Boolean
) {
    val spacing = MaterialTheme.spacing
    val colors = MaterialTheme.appColors
    val pillShape = remember(spacing.radiusTiny) { RoundedCornerShape(spacing.radiusTiny) }
    Box(
        modifier = Modifier
            .clip(pillShape)
            .background(if (isBlacklist) colors.error else OrangeDeep)
            .padding(horizontal = spacing.space8, vertical = spacing.space3),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = plate,
            color = colors.onAccent,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            letterSpacing = PlateLetterSpacing,
            maxLines = 1
        )
    }
}
