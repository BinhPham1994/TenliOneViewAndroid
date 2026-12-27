package com.tenli.oneview.ui.features.main

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tenli.oneview.ui.component.IconBadge
import com.tenli.oneview.ui.component.rememberIsEnglish
import com.tenli.oneview.ui.theme.LucideIcons
import com.tenli.oneview.ui.theme.appColors
import com.tenli.oneview.ui.theme.spacing
import com.tenli.oneview.ui.utils.AiTypeHelper
import java.text.Normalizer

private const val PRODUCT_CONTACT_URL = "https://tenli.ai/contact"

private enum class ProductShowcaseFilter {
    ALL,
    ENABLED,
    LOCKED
}

private data class AiProductDescription(
    val vi: String,
    val en: String
)

private val DefaultProductDescription = AiProductDescription(
    vi = "Bài toán AI phân tích hình ảnh thông minh giúp tự động phát hiện và cảnh báo sự kiện theo thời gian thực.",
    en = "Intelligent video analytics AI module for real-time automated event detection and alerting."
)

/** Mô tả chi tiết 28 bài toán AI (đồng bộ 100% với `product_showcase.descriptions` trong `tenli-oneview`). */
private val AI_PRODUCT_DESCRIPTIONS: Map<String, AiProductDescription> = mapOf(
    "FaceID" to AiProductDescription(
        vi = "Nhận diện khuôn mặt thời gian thực, phân loại nhân sự, VIP, người lạ và hỗ trợ chấm công tự động.",
        en = "Real-time facial recognition, staff/VIP/stranger classification, and automated attendance tracking."
    ),
    "Uniform" to AiProductDescription(
        vi = "Kiểm tra tuân thủ đồng phục, thẻ nhân viên và quy chuẩn trang phục theo từng ca làm việc.",
        en = "Verifies uniform compliance, staff badges, and dress-code standards across shift schedules."
    ),
    "Crowd" to AiProductDescription(
        vi = "Đếm mật độ và cảnh báo tức thời khi số lượng người tụ tập trong khu vực vượt ngưỡng cho phép.",
        en = "Counts crowd density and alerts immediately when gatherings exceed configured thresholds."
    ),
    "Heatmap" to AiProductDescription(
        vi = "Trực quan hóa bản đồ nhiệt lưu lượng di chuyển và các điểm tập trung đông theo thời gian.",
        en = "Visualizes foot-traffic heatmaps and high-density dwell zones across time ranges."
    ),
    "LPR" to AiProductDescription(
        vi = "Đọc biển số xe chính xác cao, quản lý danh sách VIP/cảnh báo và tra cứu lịch sử phương tiện ra vào.",
        en = "High-accuracy license plate recognition, VIP/blacklist management, and vehicle entry logs."
    ),
    "FireSmoke" to AiProductDescription(
        vi = "Nhận diện sớm tia lửa và đám khói bất thường giúp cảnh báo khẩn cấp phòng cháy chữa cháy.",
        en = "Early detection of flames and abnormal smoke for rapid fire-safety emergency alerts."
    ),
    "Helmet" to AiProductDescription(
        vi = "Tự động phát hiện người điều khiển xe máy hoặc nhân sự không đội mũ bảo hiểm theo quy định.",
        en = "Automatically detects riders or workers failing to wear required safety helmets."
    ),
    "Parking" to AiProductDescription(
        vi = "Giám sát khu vực cấm dừng đỗ, theo dõi thời gian vi phạm và lưu lại bằng chứng tự động.",
        en = "Monitors no-parking zones, tracks violation dwell time, and records evidence automatically."
    ),
    "Garbage" to AiProductDescription(
        vi = "Phát hiện hành vi vứt, xả rác sai nơi quy định nhằm nâng cao hiệu quả quản lý vệ sinh môi trường.",
        en = "Detects illegal littering and waste dumping to strengthen environmental management."
    ),
    "Intrusion" to AiProductDescription(
        vi = "Tạo hàng rào ảo bảo vệ khu vực hạn chế, cảnh báo ngay khi phát hiện người xâm nhập trái phép.",
        en = "Virtual perimeter protection that immediately alerts on unauthorized area intrusion."
    ),
    "VehicleRecognition" to AiProductDescription(
        vi = "Phân loại chi tiết loại xe, màu sắc, hãng xe và thống kê lưu lượng phương tiện theo tuyến.",
        en = "Classifies vehicle type, color, and brand while measuring traffic flow across lanes."
    ),
    "SidewalkEncroachment" to AiProductDescription(
        vi = "Phát hiện tình trạng bày bán, lấn chiếm lòng đường vỉa hè phục vụ quản lý trật tự đô thị.",
        en = "Detects sidewalk and roadway encroachment to support urban order enforcement."
    ),
    "ConstructionDetection" to AiProductDescription(
        vi = "Nhận diện hoạt động tập kết vật liệu và thi công xây dựng không phép trong vùng giám sát.",
        en = "Identifies unauthorized material staging and construction activity in monitored areas."
    ),
    "WrongWayDetection" to AiProductDescription(
        vi = "Theo dõi hướng di chuyển và cảnh báo phương tiện lưu thông ngược chiều gây mất an toàn.",
        en = "Tracks travel direction and flags wrong-way vehicles to prevent traffic hazards."
    ),
    "Violence" to AiProductDescription(
        vi = "Phân tích chuyển động cơ thể để phát hiện sớm hành vi xô xát, ẩu đả và hỗ trợ ứng phó kịp thời.",
        en = "Analyzes body motion to detect physical altercations early for rapid security response."
    ),
    "Smoking" to AiProductDescription(
        vi = "Cảnh báo hành vi hút thuốc tại khu vực cấm lửa, nhà xưởng, bệnh viện hoặc văn phòng.",
        en = "Alerts on smoking in restricted zones such as factories, hospitals, and offices."
    ),
    "Phone" to AiProductDescription(
        vi = "Giám sát hành vi sử dụng điện thoại trong khu vực vận hành máy móc hoặc không gian bảo mật.",
        en = "Detects mobile phone usage in machinery operation areas or high-security zones."
    ),
    "FallDetection" to AiProductDescription(
        vi = "Phát hiện kịp thời sự cố trượt ngã, bất tỉnh giúp hỗ trợ cấp cứu và bảo vệ an toàn con người.",
        en = "Promptly detects slips and falls to enable rapid medical assistance and occupant safety."
    ),
    "ObjectTracking" to AiProductDescription(
        vi = "Nhận diện và bám đuổi đa đối tượng trên khung hình giúp tìm kiếm và truy vết sự kiện nhanh chóng.",
        en = "Multi-object detection and tracking across camera streams for rapid event investigation."
    ),
    "GlovesDetection" to AiProductDescription(
        vi = "Kiểm soát tuân thủ đeo găng tay bảo hộ trong khu vực sản xuất, chế biến thực phẩm và phòng sạch.",
        en = "Enforces protective glove compliance in manufacturing, food processing, and cleanrooms."
    ),
    "HairnetDetection" to AiProductDescription(
        vi = "Kiểm tra đội mũ bảo hộ hoặc lưới trùm tóc đúng quy chuẩn an toàn và vệ sinh lao động.",
        en = "Verifies hard-hat or hairnet compliance for occupational safety and hygiene standards."
    ),
    "NoMaskDetection" to AiProductDescription(
        vi = "Phát hiện người không đeo khẩu trang tại khu vực y tế, nhà máy thực phẩm và phòng sạch.",
        en = "Detects unmasked individuals in healthcare, food facilities, and cleanroom environments."
    ),
    "FloodingDetection" to AiProductDescription(
        vi = "Cảnh báo mực nước dâng và hiển thị điểm ngập úng trực quan trên bản đồ số theo thời gian thực.",
        en = "Detects rising water levels and maps flood zones visually in real time."
    ),
    "PersonInOut" to AiProductDescription(
        vi = "Thống kê chính xác lưu lượng người ra vào qua cửa kiểm soát phục vụ phân tích vận hành.",
        en = "Accurately counts people entering and exiting checkpoints for operational analytics."
    ),
    "GestureRecognition" to AiProductDescription(
        vi = "Nhận diện cử chỉ tay đặc biệt giúp kích hoạt cảnh báo cầu cứu hoặc tương tác thông minh.",
        en = "Recognizes specific hand gestures to trigger distress alerts or smart interactions."
    ),
    "AbsenceDetection" to AiProductDescription(
        vi = "Cảnh báo khi nhân sự trực ca rời khỏi vị trí quá thời gian quy định tại quầy lễ tân hoặc chốt trực.",
        en = "Alerts when on-duty staff leave reception desks or security posts beyond allowed limits."
    ),
    "OrderRecognition" to AiProductDescription(
        vi = "Quét và đối soát mã QR đơn hàng trong quá trình đóng gói, giao nhận giúp giảm sai sót và thất thoát.",
        en = "Scans and reconciles order QR codes during packing and shipping to prevent discrepancies."
    ),
    "ContainerManagement" to AiProductDescription(
        vi = "Nhận diện mã container và mã ISO tự động theo thời gian thực tại cổng ra vào cảng, kho bãi và trung tâm logistics.",
        en = "Automatically recognizes container numbers and ISO codes in real time at port gates, depots, and logistics yards."
    )
)

/**
 * Xây dựng danh sách đầy đủ toàn bộ bài AI (khớp `ProductShowcaseModal.vue` của `tenli-oneview`):
 * - Bài AI bật trong cấu hình dự án (`AiTypeHelper.projectModules`) → `enabled = true` ("Đã cấp License")
 * - Bài AI chưa bật → `enabled = false` ("Chưa cấp License", hiển thị mờ)
 * - Hiển thị nhóm đã cấp License trước, nhóm chưa cấp License sau, giữ nguyên thứ tự gốc trong từng nhóm.
 */
internal fun buildAiProductCatalog(): List<AiProductShowcaseItem> {
    val enabledKeysLower = AiTypeHelper.projectModules
        .mapTo(HashSet(AiTypeHelper.projectModules.size)) { it.key.lowercase() }

    val allItems = AiTypeHelper.productShowcaseModules.map { mod ->
        val desc = AI_PRODUCT_DESCRIPTIONS[mod.key] ?: DefaultProductDescription
        AiProductShowcaseItem(
            key = mod.key,
            sensorType = mod.sensorType,
            labelVi = mod.labelVi,
            labelEn = mod.labelEn,
            descVi = desc.vi,
            descEn = desc.en,
            enabled = mod.key.lowercase() in enabledKeysLower
        )
    }
    return allItems.filter { it.enabled } + allItems.filter { !it.enabled }
}

private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")

private fun normalizeSearchText(raw: String): String {
    if (raw.isBlank()) return ""
    val decomposed = Normalizer.normalize(raw.trim().lowercase(), Normalizer.Form.NFD)
    return DIACRITICS_REGEX.replace(decomposed, "").replace('đ', 'd')
}

private fun showcaseModuleIcon(moduleKey: String): ImageVector = when (moduleKey) {
    "FaceID", "NoMaskDetection" -> LucideIcons.User
    "Uniform", "GlovesDetection" -> LucideIcons.ShieldCheck
    "Crowd" -> LucideIcons.Users
    "Heatmap" -> LucideIcons.BarChart2
    "LPR", "Parking", "VehicleRecognition" -> LucideIcons.Car
    "FireSmoke", "Smoking" -> LucideIcons.Flame
    "Helmet", "HairnetDetection" -> LucideIcons.Shield
    "Garbage" -> LucideIcons.Inbox
    "Intrusion", "Violence" -> LucideIcons.ShieldAlert
    "SidewalkEncroachment" -> LucideIcons.MapPin
    "Phone" -> LucideIcons.PhoneCall
    "ObjectTracking" -> LucideIcons.Layers
    "PersonInOut" -> LucideIcons.ArrowLeftRight
    "GestureRecognition" -> LucideIcons.Eye
    "AbsenceDetection" -> LucideIcons.LogOut
    "OrderRecognition" -> LucideIcons.QrCode
    "ContainerManagement" -> LucideIcons.Barcode
    "ConstructionDetection", "WrongWayDetection", "FallDetection", "FloodingDetection" -> LucideIcons.AlertTriangle
    else -> LucideIcons.LayoutDashboard
}

/**
 * Màn hình "Có thể bạn quan tâm" hiển thị toàn bộ hệ sinh thái bài toán AI (khớp `ProductShowcaseModal.vue`
 * trong `tenli-oneview`): bài AI đã kích hoạt hiển thị nổi bật với nhãn "Đã cấp License", bài chưa kích hoạt
 * hiển thị mờ với nhãn "Chưa cấp License".
 */
@Composable
internal fun AiProductsShowcaseScreen(
    products: List<AiProductShowcaseItem>,
    onBackClick: () -> Unit
) {
    val spacing = MaterialTheme.spacing
    val colors = MaterialTheme.appColors
    val isEn = rememberIsEnglish()
    val uriHandler = LocalUriHandler.current

    var activeFilter by remember { mutableStateOf(ProductShowcaseFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }

    val filteredProducts = remember(products, activeFilter, searchQuery, isEn) {
        val normQuery = normalizeSearchText(searchQuery)
        products.filter { item ->
            val matchesTab = when (activeFilter) {
                ProductShowcaseFilter.ALL -> true
                ProductShowcaseFilter.ENABLED -> item.enabled
                ProductShowcaseFilter.LOCKED -> !item.enabled
            }
            if (!matchesTab) return@filter false
            if (normQuery.isEmpty()) return@filter true
            val title = if (isEn) item.labelEn else item.labelVi
            val desc = if (isEn) item.descEn else item.descVi
            normalizeSearchText(title).contains(normQuery) ||
                normalizeSearchText(desc).contains(normQuery) ||
                item.key.lowercase().contains(normQuery)
        }
    }

    val productRows = remember(filteredProducts) {
        filteredProducts.chunked(2)
    }

    val cardShape = remember(spacing.radiusMedium) { RoundedCornerShape(spacing.radiusMedium) }
    val tabItemShape = remember(spacing.radiusSmall) { RoundedCornerShape(spacing.radiusSmall) }
    val pillShape = remember(spacing.radiusTiny) { RoundedCornerShape(spacing.radiusTiny) }
    val ctaBtnShape = remember(spacing.radiusSmall) { RoundedCornerShape(spacing.radiusSmall) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.pageBg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .statusBarsPadding()
    ) {
        SettingSubPageHeader(
            title = if (isEn) "You May Like" else "Có thể bạn quan tâm",
            onBackClick = onBackClick,
            backgroundColor = colors.pageBg
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(
                start = spacing.space10,
                end = spacing.space10,
                top = spacing.space4,
                bottom = spacing.space24
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.space10),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. Header Banner
            item(key = "showcase_banner") {
                Row(
                    modifier = Modifier
                        .widthIn(max = spacing.contentMaxWidth)
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(colors.surface)
                        .padding(horizontal = spacing.space14, vertical = spacing.space14),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.space12)
                ) {
                    IconBadge(
                        icon = LucideIcons.Sparkles,
                        backgroundColor = colors.accent,
                        size = 42.dp,
                        iconSize = 22.dp,
                        cornerRadius = spacing.radiusCompact
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isEn) "AI Product Ecosystem" else "Hệ sinh thái sản phẩm AI",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.textTitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(spacing.space4))
                        Text(
                            text = if (isEn) {
                                "Intelligent video analytics AI ecosystem on the Tenli OneView platform"
                            } else {
                                "Hệ sinh thái bài toán AI phân tích hình ảnh thông minh trên nền tảng Tenli OneView"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted
                        )
                    }
                }
            }

            // 2. Filter Tabs + Search Bar (nền trắng surface + active tint accent khớp style toàn app)
            item(key = "showcase_toolbar") {
                Column(
                    modifier = Modifier
                        .widthIn(max = spacing.contentMaxWidth)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(spacing.space10)
                ) {
                    val activeTabBg = colors.accent.copy(alpha = if (colors.isDark) 0.22f else 0.11f)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(colors.surface)
                            .padding(spacing.space4),
                        horizontalArrangement = Arrangement.spacedBy(spacing.space4)
                    ) {
                        val tabs = listOf(
                            ProductShowcaseFilter.ALL to (if (isEn) "All" else "Tất cả"),
                            ProductShowcaseFilter.ENABLED to (if (isEn) "Active" else "Đang kích hoạt"),
                            ProductShowcaseFilter.LOCKED to (if (isEn) "Unlicensed" else "Chưa cấp phép")
                        )
                        tabs.forEach { (filter, label) ->
                            val isSelected = activeFilter == filter
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .clip(tabItemShape)
                                    .background(if (isSelected) activeTabBg else Color.Transparent)
                                    .clickable { activeFilter = filter }
                                    .padding(horizontal = spacing.space6),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (isSelected) colors.accent else colors.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Search box (bo góc đồng nhất với card toàn app)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .clip(cardShape)
                            .background(colors.surface)
                            .padding(horizontal = spacing.space12),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.space8)
                    ) {
                        Icon(
                            imageVector = LucideIcons.Search,
                            contentDescription = null,
                            tint = colors.textMuted,
                            modifier = Modifier.size(16.dp)
                        )
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = if (isEn) "Search AI modules..." else "Tìm kiếm bài toán AI...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textPlaceholder,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = colors.textStrong
                                ),
                                cursorBrush = SolidColor(colors.accent),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(colors.controlBg)
                                    .clickable { searchQuery = "" },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = LucideIcons.X,
                                    contentDescription = if (isEn) "Clear" else "Xóa",
                                    tint = colors.textMuted,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 3. AI Modules Catalog Grid — 2 card mỗi hàng, đồng chiều cao
            if (productRows.isEmpty()) {
                item(key = "showcase_empty") {
                    Column(
                        modifier = Modifier
                            .widthIn(max = spacing.contentMaxWidth)
                            .fillMaxWidth()
                            .padding(vertical = spacing.space40),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(spacing.space10)
                    ) {
                        Icon(
                            imageVector = LucideIcons.Search,
                            contentDescription = null,
                            tint = colors.textPlaceholder.copy(alpha = 0.6f),
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = if (isEn) "No matching AI modules found" else "Không tìm thấy bài toán AI phù hợp",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textMuted,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                items(
                    items = productRows,
                    key = { row -> row.joinToString("_") { it.key } }
                ) { rowItems ->
                    Row(
                        modifier = Modifier
                            .widthIn(max = spacing.contentMaxWidth)
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(spacing.space10)
                    ) {
                        AiProductShowcaseCard(
                            item = rowItems[0],
                            isEn = isEn,
                            cardShape = cardShape,
                            pillShape = pillShape,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        if (rowItems.size > 1) {
                            AiProductShowcaseCard(
                                item = rowItems[1],
                                isEn = isEn,
                                cardShape = cardShape,
                                pillShape = pillShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            // 4. Bottom Promo CTA Strip
            item(key = "showcase_footer") {
                Column(
                    modifier = Modifier
                        .widthIn(max = spacing.contentMaxWidth)
                        .fillMaxWidth()
                        .padding(top = spacing.space4)
                        .clip(cardShape)
                        .background(colors.surface)
                        .padding(spacing.space14),
                    verticalArrangement = Arrangement.spacedBy(spacing.space12)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.space10)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(spacing.radiusCompact))
                                .background(colors.accent.copy(alpha = if (colors.isDark) 0.22f else 0.11f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = LucideIcons.Sparkles,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Text(
                            text = if (isEn) {
                                "Want to unlock more AI analytics modules on your existing camera infrastructure?"
                            } else {
                                "Bạn muốn mở rộng thêm bài toán AI ngay trên hệ thống camera sẵn có?"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textBody,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .clip(ctaBtnShape)
                            .background(colors.accent)
                            .clickable { runCatching { uriHandler.openUri(PRODUCT_CONTACT_URL) } },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isEn) "Contact Sales" else "Liên hệ tư vấn",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onAccent
                        )
                        Spacer(modifier = Modifier.width(spacing.space6))
                        Icon(
                            imageVector = LucideIcons.ExternalLink,
                            contentDescription = null,
                            tint = colors.onAccent,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiProductShowcaseCard(
    item: AiProductShowcaseItem,
    isEn: Boolean,
    cardShape: RoundedCornerShape,
    pillShape: RoundedCornerShape,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val moduleColor = remember(item.sensorType) { AiTypeHelper.getAiColor(item.sensorType) }
    val moduleIcon = remember(item.key) { showcaseModuleIcon(item.key) }

    // Đúng style pill của app: Đã cấp License dùng màu xanh lá colors.success (#10B981) giống badge "Trực tuyến";
    // Chưa cấp License dùng nền controlBg + chữ textSubtle giống badge trung tính trên toàn app.
    val pillBg = if (item.enabled) colors.success else colors.controlBg
    val pillTextColor = if (item.enabled) colors.onAccent else colors.textSubtle
    val statusText = if (item.enabled) {
        if (isEn) "Licensed" else "Đã cấp License"
    } else {
        if (isEn) "Unlicensed" else "Chưa cấp License"
    }

    Column(
        modifier = modifier
            .alpha(if (item.enabled) 1f else 0.50f)
            .clip(cardShape)
            .background(colors.surface)
            .padding(spacing.space12),
        verticalArrangement = Arrangement.spacedBy(spacing.space8)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.space8)
        ) {
            IconBadge(
                icon = moduleIcon,
                backgroundColor = if (item.enabled) moduleColor else colors.textMuted,
                size = 34.dp,
                iconSize = 18.dp,
                cornerRadius = spacing.radiusSmall
            )
            Text(
                text = if (isEn) item.labelEn else item.labelVi,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.textTitle,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }

        Box(
            modifier = Modifier
                .clip(pillShape)
                .background(pillBg)
                .padding(horizontal = spacing.space8, vertical = 3.dp)
        ) {
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = pillTextColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Text(
            text = if (isEn) item.descEn else item.descVi,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 11.5.sp,
                lineHeight = 16.sp
            ),
            color = colors.textMuted,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
    }
}
