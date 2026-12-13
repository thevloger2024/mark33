package com.mark33.coconut.remotecontrol

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import java.util.Locale
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mark33.coconut.R
import com.mark33.coconut.app.ui.components.CoconutCard
import com.mark33.coconut.app.ui.theme.LocalCoconutSemanticColors
import kotlin.math.roundToInt

@Composable
fun PcControlInputPane(
    hasIdentity: Boolean,
    onSignAction: (PcControlAction) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val semantics = LocalCoconutSemanticColors.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.22f)

    var sensitivity by rememberSaveable { mutableFloatStateOf(1.2f) }
    var lastDx by remember { mutableIntStateOf(0) }
    var lastDy by remember { mutableIntStateOf(0) }
    var activeTouchPoint by remember { mutableStateOf<Offset?>(null) }
    var textDraft by rememberSaveable { mutableStateOf("") }
    var pendingPowerConfirm by remember { mutableStateOf<PcControlPowerAction?>(null) }

    fun dispatchSigned(action: PcControlAction, toast: String? = null) {
        if (!hasIdentity) {
            onShowMessage("Generate an Android Keystore identity in Pairing before signing commands.")
            return
        }
        onSignAction(action)
        toast?.let(onShowMessage)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Precision Touchpad & Scroll Track Card
        CoconutCard(modifier = Modifier.testTag("pc_touchpad_card")) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.TouchApp,
                        contentDescription = null,
                        tint = primaryColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Remote Touchpad",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Text(
                    text = "dx:${if (lastDx >= 0) "+" else ""}$lastDx  dy:${if (lastDy >= 0) "+" else ""}$lastDy",
                    style = MaterialTheme.typography.labelMedium,
                    color = primaryColor
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            val touchpadCd = stringResource(R.string.cd_touchpad_surface)
            val scrollCd = stringResource(R.string.cd_scroll_strip)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Main Dot-Matrix Trackpad Surface
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, semantics.cardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .semantics { contentDescription = touchpadCd }
                        .testTag("pc_touchpad_surface")
                        .pointerInput(hasIdentity) {
                            detectTapGestures(
                                onTap = { offset ->
                                    activeTouchPoint = offset
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    dispatchSigned(
                                        PcControlAction.PointerButton(PcControlPointerButton.LEFT, "tap")
                                    )
                                }
                            )
                        }
                        .pointerInput(hasIdentity, sensitivity) {
                            var accumX = 0f
                            var accumY = 0f
                            detectDragGestures(
                                onDragStart = { start ->
                                    activeTouchPoint = start
                                    accumX = 0f
                                    accumY = 0f
                                },
                                onDragEnd = {
                                    val dx = (accumX * sensitivity).roundToInt()
                                    val dy = (accumY * sensitivity).roundToInt()
                                    if (dx != 0 || dy != 0) {
                                        lastDx = dx
                                        lastDy = dy
                                        dispatchSigned(PcControlAction.PointerMove(dx, dy))
                                    }
                                    activeTouchPoint = null
                                },
                                onDragCancel = { activeTouchPoint = null },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    activeTouchPoint = change.position
                                    accumX += dragAmount.x
                                    accumY += dragAmount.y
                                    lastDx = (dragAmount.x * sensitivity).roundToInt()
                                    lastDy = (dragAmount.y * sensitivity).roundToInt()
                                }
                            )
                        }
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val step = 22.dp.toPx()
                            var x = step
                            while (x < size.width) {
                                var y = step
                                while (y < size.height) {
                                    drawCircle(
                                        color = gridColor,
                                        radius = 1.4.dp.toPx(),
                                        center = Offset(x, y)
                                    )
                                    y += step
                                }
                                x += step
                            }
                            activeTouchPoint?.let { pos ->
                                drawCircle(
                                    color = primaryColor.copy(alpha = 0.22f),
                                    radius = 28.dp.toPx(),
                                    center = pos
                                )
                                drawCircle(
                                    color = primaryColor,
                                    radius = 6.dp.toPx(),
                                    center = pos
                                )
                            }
                        }
                        Text(
                            text = "Drag to move · Tap for left click",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 10.dp)
                        )
                    }
                }

                // Dedicated Right-Edge Vertical Scroll Track
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, semantics.cardBorder),
                    modifier = Modifier
                        .width(54.dp)
                        .fillMaxHeight()
                        .semantics { contentDescription = scrollCd }
                        .testTag("pc_scroll_strip")
                        .pointerInput(hasIdentity) {
                            var accumScroll = 0f
                            detectDragGestures(
                                onDragStart = { accumScroll = 0f },
                                onDragEnd = {
                                    val delta = (accumScroll / 3f).roundToInt()
                                    if (delta != 0) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        dispatchSigned(PcControlAction.Scroll(delta))
                                    }
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    accumScroll += dragAmount.y
                                }
                            )
                        }
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "▲",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                        Text(
                            text = "SCRL",
                            style = MaterialTheme.typography.labelSmall,
                            color = primaryColor
                        )
                        Text(
                            text = "▼",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        dispatchSigned(
                            PcControlAction.PointerButton(PcControlPointerButton.LEFT, "click")
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("pc_left_click_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Text("Left Click")
                }

                OutlinedButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        dispatchSigned(
                            PcControlAction.PointerButton(PcControlPointerButton.RIGHT, "click")
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("pc_right_click_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Text("Right Click")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Pointer Gain",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = String.format(Locale.US, "%.1fx", sensitivity),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Slider(
                value = sensitivity,
                onValueChange = { sensitivity = it },
                valueRange = 0.5f..2.5f,
                modifier = Modifier.testTag("pc_sensitivity_slider")
            )
        }

        // Bounded Remote Keyboard Card
        CoconutCard(modifier = Modifier.testTag("pc_keyboard_card")) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Keyboard,
                    contentDescription = null,
                    tint = primaryColor,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Remote Keyboard",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = textDraft,
                onValueChange = { if (it.length <= PcControlProtocolSigner.MAX_TEXT_LENGTH) textDraft = it },
                label = { Text("Text to send to active Windows field") },
                supportingText = {
                    Text("${textDraft.length}/${PcControlProtocolSigner.MAX_TEXT_LENGTH} chars · Never echoed in diagnostics log")
                },
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pc_keyboard_input")
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = {
                    if (textDraft.isBlank()) {
                        onShowMessage("Enter text before signing a TextInput request.")
                    } else {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        val payload = textDraft
                        textDraft = ""
                        dispatchSigned(
                            PcControlAction.TextInput(payload),
                            "Signed TextInput locally (${payload.length} chars)."
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pc_send_text_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sign & Queue TextInput")
            }
        }

        // Media Transport & Guarded Power Card
        CoconutCard(modifier = Modifier.testTag("pc_media_power_card")) {
            Text(
                text = "Media & Guarded Power",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val mediaButtons = listOf(
                    Triple(PcControlMediaKey.PREVIOUS, Icons.Filled.SkipPrevious, "Previous track"),
                    Triple(PcControlMediaKey.PLAY_PAUSE, Icons.Filled.PlayArrow, "Play or pause"),
                    Triple(PcControlMediaKey.NEXT, Icons.Filled.SkipNext, "Next track"),
                    Triple(PcControlMediaKey.MUTE, Icons.AutoMirrored.Filled.VolumeOff, "Mute audio"),
                    Triple(PcControlMediaKey.VOLUME_DOWN, Icons.AutoMirrored.Filled.VolumeDown, "Volume down"),
                    Triple(PcControlMediaKey.VOLUME_UP, Icons.AutoMirrored.Filled.VolumeUp, "Volume up")
                )
                mediaButtons.forEach { (key, icon, cd) ->
                    FilledTonalIconButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            dispatchSigned(PcControlAction.MediaKey(key), "Signed MediaKey (${key.label}).")
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("pc_media_${key.wireValue}")
                    ) {
                        Icon(imageVector = icon, contentDescription = cd)
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        dispatchSigned(PcControlAction.LockLaptop, "Signed LockLaptop locally.")
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("pc_lock_laptop_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Lock")
                }

                OutlinedButton(
                    onClick = { pendingPowerConfirm = PcControlPowerAction.SLEEP },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("pc_sleep_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(Icons.Filled.Bedtime, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Sleep")
                }

                Button(
                    onClick = { pendingPowerConfirm = PcControlPowerAction.SHUTDOWN },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("pc_shutdown_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(Icons.Filled.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Power")
                }
            }
        }
    }

    pendingPowerConfirm?.let { action ->
        AlertDialog(
            onDismissRequest = { pendingPowerConfirm = null },
            title = { Text("Confirm ${action.label}") },
            text = { Text(action.warningText) },
            confirmButton = {
                Button(
                    onClick = {
                        pendingPowerConfirm = null
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        dispatchSigned(
                            PcControlAction.ConfirmedPowerAction(action, confirmedByOwner = true),
                            "Signed ConfirmedPowerAction (${action.label})."
                        )
                    },
                    modifier = Modifier.testTag("pc_confirm_power_dialog_button")
                ) {
                    Text("Sign ${action.label}")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingPowerConfirm = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
