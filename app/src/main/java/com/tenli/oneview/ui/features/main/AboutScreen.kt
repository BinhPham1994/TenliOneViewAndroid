package com.tenli.oneview.ui.features.main

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import com.tenli.oneview.BuildConfig
import com.tenli.oneview.R
import com.tenli.oneview.ui.theme.appColors
import com.tenli.oneview.ui.theme.spacing

/** Màn hình Giới thiệu: hiển thị icon ứng dụng, tên "Tenli OneView" và phiên bản lấy từ [BuildConfig.VERSION_NAME] */
@Composable
internal fun MobileAboutScreen(
    onBackClick: () -> Unit
) {
    val spacing = MaterialTheme.spacing
    val colors = MaterialTheme.appColors
    val backgroundColor = if (colors.isDark) colors.pageBg else colors.surface
    val brandTitle = remember(colors.textTitle, colors.accent) {
        buildAnnotatedString {
            withStyle(SpanStyle(color = colors.textTitle)) { append("Tenli ") }
            withStyle(SpanStyle(color = colors.accent)) { append("OneView") }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .statusBarsPadding()
    ) {
        SettingSubPageHeader(
            title = stringResource(id = R.string.setting_introduce),
            onBackClick = onBackClick,
            backgroundColor = backgroundColor
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(top = spacing.aboutTopPadding, start = spacing.paddingScreen, end = spacing.paddingScreen),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = R.drawable.logo_pwa),
                contentDescription = stringResource(id = R.string.intro_logo_description),
                modifier = Modifier.size(spacing.logoAbout)
            )
            Spacer(modifier = Modifier.height(spacing.space2))
            Text(
                text = brandTitle,
                style = MaterialTheme.typography.headlineLarge,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(spacing.space6))
            Text(
                text = stringResource(id = R.string.intro_version_label, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = colors.textSubtle,
                textAlign = TextAlign.Center
            )
        }
    }
}
