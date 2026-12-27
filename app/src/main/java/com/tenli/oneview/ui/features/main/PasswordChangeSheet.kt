package com.tenli.oneview.ui.features.main

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tenli.oneview.R
import com.tenli.oneview.ui.component.IconBadge
import com.tenli.oneview.ui.component.MobileNativeBottomSheet
import com.tenli.oneview.ui.component.SheetActionButtons
import com.tenli.oneview.ui.component.rememberIsEnglish
import com.tenli.oneview.ui.theme.LucideIcons
import com.tenli.oneview.ui.theme.appColors
import com.tenli.oneview.ui.theme.spacing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

private const val ERROR_BOX_BG_ALPHA = 0.12f
private const val ERROR_BOX_BORDER_ALPHA = 0.25f
private const val PASSWORD_SHEET_FOCUS_DELAY_MS = 700L
private const val KEYBOARD_SHOW_DELAY_MS = 100L
private val PasswordMask = PasswordVisualTransformation()

@Composable
private fun passwordChangeErrorText(error: PasswordChangeError, isEn: Boolean): String = when (error) {
    PasswordChangeError.EmptyFields -> if (isEn) "Please fill in all fields" else "Vui lòng nhập đầy đủ thông tin"
    PasswordChangeError.TooShort -> if (isEn) "New password must be at least 6 characters" else "Mật khẩu mới phải có ít nhất 6 ký tự"
    PasswordChangeError.Mismatch -> stringResource(id = R.string.err_passwords_mismatch)
    PasswordChangeError.UserNotFound -> if (isEn) "User information not found" else "Không tìm thấy thông tin người dùng"
    is PasswordChangeError.WrongCurrentPassword ->
        if (isEn) "Current password is incorrect (${error.code})" else "Mật khẩu hiện tại không đúng (${error.code})"
    is PasswordChangeError.Unexpected ->
        error.message ?: if (isEn) "An error occurred while changing password" else "Có lỗi xảy ra khi đổi mật khẩu"
}

@Composable
internal fun MobilePasswordChangeSheet(
    viewModel: MainViewModel,
    onDismiss: () -> Unit,
    onSuccess: () -> Unit
) {
    val isEn = rememberIsEnglish()
    val keyboardController = LocalSoftwareKeyboardController.current
    val state by viewModel.passwordChangeState.collectAsStateWithLifecycle()

    val oldPasswordFocusRequester = remember { FocusRequester() }
    val newPasswordFocusRequester = remember { FocusRequester() }
    val confirmPasswordFocusRequester = remember { FocusRequester() }

    var oldPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showOld by remember { mutableStateOf(false) }
    var showNew by remember { mutableStateOf(false) }
    var showConfirm by remember { mutableStateOf(false) }

    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing

    DisposableEffect(viewModel) {
        viewModel.resetPasswordChange()
        onDispose { viewModel.resetPasswordChange() }
    }

    val currentOnSuccess by rememberUpdatedState(onSuccess)
    LaunchedEffect(state.isSuccess) {
        if (state.isSuccess) currentOnSuccess()
    }

    LaunchedEffect(Unit) {
        delay(PASSWORD_SHEET_FOCUS_DELAY_MS)
        try {
            oldPasswordFocusRequester.requestFocus()
            delay(KEYBOARD_SHOW_DELAY_MS)
            keyboardController?.show()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    MobileNativeBottomSheet(
        title = stringResource(id = R.string.acc_password_security),
        icon = LucideIcons.Lock,
        iconColor = colors.success,
        onDismiss = onDismiss
    ) {
        val error = state.error
        if (error != null) {
            val errorShape = remember(spacing.radiusCompact) { RoundedCornerShape(spacing.radiusCompact) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = spacing.space12)
                    .clip(errorShape)
                    .background(colors.error.copy(alpha = ERROR_BOX_BG_ALPHA))
                    .border(spacing.borderMedium, colors.error.copy(alpha = ERROR_BOX_BORDER_ALPHA), errorShape)
                    .padding(horizontal = spacing.space12, vertical = spacing.space10)
            ) {
                Text(
                    text = passwordChangeErrorText(error, isEn),
                    color = colors.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        OptionsCard {
            PasswordFieldRow(
                badgeColor = colors.accent,
                badgeIcon = LucideIcons.Lock,
                placeholder = if (isEn) "Current password" else "Mật khẩu hiện tại",
                value = oldPassword,
                onValueChange = {
                    oldPassword = it
                    viewModel.clearPasswordChangeError()
                },
                isVisible = showOld,
                onToggleVisible = { showOld = !showOld },
                focusRequester = oldPasswordFocusRequester,
                imeAction = ImeAction.Next,
                onImeAction = {
                    try {
                        newPasswordFocusRequester.requestFocus()
                    } catch (_: Exception) {
                    }
                }
            )
            PasswordFieldDivider()
            PasswordFieldRow(
                badgeColor = colors.warning,
                badgeIcon = LucideIcons.ShieldAlert,
                placeholder = stringResource(id = R.string.forgot_pass_new_pass_hint),
                value = newPassword,
                onValueChange = {
                    newPassword = it
                    viewModel.clearPasswordChangeError()
                },
                isVisible = showNew,
                onToggleVisible = { showNew = !showNew },
                focusRequester = newPasswordFocusRequester,
                imeAction = ImeAction.Next,
                onImeAction = {
                    try {
                        confirmPasswordFocusRequester.requestFocus()
                    } catch (_: Exception) {
                    }
                }
            )
            PasswordFieldDivider()
            PasswordFieldRow(
                badgeColor = colors.success,
                badgeIcon = LucideIcons.CheckCircle,
                placeholder = stringResource(id = R.string.forgot_pass_confirm_pass_hint),
                value = confirmPassword,
                onValueChange = {
                    confirmPassword = it
                    viewModel.clearPasswordChangeError()
                },
                isVisible = showConfirm,
                onToggleVisible = { showConfirm = !showConfirm },
                focusRequester = confirmPasswordFocusRequester,
                imeAction = ImeAction.Done,
                onImeAction = { keyboardController?.hide() }
            )
        }

        Spacer(modifier = Modifier.height(spacing.space16))

        SheetActionButtons(
            cancelText = stringResource(id = R.string.dialog_btn_cancel),
            confirmText = if (isEn) "Confirm" else "Xác nhận",
            onCancel = onDismiss,
            onConfirm = { viewModel.changePassword(oldPassword, newPassword, confirmPassword) },
            enabled = !state.isSubmitting,
            isLoading = state.isSubmitting
        )
    }
}

@Composable
private fun PasswordFieldDivider() {
    HorizontalDivider(
        thickness = MaterialTheme.spacing.borderThin,
        color = MaterialTheme.appColors.border,
        modifier = Modifier.padding(horizontal = MaterialTheme.spacing.space14)
    )
}

@Composable
private fun PasswordFieldRow(
    badgeColor: Color,
    badgeIcon: ImageVector,
    placeholder: String,
    value: String,
    onValueChange: (String) -> Unit,
    isVisible: Boolean,
    onToggleVisible: () -> Unit,
    focusRequester: FocusRequester,
    imeAction: ImeAction = ImeAction.Next,
    onImeAction: () -> Unit = {}
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val spacing = MaterialTheme.spacing
    val colors = MaterialTheme.appColors
    val textColor = colors.textTitle
    val placeholderColor = colors.textMuted
    val baseTextStyle = MaterialTheme.typography.bodyMedium
    val textStyle = remember(baseTextStyle, textColor) {
        baseTextStyle.copy(color = textColor, fontWeight = FontWeight.Medium)
    }
    val cursorBrush = remember(colors.accent) { SolidColor(colors.accent) }
    val keyboardOptions = remember(imeAction) {
        KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = imeAction)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                try {
                    focusRequester.requestFocus()
                    keyboardController?.show()
                } catch (_: Exception) {
                }
            }
            .padding(horizontal = spacing.space14, vertical = spacing.space12),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon = badgeIcon, backgroundColor = badgeColor, contentDescription = placeholder)
        Spacer(modifier = Modifier.width(spacing.space12))
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    color = placeholderColor,
                    style = baseTextStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = textStyle,
                visualTransformation = if (isVisible) VisualTransformation.None else PasswordMask,
                keyboardOptions = keyboardOptions,
                keyboardActions = KeyboardActions(
                    onNext = { onImeAction() },
                    onDone = { onImeAction() }
                ),
                cursorBrush = cursorBrush,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
            )
        }
        Icon(
            imageVector = if (isVisible) LucideIcons.EyeOff else LucideIcons.Eye,
            contentDescription = null,
            tint = placeholderColor,
            modifier = Modifier
                .size(spacing.iconRegular)
                .clickable(onClick = onToggleVisible)
        )
    }
}
