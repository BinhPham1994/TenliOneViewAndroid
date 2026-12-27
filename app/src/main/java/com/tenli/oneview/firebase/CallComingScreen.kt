package com.tenli.oneview.firebase

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.tenli.oneview.R
import com.tenli.oneview.data.local.UserSession
import com.tenli.oneview.model.network.AIServiceModel
import com.tenli.oneview.model.network.BsProfileGroupModel
import com.tenli.oneview.model.network.BsProfileModel
import com.tenli.oneview.model.network.CameraModel
import com.tenli.oneview.model.network.EventData
import com.tenli.oneview.ui.component.VideoFrameImage
import com.tenli.oneview.ui.component.VideoPlayer
import com.tenli.oneview.ui.component.rememberIsEnglish
import com.tenli.oneview.ui.features.event.detail.EventDetailDisplay
import com.tenli.oneview.ui.features.event.detail.buildEventDetailDisplay
import com.tenli.oneview.ui.theme.ErrorRed
import com.tenli.oneview.ui.theme.LucideIcons
import com.tenli.oneview.ui.theme.OrangeDeep
import com.tenli.oneview.ui.theme.appColors
import com.tenli.oneview.ui.theme.spacing
import com.tenli.oneview.ui.utils.AiTypeHelper

private const val PULSE_DURATION_MS = 1400
private const val PULSE_MAX_SCALE = 1.62f
private const val PULSE_START_ALPHA = 0.36f
private const val PULSE_INNER_MAX_SCALE = 1.32f
private const val PULSE_INNER_START_ALPHA = 0.25f

private val CallLogoSize = 72.dp
private val CallAcceptGreen = Color(0xFF16A34A)
private val CallCardShadowAmbientDark = 0.42f
private val CallCardShadowAmbientLight = 0.14f
private val CallCardShadowSpotDark = 0.52f
private val CallCardShadowSpotLight = 0.18f
private const val CALL_BOUNDING_BOX_STROKE_PX = 3.5f
private const val CALL_CROP_ASPECT_RATIO = 72f / 90f
private const val CALL_SWIPE_THRESHOLD_PX = 70f

private enum class CallMediaTab {
    EVENT_IMAGE,
    EVENT_VIDEO
}

@Composable
internal fun CallScreenContent(
    call: IncomingCall,
    enrichedEvent: EventData?,
    enrichedCamera: CameraModel?,
    enrichedAiService: AIServiceModel?,
    enrichedProfiles: List<BsProfileModel>,
    enrichedGroups: List<BsProfileGroupModel>,
    onUserInteract: () -> Unit,
    onDecline: () -> Unit,
    onAccept: () -> Unit
) {
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val isEn = rememberIsEnglish()
    val isDark = colors.isDark

    val display: EventDetailDisplay? = remember(
        enrichedEvent,
        enrichedCamera,
        enrichedAiService,
        enrichedProfiles,
        enrichedGroups,
        isEn
    ) {
        enrichedEvent?.let { ev ->
            buildEventDetailDisplay(
                event = ev,
                camera = enrichedCamera,
                aiService = enrichedAiService,
                profiles = enrichedProfiles,
                groups = enrichedGroups,
                isEn = isEn
            )
        }
    }

    val effectiveTitle = remember(display, call.title, call.eventType, isEn) {
        display?.aiTaskTitle?.takeIf { it.isNotBlank() }
            ?: call.title.takeIf { it.isNotBlank() }
            ?: if (call.eventType.isNotBlank()) AiTypeHelper.getTypeName(call.eventType, isEn) else if (isEn) "Security Alert" else "Cảnh báo an ninh"
    }

    val effectiveImageUrl = remember(display, call.imageUrl) {
        display?.imageUrl?.takeIf { it.isNotBlank() } ?: call.imageUrl?.takeIf { it.isNotBlank() }
    }

    val effectiveVideoUrl = remember(display, call.imageUrl) {
        display?.videoUrl?.takeIf { it.isNotBlank() }
            ?: call.imageUrl?.takeIf {
                it.isNotBlank() && it.substringBefore('?').endsWith(".mp4", ignoreCase = true)
            }
    }

    val hasEventVideo = !effectiveVideoUrl.isNullOrBlank()
    var selectedMediaTab by remember(call.eventId) { mutableStateOf(CallMediaTab.EVENT_IMAGE) }
    val activeMediaTab = if (hasEventVideo) selectedMediaTab else CallMediaTab.EVENT_IMAGE

    val primaryCropUrl = remember(display) {
        display?.cropUrls?.firstOrNull()?.takeIf { it.isNotBlank() }
    }

    val boxes = display?.boxes.orEmpty()

    val brandTitle = remember(colors.textTitle, colors.accent) {
        buildAnnotatedString {
            withStyle(SpanStyle(color = colors.textTitle)) { append("Tenli ") }
            withStyle(SpanStyle(color = colors.accent)) { append("OneView") }
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "callHeaderPulse")
    val liveDotAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "liveDotAlpha"
    )
    val logoGlowScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "logoGlowScale"
    )

    val cardShape = RoundedCornerShape(spacing.radiusExtraLarge)
    val cropShape = RoundedCornerShape(spacing.radiusSmall)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.pageBg)
    ) {
        // Lớp ánh sáng nền nhẹ phía trên tạo chiều sâu theo đúng tone thương hiệu
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(spacing.space64 * 4)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            colors.accent.copy(alpha = if (isDark) 0.14f else 0.08f),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(
                    top = spacing.space20,
                    bottom = spacing.space28,
                    start = spacing.space10,
                    end = spacing.space10
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. Cụm Logo App chính thức (logo_pwa) + Tên thương hiệu + Nhãn trạng thái cuộc gọi cảnh báo
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(CallLogoSize + spacing.space16)
                        .graphicsLayer {
                            scaleX = logoGlowScale
                            scaleY = logoGlowScale
                        }
                        .background(
                            color = colors.accent.copy(alpha = if (isDark) 0.18f else 0.10f),
                            shape = RoundedCornerShape(spacing.radiusLarge)
                        )
                )
                Image(
                    painter = painterResource(id = R.drawable.logo_pwa),
                    contentDescription = "Tenli OneView",
                    modifier = Modifier.size(CallLogoSize)
                )
            }

            Spacer(modifier = Modifier.height(spacing.space8))

            Text(
                text = brandTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(spacing.space6))

            // Pill trạng thái cuộc gọi khẩn cấp (nền đỏ, chữ trắng)
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.error)
                    .padding(horizontal = spacing.space12, vertical = spacing.space6),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(spacing.statusDot)
                        .graphicsLayer { alpha = liveDotAlpha }
                        .background(colors.onAccent, CircleShape)
                )
                Spacer(modifier = Modifier.width(spacing.space6))
                Text(
                    text = if (isEn) "AI SECURITY ALERT • INCOMING CALL" else "CẢNH BÁO AN NINH AI • CUỘC GỌI ĐẾN",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.onAccent
                )
            }

            Spacer(modifier = Modifier.height(spacing.space16))

            // 2. Thẻ thông tin sự kiện & Media 16:9 tràn viền thẻ (hỗ trợ cả Ảnh sự kiện và Video sự kiện)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = spacing.contentMaxWidth)
                    .shadow(
                        elevation = if (isDark) spacing.space20 else spacing.space16,
                        shape = cardShape,
                        ambientColor = Color.Black.copy(
                            alpha = if (isDark) CallCardShadowAmbientDark else CallCardShadowAmbientLight
                        ),
                        spotColor = Color.Black.copy(
                            alpha = if (isDark) CallCardShadowSpotDark else CallCardShadowSpotLight
                        )
                    )
                    .border(
                        width = spacing.borderThin,
                        color = colors.border,
                        shape = cardShape
                    ),
                shape = cardShape,
                color = colors.surface
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = spacing.space16,
                                end = spacing.space16,
                                top = spacing.space16,
                                bottom = spacing.space12
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = effectiveTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.textStrong,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        CallEventSubjectBadges(
                            display = display,
                            enrichedEvent = enrichedEvent,
                            isEn = isEn
                        )

                        val showBodyLine = call.body.isNotBlank() &&
                            !call.body.equals(effectiveTitle, ignoreCase = true)

                        if (showBodyLine) {
                            Spacer(modifier = Modifier.height(spacing.space8))
                            Text(
                                text = call.body,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textMuted,
                                textAlign = TextAlign.Center,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .background(colors.thumbnailBg)
                            .then(
                                if (hasEventVideo) {
                                    Modifier.pointerInput(call.eventId, hasEventVideo) {
                                        var totalDragX = 0f
                                        detectHorizontalDragGestures(
                                            onDragStart = { totalDragX = 0f },
                                            onHorizontalDrag = { change, dragAmount ->
                                                change.consume()
                                                totalDragX += dragAmount
                                            },
                                            onDragEnd = {
                                                if (totalDragX <= -CALL_SWIPE_THRESHOLD_PX &&
                                                    selectedMediaTab != CallMediaTab.EVENT_VIDEO
                                                ) {
                                                    onUserInteract()
                                                    selectedMediaTab = CallMediaTab.EVENT_VIDEO
                                                } else if (totalDragX >= CALL_SWIPE_THRESHOLD_PX &&
                                                    selectedMediaTab != CallMediaTab.EVENT_IMAGE
                                                ) {
                                                    onUserInteract()
                                                    selectedMediaTab = CallMediaTab.EVENT_IMAGE
                                                }
                                            }
                                        )
                                    }
                                } else {
                                    Modifier
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedContent(
                            targetState = activeMediaTab,
                            modifier = Modifier.fillMaxSize(),
                            transitionSpec = {
                                val isForward = targetState == CallMediaTab.EVENT_VIDEO
                                val enterSlide = slideInHorizontally(
                                    animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
                                    initialOffsetX = { fullWidth -> if (isForward) fullWidth else -fullWidth }
                                ) + fadeIn(animationSpec = tween(180))
                                val exitSlide = slideOutHorizontally(
                                    animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
                                    targetOffsetX = { fullWidth -> if (isForward) -fullWidth else fullWidth }
                                ) + fadeOut(animationSpec = tween(180))
                                (enterSlide togetherWith exitSlide).using(SizeTransform(clip = true))
                            },
                            label = "callMediaTabTransition"
                        ) { tab ->
                            when (tab) {
                                CallMediaTab.EVENT_IMAGE -> {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (!effectiveImageUrl.isNullOrBlank()) {
                                            VideoFrameImage(
                                                url = effectiveImageUrl,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .then(if (boxes.isEmpty()) Modifier else Modifier.callBoundingBoxes(boxes)),
                                                contentScale = ContentScale.Crop
                                            )
                                        } else {
                                            CallSnapshotPlaceholder(isEn = isEn)
                                        }

                                        if (!primaryCropUrl.isNullOrBlank() && primaryCropUrl != effectiveImageUrl) {
                                            SubcomposeAsyncImage(
                                                model = primaryCropUrl,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(spacing.space8)
                                                    .width(spacing.avatarLarge)
                                                    .aspectRatio(CALL_CROP_ASPECT_RATIO)
                                                    .clip(cropShape)
                                                    .background(colors.mediaOverlay)
                                                    .border(spacing.borderMedium, colors.onMedia.copy(alpha = 0.3f), cropShape)
                                            )
                                        }
                                    }
                                }

                                CallMediaTab.EVENT_VIDEO -> {
                                    if (!effectiveVideoUrl.isNullOrBlank()) {
                                        VideoPlayer(
                                            videoUrl = effectiveVideoUrl,
                                            thumbnailUrl = effectiveImageUrl,
                                            deviceKey = UserSession.accessToken,
                                            errorText = if (isEn) "No event video" else "Không có video sự kiện"
                                        )
                                    } else {
                                        CallSnapshotPlaceholder(isEn = isEn)
                                    }
                                }
                            }
                        }

                        val overlayPillBg = colors.mediaBg.copy(alpha = 0.42f)
                        val overlayPillBorder = colors.onMedia.copy(alpha = 0.12f)
                        val pillHeight = spacing.iconButtonSmall
                        val pillShape = RoundedCornerShape(spacing.radiusSmall)

                        if (hasEventVideo) {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(spacing.space8)
                                    .height(pillHeight)
                                    .clip(pillShape)
                                    .background(overlayPillBg)
                                    .border(
                                        width = spacing.borderMedium,
                                        color = overlayPillBorder,
                                        shape = pillShape
                                    )
                                    .padding(horizontal = spacing.space2),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.space2)
                            ) {
                                CallMediaSwitchPill(
                                    icon = LucideIcons.Eye,
                                    label = if (isEn) "Event photo" else "Ảnh sự kiện",
                                    selected = activeMediaTab == CallMediaTab.EVENT_IMAGE,
                                    onClick = {
                                        onUserInteract()
                                        selectedMediaTab = CallMediaTab.EVENT_IMAGE
                                    }
                                )
                                CallMediaSwitchPill(
                                    icon = LucideIcons.Video,
                                    label = if (isEn) "Event video" else "Video sự kiện",
                                    selected = activeMediaTab == CallMediaTab.EVENT_VIDEO,
                                    onClick = {
                                        onUserInteract()
                                        selectedMediaTab = CallMediaTab.EVENT_VIDEO
                                    }
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(spacing.space8)
                                    .height(pillHeight)
                                    .clip(pillShape)
                                    .background(overlayPillBg)
                                    .border(
                                        width = spacing.borderMedium,
                                        color = overlayPillBorder,
                                        shape = pillShape
                                    )
                                    .padding(horizontal = spacing.space8),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.space6)
                            ) {
                                Icon(
                                    imageVector = LucideIcons.Video,
                                    contentDescription = null,
                                    tint = colors.onMedia,
                                    modifier = Modifier.size(spacing.iconSmall)
                                )
                                Text(
                                    text = if (isEn) "AI Snapshot" else "Ảnh sự kiện",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.onMedia,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(spacing.space16))

            Text(
                text = if (isEn) {
                    "Tap \"View now\" to open event details immediately"
                } else {
                    "Bấm \"Xem ngay\" để mở chi tiết sự kiện cảnh báo"
                },
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSubtle,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.weight(1f))
            Spacer(modifier = Modifier.height(spacing.space16))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = spacing.dialogMaxWidth),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CallActionControl(
                    icon = LucideIcons.X,
                    label = if (isEn) "Decline" else "Từ chối",
                    color = colors.error,
                    labelColor = colors.textBody,
                    isPulse = false,
                    onClick = onDecline
                )
                CallActionControl(
                    icon = LucideIcons.PhoneCall,
                    label = if (isEn) "View now" else "Xem ngay",
                    color = CallAcceptGreen,
                    labelColor = CallAcceptGreen,
                    isPulse = true,
                    onClick = onAccept
                )
            }

            Spacer(modifier = Modifier.height(spacing.space16))
        }
    }
}

@Composable
private fun CallMediaSwitchPill(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val contentAlpha = if (selected) 1f else 0.72f
    Row(
        modifier = Modifier
            .height(spacing.iconMedium)
            .clip(RoundedCornerShape(spacing.radiusTiny))
            .background(if (selected) colors.onMedia.copy(alpha = 0.2f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = spacing.space8),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.space4)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.onMedia.copy(alpha = contentAlpha),
            modifier = Modifier.size(spacing.iconSmall)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = colors.onMedia.copy(alpha = contentAlpha),
            maxLines = 1
        )
    }
}

@Composable
private fun CallEventSubjectBadges(
    display: EventDetailDisplay?,
    enrichedEvent: EventData?,
    isEn: Boolean
) {
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val pillShape = RoundedCornerShape(spacing.radiusTiny)

    val badges = remember(display, enrichedEvent, isEn, colors.error) {
        buildList<Pair<String, Color>> {
            when {
                display?.face != null -> {
                    val face = display.face
                    if (face.profileName.isNotBlank() && face.profileName != "---") {
                        add(face.profileName to face.groupColor)
                    }
                    if (face.groupName.isNotBlank() &&
                        face.groupName != "---" &&
                        !face.groupName.equals(face.profileName, ignoreCase = true)
                    ) {
                        add(face.groupName to face.groupColor.copy(alpha = 0.85f))
                    }
                }
                !display?.plateNumber.isNullOrBlank() -> {
                    val plateColor = if (display!!.isPlateBlacklist) colors.error else OrangeDeep
                    add(display.plateNumber to plateColor)
                    if (display.vehicleType.isNotBlank()) {
                        add(display.vehicleType to AiTypeHelper.getAiColor(enrichedEvent?.type))
                    }
                }
                display?.isQrOrder == true && display.qrCodeText.isNotBlank() -> {
                    add(display.qrCodeText to display.qrBadgeColor)
                }
                display?.isContainer == true &&
                    (display.containerCodeText.isNotBlank() || display.containerIsoCode.isNotBlank()) -> {
                    if (display.containerCodeText.isNotBlank()) {
                        add(display.containerCodeText to display.containerBadgeColor)
                    }
                    if (display.containerIsoCode.isNotBlank()) {
                        add(display.containerIsoCode to display.containerBadgeColor.copy(alpha = 0.85f))
                    }
                }
                display?.uniform != null -> {
                    val uni = display.uniform
                    if (uni.isIdentified && uni.personName.isNotBlank()) {
                        add(uni.personName to uni.color)
                    }
                    if (uni.uniformLabel.isNotBlank()) {
                        add(uni.uniformLabel to uni.color)
                    }
                }
                !display?.fireAlertLabel.isNullOrBlank() -> {
                    add(display!!.fireAlertLabel!! to colors.error)
                }
                display?.crowd != null -> {
                    add(display.crowd.countText to AiTypeHelper.getAiColor(enrichedEvent?.type))
                }
                enrichedEvent != null -> {
                    val label = AiTypeHelper.getEventBadgeLabel(enrichedEvent, isEn)
                    if (label.isNotBlank() && !label.equals(display?.aiTaskTitle, ignoreCase = true)) {
                        add(label to AiTypeHelper.getAiColor(enrichedEvent))
                    }
                }
            }
        }
    }

    if (badges.isEmpty()) return

    Spacer(modifier = Modifier.height(spacing.space8))
    Row(
        horizontalArrangement = Arrangement.spacedBy(spacing.space6, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        badges.forEach { (text, bgColor) ->
            Box(
                modifier = Modifier
                    .clip(pillShape)
                    .background(bgColor)
                    .padding(horizontal = spacing.space10, vertical = spacing.space4),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.onAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun Modifier.callBoundingBoxes(boxes: List<List<Float>>): Modifier = drawWithContent {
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
                style = Stroke(width = CALL_BOUNDING_BOX_STROKE_PX)
            )
        }
    }
}

@Composable
private fun CallSnapshotPlaceholder(isEn: Boolean) {
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(spacing.space16),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = LucideIcons.ShieldAlert,
            contentDescription = null,
            tint = colors.textPlaceholder,
            modifier = Modifier.size(spacing.iconLarge)
        )
        Spacer(modifier = Modifier.height(spacing.space6))
        Text(
            text = if (isEn) "Camera event snapshot" else "Hình ảnh sự kiện từ camera",
            style = MaterialTheme.typography.labelSmall,
            color = colors.textPlaceholder
        )
    }
}

@Composable
private fun CallActionControl(
    icon: ImageVector,
    label: String,
    color: Color,
    labelColor: Color,
    isPulse: Boolean,
    onClick: () -> Unit
) {
    val spacing = MaterialTheme.spacing
    val colors = MaterialTheme.appColors
    val buttonSize = spacing.avatarExtraLarge
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier.size(buttonSize + spacing.space24),
            contentAlignment = Alignment.Center
        ) {
            if (isPulse) {
                PulseAnimation(color = color, size = buttonSize)
            }

            Box(
                modifier = Modifier
                    .size(buttonSize)
                    .shadow(
                        elevation = spacing.space10,
                        shape = CircleShape,
                        ambientColor = color.copy(alpha = 0.35f),
                        spotColor = color.copy(alpha = 0.45f)
                    )
                    .clip(CircleShape)
                    .background(color, CircleShape)
                    .clickable(onClick = onClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = colors.onAccent,
                    modifier = Modifier.size(spacing.space28)
                )
            }
        }
        Spacer(modifier = Modifier.height(spacing.space6))
        Text(
            text = label,
            color = labelColor,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun PulseAnimation(color: Color, size: Dp) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val outerScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = PULSE_MAX_SCALE,
        animationSpec = infiniteRepeatable(
            animation = tween(PULSE_DURATION_MS, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "outerScale"
    )
    val outerAlpha by infiniteTransition.animateFloat(
        initialValue = PULSE_START_ALPHA,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(PULSE_DURATION_MS, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "outerAlpha"
    )
    val innerScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = PULSE_INNER_MAX_SCALE,
        animationSpec = infiniteRepeatable(
            animation = tween(PULSE_DURATION_MS, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "innerScale"
    )

    Box(contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    scaleX = outerScale
                    scaleY = outerScale
                    alpha = outerAlpha
                }
                .background(color, CircleShape)
        )
        Box(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    scaleX = innerScale
                    scaleY = innerScale
                    alpha = PULSE_INNER_START_ALPHA
                }
                .background(color, CircleShape)
        )
    }
}
