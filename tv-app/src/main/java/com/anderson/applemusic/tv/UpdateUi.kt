package com.anderson.applemusic.tv

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.anderson.applemusic.core.update.UpdatePhase
import com.anderson.applemusic.core.update.UpdateStep
import com.anderson.applemusic.core.update.UpdateUiState

/**
 * Header entry point for the updater: a D-pad focusable chip next to the player chip.
 */
@Composable
internal fun UpdatesChip(onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        if (focused) 1.04f else 1f,
        animationSpec = FocusScaleSpec,
        label = "updatesChipScale",
    )
    Box(
        modifier = Modifier
            .scale(scale)
            .height(36.dp)
            .clip(RoundedCornerShape(50))
            // Ghost chip: it stays in the header without competing with the tabs/player.
            .background(if (focused) SurfaceFocused else Color.Transparent)
            .border(
                BorderStroke(2.dp, if (focused) Color.White else Color.Transparent),
                RoundedCornerShape(50),
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable { onClick() }
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.update_check),
            color = if (focused) TextPrimary else TextSecondary,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Normal,
            maxLines = 1,
        )
    }
}

/**
 * Modal shown for every updater phase. The system install dialog sits above it, so the
 * overlay only carries the download progress and the engine-then-app explanation.
 */
@Composable
internal fun UpdateOverlay(
    state: UpdateUiState,
    currentVersionName: String,
    onInstall: () -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (state.phase == UpdatePhase.IDLE) return

    val context = LocalContext.current
    val dismissible = state.phase != UpdatePhase.DOWNLOADING &&
        state.phase != UpdatePhase.INSTALLING
    BackHandler(enabled = dismissible) { onDismiss() }

    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.78f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .clip(RoundedCornerShape(OverlayRadius))
                .background(Surface)
                .border(BorderStroke(1.dp, Color(0x33FFFFFF)), RoundedCornerShape(OverlayRadius))
                .padding(28.dp),
        ) {
            when (state.phase) {
                UpdatePhase.CHECKING -> {
                    Title(stringResource(R.string.update_checking))
                    Body(stringResource(R.string.update_check_description))
                    ButtonsRow {
                        DialogButton(
                            stringResource(R.string.cancel),
                            primary = false,
                            onClick = onCancel,
                        )
                    }
                }

                UpdatePhase.UP_TO_DATE -> {
                    Title(stringResource(R.string.up_to_date))
                    Body(stringResource(R.string.up_to_date_description, currentVersionName))
                    ButtonsRow {
                        DialogButton(
                            stringResource(R.string.close),
                            primary = true,
                            onClick = onDismiss,
                            autoFocus = true,
                        )
                    }
                }

                UpdatePhase.AVAILABLE -> {
                    val plan = state.plan
                    Title(stringResource(R.string.update_available, plan?.info?.version.orEmpty()))
                    Body(
                        stringResource(
                            R.string.update_versions,
                            currentVersionName,
                            plan?.info?.version.orEmpty(),
                        ),
                    )
                    Spacer(Modifier.height(8.dp))
                    plan?.steps?.forEach { step ->
                        Body(
                            "• ${updateStepLabel(context, step)} — ${formatSize(context, step.asset.size)}" +
                                if (step.engine) context.getString(R.string.engine_installed_first) else "",
                        )
                    }
                    if ((plan?.steps?.size ?: 0) > 1) {
                        Spacer(Modifier.height(6.dp))
                        Body(stringResource(R.string.update_steps_description))
                    }
                    ButtonsRow {
                        DialogButton(
                            stringResource(R.string.update),
                            primary = true,
                            onClick = onInstall,
                            autoFocus = true,
                        )
                        DialogButton(
                            stringResource(R.string.later),
                            primary = false,
                            onClick = onDismiss,
                        )
                    }
                }

                UpdatePhase.DOWNLOADING -> {
                    val plan = state.plan
                    val step = plan?.steps?.getOrNull(state.stepIndex)
                    Title(stringResource(R.string.downloading_update))
                    if (step != null && plan != null) {
                        Body(
                            context.getString(
                                R.string.download_step,
                                updateStepLabel(context, step),
                                formatSize(context, step.asset.size),
                                state.stepIndex + 1,
                                plan.steps.size,
                            ),
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    ProgressBar(state.progress)
                    Spacer(Modifier.height(8.dp))
                    Body(
                        if (state.progress >= 0) {
                            stringResource(R.string.download_progress, state.progress)
                        } else {
                            stringResource(R.string.download_progress_unknown)
                        },
                    )
                    ButtonsRow {
                        DialogButton(
                            stringResource(R.string.cancel),
                            primary = false,
                            onClick = onCancel,
                        )
                    }
                }

                UpdatePhase.INSTALLING -> {
                    Title(stringResource(R.string.confirm_installation))
                    Body(stringResource(R.string.confirm_installation_description))
                    val plan = state.plan
                    if (plan != null && plan.steps.size > 1 && state.stepIndex == 0) {
                        Spacer(Modifier.height(6.dp))
                        Body(
                            stringResource(
                                R.string.install_next_app,
                                updateStepLabel(context, plan.steps[1]),
                            ),
                        )
                    }
                }

                UpdatePhase.DONE -> {
                    Title(stringResource(R.string.update_installed))
                    Body(stringResource(R.string.update_installed_description))
                    ButtonsRow {
                        DialogButton(
                            stringResource(R.string.close),
                            primary = true,
                            onClick = onDismiss,
                            autoFocus = true,
                        )
                    }
                }

                UpdatePhase.ERROR -> {
                    Title(stringResource(R.string.update_failed))
                    Body(state.message ?: stringResource(R.string.update_failed_description))
                    ButtonsRow {
                        DialogButton(
                            stringResource(R.string.close),
                            primary = true,
                            onClick = onDismiss,
                            autoFocus = true,
                        )
                    }
                }

                UpdatePhase.IDLE -> Unit
            }
        }
    }
}

@Composable
private fun Title(text: String) {
    Text(
        text = text,
        color = TextPrimary,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun Body(text: String) {
    Text(
        text = text,
        color = TextSecondary,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun ButtonsRow(content: @Composable () -> Unit) {
    Spacer(Modifier.height(20.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { content() }
}

@Composable
private fun ProgressBar(progress: Int) {
    val fraction = (progress.coerceIn(0, 100) / 100f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(SeekTrack),
    ) {
        Box(Modifier.fillMaxWidth(fraction).height(6.dp).background(Accent))
    }
}

@Composable
private fun DialogButton(
    text: String,
    primary: Boolean,
    onClick: () -> Unit,
    autoFocus: Boolean = false,
) {
    val focus = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        if (focused) 1.04f else 1f,
        animationSpec = FocusScaleSpec,
        label = "dialogButtonScale",
    )
    if (autoFocus) {
        LaunchedEffect(Unit) {
            withFrameNanos { }
            runCatching { focus.requestFocus() }
        }
    }
    Box(
        modifier = Modifier
            .focusRequester(focus)
            .scale(scale)
            .height(44.dp)
            .clip(RoundedCornerShape(50))
            .background(if (primary) Accent else SurfaceFocused)
            .border(
                BorderStroke(2.dp, if (focused) Color.White else Color.Transparent),
                RoundedCornerShape(50),
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable { onClick() }
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 15.sp,
            lineHeight = 19.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
    }
}

private fun updateStepLabel(context: Context, step: UpdateStep): String =
    context.getString(if (step.engine) R.string.update_engine_name else R.string.update_companion_name)

private fun formatSize(context: Context, bytes: Long): String =
    if (bytes <= 0) {
        context.getString(R.string.unknown_size)
    } else {
        context.getString(R.string.size_in_megabytes, bytes / (1024.0 * 1024.0))
    }
