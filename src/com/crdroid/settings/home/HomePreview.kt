/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.crdroid.settings.home

import android.content.Context
import android.text.format.DateFormat
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.settings.R
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// The preview is laid out in fixed units and scaled to the room it gets, so its proportions and
// the positions the tapping hand visits do not depend on screen, display or font size.

/** Room left around the device body, wide enough to make the thin side keys easy to tap. */
private val KEY_MARGIN = 36.dp
private val KEY_WIDTH = 7.dp
/** On tablets the keys sit next to each other, at the start of the top edge. */
private val TABLET_POWER_X = 36.dp
private val TABLET_POWER_LENGTH = 80.dp
private val TABLET_VOLUME_X = 116.dp
private val TABLET_VOLUME_LENGTH = 124.dp
private const val HAND_STEP_MILLIS = 1500
private const val HAND_FADE_MILLIS = 300
private const val PULSE_MILLIS = 3000
private const val PULSE_ROUNDS = 2

/** How long the preview rests before the hints play again. */
private const val HINT_PAUSE_MILLIS = 5000L

/** The keys the device has; only these are drawn. */
data class DeviceKeys(val power: Boolean, val volume: Boolean)

/**
 * The tappable device. While [showHints] is set, a hand visits every target and the targets
 * pulse one after the other. This plays once, rests for a few seconds and then repeats.
 * [selected] is the target whose page is open next to the preview, if any.
 */
@Composable
fun DevicePreview(
    isTablet: Boolean,
    keys: DeviceKeys,
    showHints: Boolean,
    selected: HomeTarget?,
    onOpen: (HomeTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    val baseWidth = (if (isTablet) TabletSize.width else PhoneSize.width) + KEY_MARGIN * 2
    val baseHeight = if (isTablet) TabletSize.height + KEY_MARGIN else PhoneSize.height
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val density = LocalDensity.current
        val scale = minOf(maxWidth / baseWidth, maxHeight / baseHeight, 1.25f)
        CompositionLocalProvider(
            LocalDensity provides Density(density.density * scale, fontScale = 1f),
            LocalLayoutDirection provides LayoutDirection.Ltr,
            LocalSelectedTarget provides selected,
        ) {
            // Four areas of the screen, then one side key on phones or each of them on tablets
            val stopCount = 4 +
                if (isTablet) listOf(keys.volume, keys.power).count { it } else 1
            val hintTime = if (showHints) rememberHintTime(stopCount) else null
            if (isTablet) TabletPreview(keys, hintTime, onOpen)
            else PhonePreview(keys, hintTime, onOpen)
        }
    }
}

private val LocalSelectedTarget = compositionLocalOf<HomeTarget?> { null }

private object PhoneSize {
    val width = 260.dp
    val height = 512.dp
}

private object TabletSize {
    val width = 560.dp
    val height = 400.dp
}

@Composable
private fun PhonePreview(keys: DeviceKeys, hintTime: State<Float>?, onOpen: (HomeTarget) -> Unit) {
    val scheme = previewColorScheme()
    val stops = buildList {
        add(DpOffset(130.dp, 33.dp))
        add(DpOffset(130.dp, 96.dp))
        add(DpOffset(130.dp, 300.dp))
        add(DpOffset(130.dp, 452.dp))
        if (keys.volume) add(DpOffset(263.dp, 232.dp))
        else if (keys.power) add(DpOffset(263.dp, 134.dp))
    }.map { it + DpOffset(KEY_MARGIN, 0.dp) }

    Box(
        Modifier
            .size(PhoneSize.width + KEY_MARGIN * 2, PhoneSize.height)
            .tappingHand(hintTime, stops)
    ) {
        if (keys.power) {
            SideKey(R.string.home_preview_power, scheme, hintTime, vertical = true, length = 60.dp,
                modifier = Modifier.offset(KEY_MARGIN + PhoneSize.width - 8.dp, 104.dp),
                onClick = { onOpen(HomeTarget.BUTTONS) })
        }
        if (keys.volume) {
            SideKey(R.string.home_preview_volume, scheme, hintTime, vertical = true, length = 104.dp,
                modifier = Modifier.offset(KEY_MARGIN + PhoneSize.width - 8.dp, 180.dp),
                onClick = { onOpen(HomeTarget.BUTTONS) })
        }
        DeviceBody(
            scheme, PhoneSize.width, PhoneSize.height, bezel = 7.dp, corner = 46.dp,
            modifier = Modifier.offset(x = KEY_MARGIN),
        ) {
            // Camera cutout
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = 19.dp)
                    .size(14.dp)
                    .background(Color.Black, CircleShape)
            )
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StatusBarTarget(scheme, hintTime, onOpen)
                QuickSettingsTarget(scheme, hintTime, onOpen)
                LockScreenTarget(scheme, hintTime, onOpen, Modifier.weight(1f).fillMaxWidth())
                PreviewTarget(
                    R.string.home_preview_notifications, scheme, hintTime, phase = 3, corner = 24.dp,
                    scrim = 0.45f, target = HomeTarget.NOTIFICATIONS, onOpen = onOpen,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        NotificationIcon(scheme, 32.dp)
                        Column {
                            PreviewText(stringResource(R.string.notifications_title), 12)
                            PreviewText(
                                stringResource(R.string.home_preview_notifications_hint), 11,
                                weight = FontWeight.Medium)
                        }
                    }
                }
                Box(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .size(90.dp, 4.dp)
                        .background(Color.White, CircleShape)
                )
            }
        }
    }
}

@Composable
private fun TabletPreview(keys: DeviceKeys, hintTime: State<Float>?, onOpen: (HomeTarget) -> Unit) {
    val scheme = previewColorScheme()
    val stops = buildList {
        add(DpOffset(280.dp, 40.dp))
        add(DpOffset(420.dp, 108.dp))
        add(DpOffset(157.dp, 260.dp))
        add(DpOffset(420.dp, 280.dp))
        if (keys.power) add(DpOffset(TABLET_POWER_X + TABLET_POWER_LENGTH / 2, 0.dp))
        if (keys.volume) add(DpOffset(TABLET_VOLUME_X + TABLET_VOLUME_LENGTH / 2, 0.dp))
    }.map { it + DpOffset(KEY_MARGIN, KEY_MARGIN) }

    Box(
        Modifier
            .size(TabletSize.width + KEY_MARGIN * 2, TabletSize.height + KEY_MARGIN)
            .tappingHand(hintTime, stops)
    ) {
        if (keys.power) {
            SideKey(R.string.home_preview_power, scheme, hintTime, vertical = false,
                length = TABLET_POWER_LENGTH,
                modifier = Modifier.offset(KEY_MARGIN + TABLET_POWER_X, 0.dp),
                onClick = { onOpen(HomeTarget.BUTTONS) })
        }
        if (keys.volume) {
            SideKey(R.string.home_preview_volume, scheme, hintTime, vertical = false,
                length = TABLET_VOLUME_LENGTH,
                modifier = Modifier.offset(KEY_MARGIN + TABLET_VOLUME_X, 0.dp),
                onClick = { onOpen(HomeTarget.BUTTONS) })
        }
        DeviceBody(
            scheme, TabletSize.width, TabletSize.height, bezel = 12.dp, corner = 38.dp,
            modifier = Modifier.offset(KEY_MARGIN, KEY_MARGIN),
        ) {
            Column(
                Modifier.fillMaxSize().padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StatusBarTarget(scheme, hintTime, onOpen)
                Row(
                    Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LockScreenTarget(
                        scheme, hintTime, onOpen, Modifier.weight(1f).fillMaxHeight())
                    Column(
                        Modifier.width(236.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        QuickSettingsTarget(scheme, hintTime, onOpen)
                        PreviewTarget(
                            R.string.home_preview_notifications, scheme, hintTime, phase = 3,
                            corner = 26.dp, scrim = 0.45f,
                            target = HomeTarget.NOTIFICATIONS, onOpen = onOpen,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        ) {
                            Column(
                                Modifier.align(Alignment.Center).padding(horizontal = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                NotificationIcon(scheme, 36.dp)
                                Spacer(Modifier.height(8.dp))
                                PreviewText(stringResource(R.string.notifications_title), 13)
                                PreviewText(
                                    stringResource(R.string.home_preview_notifications_hint), 11,
                                    weight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Parts shared by the phone and the tablet
// ---------------------------------------------------------------------------

/** The screen shows a dark wallpaper in both themes, so it always takes the dark colors. */
@Composable
private fun previewColorScheme(): ColorScheme {
    val context = LocalContext.current
    val current = MaterialTheme.colorScheme
    return remember(context, current) { dynamicDarkColorScheme(context) }
}

@Composable
private fun DeviceBody(
    scheme: ColorScheme,
    width: Dp,
    height: Dp,
    bezel: Dp,
    corner: Dp,
    modifier: Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(corner)
    Box(
        modifier
            .size(width, height)
            .shadow(12.dp, shape)
            .background(scheme.outlineVariant, shape)
            .border(2.dp, Color.White.copy(alpha = 0.18f), shape)
            .padding(bezel)
            .clip(RoundedCornerShape(corner - bezel))
            .background(
                Brush.linearGradient(
                    0f to scheme.onPrimary,
                    0.75f to Color(0xFF07090A),
                )
            ),
        content = content,
    )
}

@Composable
private fun StatusBarTarget(
    scheme: ColorScheme,
    hintTime: State<Float>?,
    onOpen: (HomeTarget) -> Unit,
) {
    val clock by rememberClock()
    PreviewTarget(
        R.string.home_preview_statusbar, scheme, hintTime, phase = 0, corner = 18.dp, scrim = 0.35f,
        target = HomeTarget.STATUS_BAR, onOpen = onOpen,
        modifier = Modifier.fillMaxWidth().height(36.dp),
    ) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            PreviewText(clock.time, 12)
            Spacer(Modifier.weight(1f))
            StatusIcon(R.drawable.ic_wifi)
            StatusIcon(R.drawable.ic_signal)
            StatusIcon(R.drawable.ic_battery)
        }
    }
}

@Composable
private fun StatusIcon(@DrawableRes icon: Int) {
    Icon(painterResource(icon), null, Modifier.size(14.dp), tint = Color.White)
}

@Composable
private fun QuickSettingsTarget(
    scheme: ColorScheme,
    hintTime: State<Float>?,
    onOpen: (HomeTarget) -> Unit,
) {
    PreviewTarget(
        R.string.home_preview_quicksettings, scheme, hintTime, phase = 1, corner = 26.dp,
        scrim = 0.35f, target = HomeTarget.QUICK_SETTINGS, onOpen = onOpen,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Tile(R.drawable.ic_wifi, scheme, active = true, corner = 23.dp)
                Tile(R.drawable.ic_bluetooth, scheme, active = true, corner = 16.dp)
                Tile(R.drawable.ic_flashlight, scheme, active = false, corner = 23.dp)
                Tile(R.drawable.ic_night, scheme, active = false, corner = 23.dp)
            }
            Spacer(Modifier.height(6.dp))
            PreviewText(stringResource(R.string.quicksettings_title), 11)
        }
    }
}

@Suppress("UnusedReceiverParameter")
@Composable
private fun RowScope.Tile(
    @DrawableRes icon: Int,
    scheme: ColorScheme,
    active: Boolean,
    corner: Dp,
) {
    Box(
        Modifier
            .size(46.dp)
            .background(
                if (active) scheme.primary else scheme.surfaceContainerHighest,
                RoundedCornerShape(corner),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(icon), null, Modifier.size(20.dp),
            tint = if (active) scheme.onPrimary else Color.White,
        )
    }
}

@Composable
private fun LockScreenTarget(
    scheme: ColorScheme,
    hintTime: State<Float>?,
    onOpen: (HomeTarget) -> Unit,
    modifier: Modifier,
) {
    val clock by rememberClock()
    PreviewTarget(
        R.string.home_preview_lockscreen, scheme, hintTime, phase = 2, corner = 28.dp, scrim = 0f,
        target = HomeTarget.LOCK_SCREEN, onOpen = onOpen, modifier = modifier,
    ) {
        Column(
            Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PreviewText(clock.time, 66, color = scheme.primary)
            Spacer(Modifier.height(6.dp))
            PreviewText(clock.date, 13, weight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier
                    .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                PreviewText(stringResource(R.string.lockscreen_title), 11)
            }
        }
    }
}

@Composable
private fun NotificationIcon(scheme: ColorScheme, size: Dp) {
    Box(
        Modifier.size(size).background(scheme.primary, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(R.drawable.ic_notifications), null, Modifier.size(18.dp),
            tint = scheme.onPrimary,
        )
    }
}

@Composable
private fun PreviewText(
    text: String,
    size: Int,
    color: Color = Color.White,
    weight: FontWeight = FontWeight.ExtraBold,
) {
    Text(
        text = text,
        color = color,
        fontSize = size.sp,
        lineHeight = (size * 1.25f).sp,
        fontWeight = weight,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** An outlined area of the screen that opens a page. [phase] is its place in the pulse order. */
@Composable
private fun PreviewTarget(
    label: Int,
    scheme: ColorScheme,
    hintTime: State<Float>?,
    phase: Int,
    corner: Dp,
    scrim: Float,
    target: HomeTarget,
    onOpen: (HomeTarget) -> Unit,
    modifier: Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val description = stringResource(label)
    val shape = RoundedCornerShape(corner)
    val isSelected = LocalSelectedTarget.current == target
    val tint by animateColorAsState(
        scheme.primary.copy(alpha = if (isSelected) 0.3f else 0f), label = "tint")
    val outline by animateDpAsState(if (isSelected) 4.dp else 1.5.dp, label = "outline")
    Box(
        modifier
            .pulse(hintTime, phase, corner, scheme.primary)
            .clip(shape)
            .background(Color.Black.copy(alpha = scrim))
            .background(tint)
            .border(outline, scheme.primary, shape)
            .clickable(role = Role.Button) { onOpen(target) }
            .semantics {
                contentDescription = description
                if (isSelected) selected = true
            },
        propagateMinConstraints = true,
    ) {
        Box(Modifier.clearAndSetSemantics {}, content = content)
    }
}

/** A side key: a thin bar at the edge of the body inside a larger touch area. */
@Composable
private fun SideKey(
    label: Int,
    scheme: ColorScheme,
    hintTime: State<Float>?,
    vertical: Boolean,
    length: Dp,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val description = stringResource(label)
    val touchWidth = KEY_MARGIN + 8.dp
    val shape = RoundedCornerShape(if (vertical) 0.dp else 5.dp, 5.dp,
        if (vertical) 5.dp else 0.dp, 0.dp)
    val isSelected = LocalSelectedTarget.current == HomeTarget.BUTTONS
    val glow by animateDpAsState(if (isSelected) 5.dp else 0.dp, label = "glow")
    Box(
        modifier
            .size(if (vertical) touchWidth else length, if (vertical) length else touchWidth)
            .clickable(
                interactionSource = null,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                contentDescription = description
                if (isSelected) selected = true
            },
    ) {
        Box(
            Modifier
                .align(if (vertical) Alignment.TopStart else Alignment.BottomCenter)
                .offset(x = if (vertical) 8.dp else 0.dp, y = if (vertical) 0.dp else (-8).dp)
                .size(if (vertical) KEY_WIDTH else length - 24.dp,
                    if (vertical) length else KEY_WIDTH)
                .pulse(hintTime, 4, 5.dp, scheme.primary)
                .drawBehind {
                    val spread = glow.coerceAtLeast(0.dp).toPx()
                    if (spread > 0f) drawRoundRect(
                        color = scheme.primary.copy(alpha = 0.45f),
                        topLeft = Offset(-spread, -spread),
                        size = Size(size.width + spread * 2, size.height + spread * 2),
                        cornerRadius = CornerRadius(5.dp.toPx() + spread),
                    )
                }
                .background(scheme.primary, shape)
        )
    }
}

// ---------------------------------------------------------------------------
// Clock
// ---------------------------------------------------------------------------

private data class PreviewClock(val time: String, val date: String)

@Composable
private fun rememberClock(): State<PreviewClock> {
    val context = LocalContext.current
    return produceState(readClock(context), context) {
        while (true) {
            delay(60_000 - System.currentTimeMillis() % 60_000)
            value = readClock(context)
        }
    }
}

private fun readClock(context: Context): PreviewClock {
    val now = Date()
    val locale = Locale.getDefault()
    val time = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm"
    return PreviewClock(
        time = SimpleDateFormat(time, locale).format(now),
        date = SimpleDateFormat(
            DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM"), locale).format(now),
    )
}

// ---------------------------------------------------------------------------
// Hints. Everything animated is read while drawing, so a frame never recomposes the preview.
// ---------------------------------------------------------------------------

/** Milliseconds into the tour of the hand. Nothing is animated, or drawn, during the pause. */
@Composable
private fun rememberHintTime(stopCount: Int): State<Float> {
    val tourMillis = HAND_STEP_MILLIS * stopCount
    val time = remember { Animatable(0f) }
    LaunchedEffect(time, tourMillis) {
        while (true) {
            time.snapTo(0f)
            time.animateTo(tourMillis.toFloat(), tween(tourMillis, easing = LinearEasing))
            delay(HINT_PAUSE_MILLIS)
        }
    }
    return time.asState()
}

/** A ring that grows out of the element and fades, half a second after the previous target. */
private fun Modifier.pulse(
    hintTime: State<Float>?,
    phase: Int,
    corner: Dp,
    color: Color,
): Modifier =
    if (hintTime == null) this else drawBehind {
        val time = hintTime.value - phase * 500f
        if (time < 0f || time >= PULSE_MILLIS * PULSE_ROUNDS) return@drawBehind
        val progress = time % PULSE_MILLIS / (0.3f * PULSE_MILLIS)
        if (progress >= 1f) return@drawBehind
        val spread = 7.dp.toPx() * progress
        if (spread <= 0f) return@drawBehind
        drawRoundRect(
            color = color.copy(alpha = 1f - progress),
            topLeft = Offset(-spread / 2, -spread / 2),
            size = Size(size.width + spread, size.height + spread),
            cornerRadius = CornerRadius(corner.toPx() + spread / 2),
            style = Stroke(spread),
        )
    }

/** Draws a hand over the content that taps each of [stops] in turn. */
@Composable
private fun Modifier.tappingHand(hintTime: State<Float>?, stops: List<DpOffset>): Modifier {
    if (hintTime == null) return this
    val hand = remember { PathParser().parsePathString(HAND_PATH).toPath() }
    val tourMillis = HAND_STEP_MILLIS * stops.size
    return drawWithContent {
        drawContent()
        val time = hintTime.value
        val alpha = (minOf(time, tourMillis - time) / HAND_FADE_MILLIS).coerceIn(0f, 1f)
        if (alpha == 0f) return@drawWithContent
        val step = time / HAND_STEP_MILLIS
        val index = step.toInt().coerceAtMost(stops.lastIndex)
        val progress = step - index
        val travel = FastOutSlowInEasing.transform(((progress - 0.75f) / 0.25f).coerceIn(0f, 1f))
        val next = (index + 1).coerceAtMost(stops.lastIndex)
        val position = lerp(stops[index].toOffset(this), stops[next].toOffset(this), travel)
        // Goes down until the middle of the step and is up again before moving on
        val press = (1f - kotlin.math.abs(progress - 0.5f) / 0.15f).coerceIn(0f, 1f)
        drawHand(hand, position, press, ripple = (progress - 0.5f) / 0.5f, alpha)
    }
}

private fun DrawScope.drawHand(hand: Path, position: Offset, press: Float, ripple: Float,
        alpha: Float) {
    val unit = 1.dp.toPx()
    if (ripple in 0f..1f) {
        drawCircle(
            color = Color.White.copy(alpha = 0.9f * alpha * (1f - ripple)),
            radius = 22 * unit * (0.4f + 0.8f * ripple),
            center = position,
            style = Stroke(2 * unit),
        )
    }
    val scale = unit * (1f - 0.18f * press)
    withTransform({
        translate(position.x, position.y)
        scale(scale, scale, Offset.Zero)
        // The fingertip, not the corner of the drawing, is what touches the target
        translate(-17f, -3f)
    }) {
        drawPath(hand, Color.White, alpha)
        drawPath(hand, Color(0xFF111111), alpha, style = Stroke(2f, join = StrokeJoin.Round))
    }
}

private fun DpOffset.toOffset(density: Density): Offset =
    with(density) { Offset(x.toPx(), y.toPx()) }

private const val HAND_PATH =
    "M13 7a4.5 4.5 0 0 1 9 0v17a4 4 0 0 1 8 1a4 4 0 0 1 7.5 2a3.5 3.5 0 0 1 6.5 2v10" +
        "c0 9 -6 15 -14 15h-4c-6 0 -9 -3 -12 -7L5 35c-2 -4 2 -7 5 -4l3 4z"
