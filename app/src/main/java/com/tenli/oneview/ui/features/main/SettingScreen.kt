package com.tenli.oneview.ui.features.main

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tenli.oneview.R
import com.tenli.oneview.ui.component.IconBadge
import com.tenli.oneview.ui.component.MobileNativeBottomSheet
import com.tenli.oneview.ui.component.MobileSectionHeader
import com.tenli.oneview.ui.component.MobileTopBar
import com.tenli.oneview.ui.component.SheetActionButtons
import com.tenli.oneview.ui.component.SheetBackButton
import com.tenli.oneview.ui.component.rememberIsEnglish
import com.tenli.oneview.ui.theme.LucideIcons
import com.tenli.oneview.ui.theme.Slate300
import com.tenli.oneview.ui.theme.Slate500
import com.tenli.oneview.ui.theme.ThemeManager
import com.tenli.oneview.ui.theme.appColors
import com.tenli.oneview.ui.theme.spacing
import com.tenli.oneview.ui.utils.LocaleManager

private const val SUPPORT_URL = "https://tenli.ai/contact"

/** Giới hạn độ rộng giá trị bên phải hàng cài đặt để tiêu đề không bị ép mất trên máy hẹp */
private val SettingsValueMaxWidth = 140.dp

private data class LanguageOption(val code: String, val labelRes: Int, val flag: String)

private val LanguageOptions = listOf(
    LanguageOption("vi", R.string.lang_vi, "🇻🇳"),
    LanguageOption("en", R.string.lang_en, "🇺🇸")
)

private val ThemeModes = listOf(ThemeManager.MODE_LIGHT, ThemeManager.MODE_DARK, ThemeManager.MODE_SYSTEM)

private fun themeModeLabel(mode: Int, isEn: Boolean): String = when (mode) {
    ThemeManager.MODE_LIGHT -> if (isEn) "Light" else "Sáng"
    ThemeManager.MODE_DARK -> if (isEn) "Dark" else "Tối"
    else -> if (isEn) "System" else "Hệ thống"
}

@Composable
fun SettingScreen(
    viewModel: MainViewModel,
    listState: LazyListState,
    onLogoutClick: () -> Unit,
    onOpenNotificationConfig: () -> Unit,
    onOpenAbout: () -> Unit = {},
    onOpenProductShowcase: () -> Unit = {}
) {
    val mainUiState by viewModel.uiState.collectAsStateWithLifecycle()
    val themeMode by ThemeManager.themeModeFlow.collectAsStateWithLifecycle()
    var showLogoutSheet by remember { mutableStateOf(false) }
    var showLanguageSheet by remember { mutableStateOf(false) }
    var showThemeSheet by remember { mutableStateOf(false) }
    var showChangePasswordSheet by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val isEn = rememberIsEnglish()
    val currentLanguage = if (isEn) "en" else "vi"

    val uriHandler = LocalUriHandler.current
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing

    val rawAccountName = mainUiState.accountName.trim()
    val greetingTitle = remember(rawAccountName, isEn) {
        if (rawAccountName.isNotEmpty()) {
            if (isEn) "Hello $rawAccountName" else "Xin chào $rawAccountName"
        } else {
            if (isEn) "Hello" else "Xin chào"
        }
    }

    val groupModifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = spacing.space10)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.pageBg)
    ) {
        MobileTopBar(
            title = greetingTitle
        )

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(top = spacing.space2, bottom = spacing.bottomNavHeight + spacing.space56),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item(key = "top_cards") {
                Column(modifier = Modifier.widthIn(max = spacing.contentMaxWidth).fillMaxWidth()) {
                    Row(
                        modifier = groupModifier.height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(spacing.space10)
                    ) {
                        SettingTopCard(
                            icon = LucideIcons.Sparkles,
                            iconBackground = colors.orange,
                            label = if (isEn) "You May Like" else "Có thể bạn quan tâm",
                            onClick = onOpenProductShowcase,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        SettingTopCard(
                            icon = LucideIcons.Info,
                            iconBackground = colors.accent,
                            label = stringResource(id = R.string.setting_support),
                            onClick = { runCatching { uriHandler.openUri(SUPPORT_URL) } },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                    Spacer(modifier = Modifier.height(spacing.space18))
                }
            }

            item(key = "section_general") {
                SettingsSection(title = stringResource(id = R.string.setting_general), groupModifier = groupModifier) {
                    SettingsRow(
                        icon = LucideIcons.Bell,
                        iconTint = colors.warning,
                        title = stringResource(id = R.string.setting_notifications),
                        onClick = onOpenNotificationConfig
                    )
                    SettingsRow(
                        icon = LucideIcons.Info,
                        iconTint = colors.info,
                        title = stringResource(id = R.string.setting_introduce),
                        onClick = onOpenAbout
                    )
                }
                Spacer(modifier = Modifier.height(spacing.space18))
            }

            item(key = "section_appearance") {
                SettingsSection(title = if (isEn) "Appearance" else "Giao diện", groupModifier = groupModifier) {
                    SettingsRow(
                        icon = LucideIcons.Globe,
                        iconTint = colors.indigo,
                        title = stringResource(id = R.string.setting_language),
                        valueText = if (currentLanguage == "vi") stringResource(id = R.string.lang_vi) else stringResource(id = R.string.lang_en),
                        onClick = { showLanguageSheet = true }
                    )
                    SettingsRow(
                        icon = LucideIcons.Palette,
                        iconTint = colors.pink,
                        title = stringResource(id = R.string.setting_theme),
                        valueText = themeModeLabel(themeMode, isEn),
                        onClick = { showThemeSheet = true }
                    )
                }
                Spacer(modifier = Modifier.height(spacing.space18))
            }

            item(key = "section_account") {
                SettingsSection(title = stringResource(id = R.string.setting_account_title), groupModifier = groupModifier) {
                    SettingsRow(
                        icon = LucideIcons.Lock,
                        iconTint = colors.success,
                        title = stringResource(id = R.string.acc_password_security),
                        onClick = { showChangePasswordSheet = true }
                    )
                    SettingsRow(
                        icon = LucideIcons.LogOut,
                        iconTint = colors.error,
                        title = stringResource(id = R.string.setting_logout),
                        onClick = { showLogoutSheet = true },
                        titleColor = colors.error,
                        showChevron = false
                    )
                }
            }
        }

        if (showLanguageSheet) {
            MobileNativeBottomSheet(
                title = stringResource(id = R.string.setting_choose_language),
                icon = LucideIcons.Globe,
                iconColor = colors.indigo,
                onDismiss = { showLanguageSheet = false }
            ) {
                OptionsCard {
                    LanguageOptions.forEach { option ->
                        SelectableOptionRow(
                            label = stringResource(id = option.labelRes),
                            isSelected = currentLanguage == option.code,
                            onClick = {
                                showLanguageSheet = false
                                if (currentLanguage != option.code) {
                                    LocaleManager.setLocale(context, option.code)
                                    (context as? Activity)?.recreate()
                                }
                            },
                            leading = {
                                Text(text = option.flag, style = MaterialTheme.typography.titleLarge)
                            }
                        )
                    }
                }
            }
        }

        if (showThemeSheet) {
            MobileNativeBottomSheet(
                title = stringResource(id = R.string.setting_theme),
                icon = LucideIcons.Palette,
                iconColor = colors.pink,
                onDismiss = { showThemeSheet = false }
            ) {
                OptionsCard {
                    ThemeModes.forEach { mode ->
                        val label = themeModeLabel(mode, isEn)
                        val (icon, badgeColor) = when (mode) {
                            ThemeManager.MODE_LIGHT -> LucideIcons.Sun to colors.warning
                            ThemeManager.MODE_DARK -> LucideIcons.Moon to colors.indigo
                            else -> LucideIcons.Monitor to colors.accent
                        }
                        SelectableOptionRow(
                            label = label,
                            isSelected = themeMode == mode,
                            onClick = {
                                ThemeManager.setThemeMode(mode)
                                showThemeSheet = false
                            },
                            leading = {
                                IconBadge(icon = icon, backgroundColor = badgeColor, contentDescription = label)
                            }
                        )
                    }
                }
            }
        }

        if (showChangePasswordSheet) {
            MobilePasswordChangeSheet(
                viewModel = viewModel,
                onDismiss = { showChangePasswordSheet = false },
                onSuccess = {
                    showChangePasswordSheet = false
                    onLogoutClick()
                }
            )
        }

        if (showLogoutSheet) {
            MobileNativeBottomSheet(
                title = null,
                onDismiss = { showLogoutSheet = false }
            ) {
                ConfirmSheetMessage(
                    icon = LucideIcons.LogOut,
                    accentColor = colors.error,
                    title = if (isEn) "Log out of your account?" else "Bạn muốn đăng xuất?",
                    message = if (isEn) {
                        "Your current session will end and you will need to sign in again to continue."
                    } else {
                        "Phiên làm việc hiện tại sẽ kết thúc và bạn cần đăng nhập lại để tiếp tục sử dụng."
                    }
                )
                Spacer(modifier = Modifier.height(spacing.space14))
                SheetActionButtons(
                    cancelText = stringResource(id = R.string.dialog_btn_cancel),
                    confirmText = stringResource(id = R.string.setting_logout),
                    onCancel = { showLogoutSheet = false },
                    onConfirm = {
                        showLogoutSheet = false
                        onLogoutClick()
                    },
                    confirmColor = colors.error
                )
            }
        }
    }
}

@Composable
private fun SettingTopCard(
    icon: ImageVector,
    iconBackground: Color,
    label: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val spacing = MaterialTheme.spacing
    val cardShape = remember(spacing.radiusMedium) { RoundedCornerShape(spacing.radiusMedium) }
    Column(
        modifier = modifier
            .clip(cardShape)
            .background(MaterialTheme.appColors.surface)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = spacing.space16, horizontal = spacing.space10),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        IconBadge(
            icon = icon,
            backgroundColor = iconBackground,
            contentDescription = label,
            size = spacing.iconExtraLarge,
            iconSize = spacing.iconMedium,
            cornerRadius = spacing.radiusCompact
        )
        Spacer(modifier = Modifier.height(spacing.space10))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun SettingsSectionHeader(text: String, modifier: Modifier = Modifier) {
    MobileSectionHeader(
        title = text,
        modifier = modifier,
        horizontalStartPadding = 0.dp,
        horizontalEndPadding = 0.dp,
        bottomPadding = 0.dp,
        maxLines = 2
    )
}

@Composable
internal fun SettingsGroupCard(
    modifier: Modifier = Modifier,
    background: Color = MaterialTheme.appColors.surface,
    content: @Composable ColumnScope.() -> Unit
) {
    val spacing = MaterialTheme.spacing
    val cardShape = remember(spacing.radiusMedium) { RoundedCornerShape(spacing.radiusMedium) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(background)
            .padding(vertical = spacing.space2),
        content = content
    )
}

@Composable
internal fun OptionsCard(content: @Composable ColumnScope.() -> Unit) {
    val spacing = MaterialTheme.spacing
    val cardShape = remember(spacing.radiusMedium) { RoundedCornerShape(spacing.radiusMedium) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(MaterialTheme.appColors.surfaceRaised)
            .padding(vertical = spacing.space4),
        content = content
    )
}

@Composable
private fun SettingsSection(
    title: String,
    groupModifier: Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val spacing = MaterialTheme.spacing
    Column(modifier = Modifier.widthIn(max = spacing.contentMaxWidth).fillMaxWidth()) {
        SettingsSectionHeader(
            text = title,
            modifier = Modifier.padding(start = spacing.space14, end = spacing.space10, bottom = spacing.space6)
        )
        SettingsGroupCard(modifier = groupModifier, content = content)
    }
}

@Composable
private fun SelectableOptionRow(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    leading: @Composable () -> Unit
) {
    val spacing = MaterialTheme.spacing
    val accent = MaterialTheme.appColors.accent
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = spacing.space14, vertical = spacing.space10),
        verticalAlignment = Alignment.CenterVertically
    ) {
        leading()
        Spacer(modifier = Modifier.width(spacing.space12))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (isSelected) accent else MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (isSelected) {
            Icon(
                imageVector = LucideIcons.Check,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(spacing.iconSmallMedium)
            )
        }
    }
}

@Composable
internal fun ConfirmSheetMessage(
    icon: ImageVector,
    accentColor: Color,
    title: String,
    message: String
) {
    val spacing = MaterialTheme.spacing
    val colors = MaterialTheme.appColors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.space12)
            .padding(top = spacing.space4, bottom = spacing.space8),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        IconBadge(
            icon = icon,
            backgroundColor = accentColor,
            size = spacing.avatarLarge,
            iconSize = spacing.space28,
            cornerRadius = spacing.radiusMedium,
            tint = Color.White
        )
        Spacer(modifier = Modifier.height(spacing.space14))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = colors.textStrong,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(spacing.space16))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textBody,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
internal fun SettingSubPageHeader(
    title: String,
    onBackClick: () -> Unit,
    backgroundColor: Color = MaterialTheme.colorScheme.background
) {
    val spacing = MaterialTheme.spacing
    val titleColor = MaterialTheme.colorScheme.onBackground

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(spacing.topBarHeight)
            .background(backgroundColor)
            .padding(horizontal = spacing.space10),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SheetBackButton(onClick = onBackClick)
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = titleColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(spacing.avatarSmall))
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    onClick: () -> Unit,
    titleColor: Color = MaterialTheme.colorScheme.onBackground,
    valueText: String? = null,
    showChevron: Boolean = true
) {
    val spacing = MaterialTheme.spacing
    val colors = MaterialTheme.appColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = spacing.space16, vertical = spacing.space10),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(
            icon = icon,
            backgroundColor = iconTint,
            size = spacing.iconLarge,
            iconSize = spacing.iconSmallMedium
        )
        Spacer(modifier = Modifier.width(spacing.space14))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = titleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (valueText != null) {
            Text(
                text = valueText,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .widthIn(max = SettingsValueMaxWidth)
                    .padding(start = spacing.space8, end = spacing.space6)
            )
        }
        if (showChevron) {
            Icon(
                imageVector = LucideIcons.ChevronRight,
                contentDescription = null,
                tint = if (colors.isDark) Slate500 else Slate300,
                modifier = Modifier.size(spacing.iconSmallMedium)
            )
        }
    }
}
