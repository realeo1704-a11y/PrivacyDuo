package com.tiltfold.privacy.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tiltfold.privacy.R
import com.tiltfold.privacy.data.AppPreferences
import com.tiltfold.privacy.model.OverlayMode
import com.tiltfold.privacy.ui.theme.Amber
import com.tiltfold.privacy.ui.theme.Coral
import com.tiltfold.privacy.ui.theme.Ice
import com.tiltfold.privacy.ui.theme.Ink
import com.tiltfold.privacy.ui.theme.InkBorder
import com.tiltfold.privacy.ui.theme.InkCard
import com.tiltfold.privacy.ui.theme.InkRaised
import com.tiltfold.privacy.ui.theme.Mint
import com.tiltfold.privacy.ui.theme.Mist
import com.tiltfold.privacy.ui.theme.MistDim
import com.tiltfold.privacy.ui.theme.TiltFoldTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun PrivacyHomeScreen(
    settings: AppPreferences.OverlaySettings,
    canDrawOverlays: Boolean,
    sensorAvailable: Boolean,
    onRequestOverlayPermission: () -> Unit,
    onActivate: () -> Unit,
    onStop: () -> Unit,
    onCalibrate: () -> Unit,
    onModeSelected: (OverlayMode) -> Unit,
    onDeadZoneChange: (Float) -> Unit,
    onSensitivityChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val calibrateNeedsService = stringResource(R.string.calibrate_needs_service_snackbar)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Ink,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = InkCard,
                    contentColor = Mist,
                    shape = RoundedCornerShape(14.dp),
                )
            }
        },
    ) { innerPadding ->
        Box(Modifier.fillMaxSize().padding(innerPadding)) {
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .align(Alignment.TopCenter),
            ) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Mint.copy(alpha = 0.085f), Color.Transparent),
                        center = Offset(size.width * 0.82f, 0f),
                        radius = size.width * 0.9f,
                    ),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
            ) {
                Spacer(Modifier.height(16.dp))
                Header()
                Spacer(Modifier.height(20.dp))
                StatusCard(settings = settings, canDrawOverlays = canDrawOverlays, sensorAvailable = sensorAvailable)
                Spacer(Modifier.height(14.dp))

                val permissionStep = !canDrawOverlays
                val protectionOn = canDrawOverlays && settings.enabled
                val actionLabel = when {
                    permissionStep -> stringResource(R.string.grant_overlay_button)
                    protectionOn -> stringResource(R.string.deactivate_button)
                    else -> stringResource(R.string.activate_button)
                }
                val actionIcon = when {
                    permissionStep -> Icons.Filled.Lock
                    protectionOn -> Icons.Filled.Close
                    else -> Icons.Filled.PlayArrow
                }
                val actionEnabled = permissionStep || sensorAvailable
                HeroAction(
                    label = actionLabel,
                    icon = actionIcon,
                    active = protectionOn,
                    enabled = actionEnabled,
                    onClick = {
                        when {
                            permissionStep -> onRequestOverlayPermission()
                            protectionOn -> onStop()
                            else -> onActivate()
                        }
                    },
                )

                if (permissionStep) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = Amber,
                            modifier = Modifier.size(15.dp).padding(top = 2.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.grant_overlay_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MistDim,
                        )
                    }
                }

                if (!sensorAvailable) {
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Coral.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, Coral.copy(alpha = 0.30f)),
                    ) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                            Icon(
                                imageVector = Icons.Filled.Warning,
                                contentDescription = null,
                                tint = Coral,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.sensor_missing_warning),
                                style = MaterialTheme.typography.bodySmall,
                                color = Mist,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                CalibrationCard(
                    enabled = settings.enabled && canDrawOverlays,
                    calibrated = settings.calibrated,
                    onClick = {
                        if (settings.enabled && canDrawOverlays) {
                            onCalibrate()
                        } else {
                            scope.launch { snackbarHostState.showSnackbar(calibrateNeedsService) }
                        }
                    },
                )

                Spacer(Modifier.height(30.dp))
                SectionHeader(
                    title = stringResource(R.string.mode_section_title),
                    subtitle = stringResource(R.string.mode_section_subtitle),
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ModeCard(
                        mode = OverlayMode.BLACKOUT,
                        selected = settings.mode == OverlayMode.BLACKOUT,
                        title = stringResource(R.string.mode_black_title),
                        shortLabel = stringResource(R.string.mode_black_short),
                        onClick = { onModeSelected(OverlayMode.BLACKOUT) },
                        modifier = Modifier.weight(1f),
                    )
                    ModeCard(
                        mode = OverlayMode.FOLD,
                        selected = settings.mode == OverlayMode.FOLD,
                        title = stringResource(R.string.mode_fold_title),
                        shortLabel = stringResource(R.string.mode_fold_short),
                        onClick = { onModeSelected(OverlayMode.FOLD) },
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(
                        if (settings.mode == OverlayMode.BLACKOUT) {
                            R.string.mode_black_description
                        } else {
                            R.string.mode_fold_description
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MistDim,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )

                Spacer(Modifier.height(30.dp))
                SectionHeader(
                    title = stringResource(R.string.tuning_section_title),
                    subtitle = stringResource(R.string.tuning_section_subtitle),
                )
                Spacer(Modifier.height(12.dp))
                TuningCard(
                    deadZoneDegrees = settings.deadZoneDeg,
                    sensitivity = settings.sensitivity,
                    onDeadZoneChange = onDeadZoneChange,
                    onSensitivityChange = onSensitivityChange,
                )

                Spacer(Modifier.height(24.dp))
                InfoCard()
                Spacer(Modifier.height(24.dp))
                Footer()
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}

@Composable
private fun Header() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FoldMark()
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                color = Mist,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.app_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MistDim,
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = stringResource(R.string.version_label),
            style = MaterialTheme.typography.labelSmall,
            color = Mint.copy(alpha = 0.65f),
            fontFamily = FontFamily.Monospace,
        )
    }
}

@Composable
private fun FoldMark() {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xFF152A26), Color(0xFF0C151B))))
            .border(1.dp, Mint.copy(alpha = 0.26f), shape),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(26.dp)) {
            val w = size.width
            val h = size.height
            val gap = w * 0.10f
            val leftPanel = Path().apply {
                moveTo(0f, 0f)
                lineTo((w - gap) / 2f, 0f)
                lineTo((w - gap) / 2f + gap * 0.25f, h)
                lineTo(0f, h)
                close()
            }
            val rightPanel = Path().apply {
                moveTo((w + gap) / 2f, 0f)
                lineTo(w, 0f)
                lineTo(w, h)
                lineTo((w + gap) / 2f - gap * 0.25f, h)
                close()
            }
            drawPath(
                path = leftPanel,
                brush = Brush.verticalGradient(listOf(Mint, Mint.copy(alpha = 0.42f))),
            )
            drawPath(path = rightPanel, color = Mint.copy(alpha = 0.30f))
            drawLine(
                color = Mint.copy(alpha = 0.9f),
                start = Offset(w / 2f, h * 0.08f),
                end = Offset(w / 2f, h * 0.92f),
                strokeWidth = 1.3.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun StatusCard(
    settings: AppPreferences.OverlaySettings,
    canDrawOverlays: Boolean,
    sensorAvailable: Boolean,
) {
    val accent = when {
        !canDrawOverlays -> Amber
        !sensorAvailable -> Coral
        settings.enabled -> Mint
        else -> MistDim
    }
    val titleRes = when {
        !canDrawOverlays -> R.string.status_permission_missing
        !sensorAvailable -> R.string.status_sensor_missing
        settings.enabled -> R.string.status_active
        else -> R.string.status_inactive
    }
    val detailRes = when {
        !canDrawOverlays -> R.string.status_detail_permission
        !sensorAvailable -> R.string.status_detail_sensor
        settings.enabled && settings.mode == OverlayMode.BLACKOUT -> R.string.status_detail_black
        settings.enabled -> R.string.status_detail_fold
        else -> R.string.status_detail_inactive
    }
    val fullyActive = canDrawOverlays && sensorAvailable && settings.enabled

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = accent.copy(alpha = 0.07f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.22f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(titleRes),
                    style = MaterialTheme.typography.titleMedium,
                    color = Mist,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = stringResource(detailRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MistDim,
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = stringResource(
                    if (fullyActive) R.string.status_badge_on else R.string.status_badge_off,
                ),
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
                color = accent,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(accent.copy(alpha = 0.12f))
                    .padding(horizontal = 8.dp, vertical = 5.dp),
            )
        }
    }
}

@Composable
private fun HeroAction(
    label: String,
    icon: ImageVector,
    active: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    val contentColor = if (active) Mist else Ink
    val actionModifier = Modifier
        .fillMaxWidth()
        .height(58.dp)
        .alpha(if (enabled) 1f else 0.45f)
        .then(
            if (active) {
                Modifier
                    .clip(shape)
                    .background(InkCard)
                    .border(1.dp, InkBorder, shape)
            } else {
                Modifier
                    .shadow(
                        16.dp,
                        shape,
                        ambientColor = Mint.copy(alpha = 0.30f),
                        spotColor = Mint.copy(alpha = 0.18f),
                    )
                    .clip(shape)
                    .background(Brush.horizontalGradient(listOf(Mint, Color(0xFFA5EFFF))))
            }
        )
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .padding(horizontal = 20.dp)

    Row(modifier = actionModifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) Coral else Ink,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun CalibrationCard(
    enabled: Boolean,
    calibrated: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    Surface(
        shape = shape,
        color = InkRaised,
        border = BorderStroke(1.dp, InkBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (enabled) Mint.copy(alpha = 0.10f) else InkCard),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = null,
                    tint = if (enabled) Mint else MistDim,
                    modifier = Modifier.size(19.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.calibrate_button),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (enabled) Mist else MistDim,
                    )
                    if (calibrated) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = stringResource(R.string.calibrated_badge),
                            tint = Mint,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(
                        if (enabled) {
                            R.string.calibration_hint
                        } else {
                            R.string.calibrate_disabled_hint
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MistDim,
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, subtitle: String) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = Mist,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MistDim,
        )
    }
}

@Composable
private fun ModeCard(
    mode: OverlayMode,
    selected: Boolean,
    title: String,
    shortLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(18.dp)
    Surface(
        modifier = modifier
            .heightIn(min = 148.dp)
            .clip(shape)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton),
        shape = shape,
        color = if (selected) Color(0xFF0E1D1A) else InkRaised,
        border = BorderStroke(1.dp, if (selected) Mint.copy(alpha = 0.72f) else InkBorder),
    ) {
        Column(Modifier.padding(11.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .clip(RoundedCornerShape(11.dp)),
            ) {
                ModePreview(mode = mode, modifier = Modifier.fillMaxSize())
                if (selected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(7.dp)
                            .size(19.dp)
                            .clip(CircleShape)
                            .background(Mint),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = Ink,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(9.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = Mist,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = shortLabel,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) Mint else MistDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ModePreview(mode: OverlayMode, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawRect(brush = Brush.verticalGradient(listOf(Color(0xFF13222B), Color(0xFF0A1117))))

        drawRoundRect(
            color = Color(0xFF2C3F49),
            topLeft = Offset(w * 0.07f, h * 0.09f),
            size = Size(w * 0.17f, h * 0.035f),
            cornerRadius = CornerRadius(2.dp.toPx()),
        )
        drawRoundRect(
            brush = Brush.linearGradient(listOf(Color(0xFF2B4D45), Color(0xFF1B3341))),
            topLeft = Offset(w * 0.07f, h * 0.24f),
            size = Size(w * 0.37f, h * 0.31f),
            cornerRadius = CornerRadius(7.dp.toPx()),
        )
        drawCircle(
            color = Color(0xFF5E8A7B).copy(alpha = 0.55f),
            radius = w * 0.035f,
            center = Offset(w * 0.19f, h * 0.36f),
        )
        for (index in 0..2) {
            drawRoundRect(
                color = Color(0xFF31434D),
                topLeft = Offset(w * 0.07f, h * (0.65f + 0.075f * index)),
                size = Size(w * (0.50f - 0.08f * index), h * 0.034f),
                cornerRadius = CornerRadius(2.dp.toPx()),
            )
        }

        if (mode == OverlayMode.BLACKOUT) {
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.92f)),
                    startX = w * 0.45f,
                    endX = w,
                ),
                topLeft = Offset(w * 0.45f, 0f),
                size = Size(w * 0.55f, h),
            )
            drawLine(
                color = Mint.copy(alpha = 0.50f),
                start = Offset(w * 0.966f, h * 0.16f),
                end = Offset(w * 0.966f, h * 0.84f),
                strokeWidth = 1.dp.toPx(),
                cap = StrokeCap.Round,
            )
        } else {
            drawRect(
                brush = Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0f to Color.Transparent,
                        0.45f to Color.Black.copy(alpha = 0.55f),
                        1f to Color.Black.copy(alpha = 0.90f),
                    ),
                    startX = w * 0.5f,
                    endX = w,
                ),
                topLeft = Offset(w * 0.5f, 0f),
                size = Size(w * 0.5f, h),
            )
            drawRect(
                brush = Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0f to Color.Transparent,
                        0.35f to Color.Black.copy(alpha = 0.85f),
                        0.52f to Color(0xFFEFFFFA).copy(alpha = 0.60f),
                        0.66f to Color.Black.copy(alpha = 0.65f),
                        1f to Color.Transparent,
                    ),
                    startX = w * 0.42f,
                    endX = w * 0.58f,
                ),
                topLeft = Offset(w * 0.42f, 0f),
                size = Size(w * 0.16f, h),
            )
            drawLine(
                color = Color(0xFFF4FFFC),
                start = Offset(w * 0.522f, 0f),
                end = Offset(w * 0.522f, h),
                strokeWidth = 1.1.dp.toPx(),
            )
        }
    }
}

@Composable
private fun TuningCard(
    deadZoneDegrees: Float,
    sensitivity: Float,
    onDeadZoneChange: (Float) -> Unit,
    onSensitivityChange: (Float) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = InkRaised,
        border = BorderStroke(1.dp, InkBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 17.dp)) {
            SliderHeader(
                title = stringResource(R.string.dead_zone_title),
                value = stringResource(R.string.dead_zone_value, deadZoneDegrees.roundToInt()),
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = stringResource(R.string.dead_zone_description),
                style = MaterialTheme.typography.bodySmall,
                color = MistDim,
            )
            Slider(
                value = deadZoneDegrees,
                onValueChange = onDeadZoneChange,
                valueRange = AppPreferences.DEAD_ZONE_MIN_DEG..AppPreferences.DEAD_ZONE_MAX_DEG,
                steps = 19,
                colors = tiltFoldSliderColors(),
            )
            SliderBounds(minLabel = "5°", maxLabel = "25°")

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = InkBorder)
            Spacer(Modifier.height(16.dp))

            SliderHeader(
                title = stringResource(R.string.sensitivity_title),
                value = stringResource(
                    R.string.sensitivity_value,
                    (sensitivity * 100f).roundToInt(),
                ),
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = stringResource(R.string.sensitivity_description),
                style = MaterialTheme.typography.bodySmall,
                color = MistDim,
            )
            Slider(
                value = sensitivity,
                onValueChange = onSensitivityChange,
                valueRange = AppPreferences.SENSITIVITY_MIN..AppPreferences.SENSITIVITY_MAX,
                steps = 0,
                colors = tiltFoldSliderColors(),
            )
            SliderBounds(minLabel = "50%", maxLabel = "200%")
        }
    }
}

@Composable
private fun SliderHeader(title: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = Mist,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(Mint.copy(alpha = 0.12f))
                .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                color = Mint,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun SliderBounds(minLabel: String, maxLabel: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(minLabel, style = MaterialTheme.typography.labelSmall, color = MistDim)
        Text(maxLabel, style = MaterialTheme.typography.labelSmall, color = MistDim)
    }
}

@Composable
private fun tiltFoldSliderColors() = SliderDefaults.colors(
    thumbColor = Mint,
    activeTrackColor = Mint,
    inactiveTrackColor = InkBorder,
    activeTickColor = Color.Transparent,
    inactiveTickColor = Color.Transparent,
)

@Composable
private fun InfoCard() {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = InkRaised,
        border = BorderStroke(1.dp, InkBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            Icon(
                imageVector = Icons.Filled.Info,
                contentDescription = null,
                tint = Ice,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = stringResource(R.string.info_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = Mist,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.info_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MistDim,
                )
            }
        }
    }
}

@Composable
private fun Footer() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.Lock,
            contentDescription = null,
            tint = Mint.copy(alpha = 0.65f),
            modifier = Modifier.size(13.dp),
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = stringResource(R.string.privacy_note),
            style = MaterialTheme.typography.labelSmall,
            color = MistDim,
            textAlign = TextAlign.Center,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF070B10, widthDp = 412, heightDp = 960)
@Composable
private fun PrivacyHomePreview() {
    TiltFoldTheme {
        PrivacyHomeScreen(
            settings = AppPreferences.OverlaySettings(
                mode = OverlayMode.BLACKOUT,
                enabled = true,
                calibrated = true,
            ),
            canDrawOverlays = true,
            sensorAvailable = true,
            onRequestOverlayPermission = {},
            onActivate = {},
            onStop = {},
            onCalibrate = {},
            onModeSelected = {},
            onDeadZoneChange = {},
            onSensitivityChange = {},
        )
    }
}
