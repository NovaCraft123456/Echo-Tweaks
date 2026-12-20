/*
 * Echo Tweaks - a modified build of Echo Music.
 * Copyright (C) 2026 Echo Tweaks contributors.
 * Licensed under the GNU General Public License v3.0. See the LICENSE file.
 */
package echo.tweaks

import android.os.SystemClock
import androidx.compose.foundation.Indication
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import echo.music.iad1tya.ui.screens.Screens
import kotlinx.coroutines.withTimeoutOrNull

/** What a multi-tap gesture does on one tab. */
sealed interface EchoTweaksMultiTapAction {
  /** No multi-tap configured: the tab behaves exactly as upstream. */
  data object None : EchoTweaksMultiTapAction

  /** Run the normal tab action (open the tab). */
  data object Standard : EchoTweaksMultiTapAction

  /** Gesture is set to Off: do nothing, and do not open the tab. */
  data object Consume : EchoTweaksMultiTapAction

  /** Run a custom Echo Tweaks action. */
  data class Run(val action: () -> Unit) : EchoTweaksMultiTapAction
}

/** Multi-tap configuration for one tab. */
data class EchoTweaksTabGestures(
  val doubleTap: EchoTweaksMultiTapAction = EchoTweaksMultiTapAction.None,
  val tripleTap: EchoTweaksMultiTapAction = EchoTweaksMultiTapAction.None,
) {
  val hasMultiTap: Boolean
    get() =
      doubleTap !is EchoTweaksMultiTapAction.None || tripleTap !is EchoTweaksMultiTapAction.None

  /** Replace [EchoTweaksMultiTapAction.Standard] with [action] (used by the inline tab). */
  fun mapStandardTo(action: () -> Unit): EchoTweaksTabGestures =
    EchoTweaksTabGestures(
      doubleTap = doubleTap.mapStandardTo(action),
      tripleTap = tripleTap.mapStandardTo(action),
    )

  private fun EchoTweaksMultiTapAction.mapStandardTo(action: () -> Unit): EchoTweaksMultiTapAction =
    if (this is EchoTweaksMultiTapAction.Standard) EchoTweaksMultiTapAction.Run(action) else this
}

/** Resolve a configured action into a multi-tap behavior. */
fun EchoTweaksAction.toMultiTapAction(
  onTabOpen: () -> Unit,
  onTweakAction: (EchoTweaksAction) -> Unit,
): EchoTweaksMultiTapAction =
  when (this) {
    EchoTweaksAction.DEFAULT -> EchoTweaksMultiTapAction.Standard
    EchoTweaksAction.OFF -> EchoTweaksMultiTapAction.Consume
    else -> EchoTweaksMultiTapAction.Run { onTweakAction(this) }
  }

/** Resolve the long press callback. Default keeps the upstream long press. */
fun EchoTweaksConfig.resolveLongPress(
  screen: Screens,
  upstreamLongClick: (() -> Unit)?,
  onTweakAction: (EchoTweaksAction) -> Unit,
): (() -> Unit)? {
  if (!enabled) return upstreamLongClick
  return when (val action = actionFor(screen, EchoTweaksGesture.LONG_PRESS)) {
    EchoTweaksAction.DEFAULT -> upstreamLongClick
    EchoTweaksAction.OFF -> ({})
    else -> ({ onTweakAction(action) })
  }
}

/** Resolve double tap and triple tap for a tab. */
fun EchoTweaksConfig.resolveTabGestures(
  screen: Screens,
  onTweakAction: (EchoTweaksAction) -> Unit,
): EchoTweaksTabGestures {
  if (!enabled) return EchoTweaksTabGestures()
  val noop = {}
  return EchoTweaksTabGestures(
    doubleTap =
      actionFor(screen, EchoTweaksGesture.DOUBLE_TAP).toMultiTapAction(noop, onTweakAction),
    tripleTap =
      actionFor(screen, EchoTweaksGesture.TRIPLE_TAP).toMultiTapAction(noop, onTweakAction),
  )
}

/**
 * Click handling for one tab.
 *
 * When no multi-tap gesture is set, this is exactly [combinedClickable]. Otherwise it counts taps
 * on its own: a single tap waits briefly for a possible double/triple tap, and only one of the
 * configured actions runs. Long press still works.
 */
@Composable
fun Modifier.echoTweaksClickable(
  onClick: () -> Unit,
  onLongClick: (() -> Unit)?,
  gestures: EchoTweaksTabGestures,
  indication: Indication?,
  interactionSource: MutableInteractionSource,
): Modifier {
  if (!gestures.hasMultiTap) {
    return combinedClickable(
      onClick = onClick,
      onLongClick = onLongClick,
      indication = indication,
      interactionSource = interactionSource,
    )
  }
  val currentOnClick by rememberUpdatedState(onClick)
  val currentOnLongClick by rememberUpdatedState(onLongClick)
  val currentGestures by rememberUpdatedState(gestures)
  val resolvedIndication = indication ?: LocalIndication.current
  return this
    .then(Modifier.indication(interactionSource, resolvedIndication))
    .pointerInput(interactionSource) {
      detectEchoTweaksTaps(
        onSingleTap = { currentOnClick() },
        onLongPress = { currentOnLongClick?.invoke() },
        gestures = { currentGestures },
        pressDown = { offset -> interactionSource.tryEmit(PressInteraction.Press(offset)) },
        pressUp = { press -> interactionSource.tryEmit(PressInteraction.Release(press)) },
        pressCancel = { press -> interactionSource.tryEmit(PressInteraction.Cancel(press)) },
      )
    }
}

/** Result of tracking one tap from down to up, long press, or cancel. */
private sealed interface EchoTweaksTapResult {
  data object Up : EchoTweaksTapResult
  data object LongPress : EchoTweaksTapResult
  data object Cancelled : EchoTweaksTapResult
}

private suspend fun PointerInputScope.detectEchoTweaksTaps(
  onSingleTap: () -> Unit,
  onLongPress: () -> Unit,
  gestures: () -> EchoTweaksTabGestures,
  pressDown: (Offset) -> Unit,
  pressUp: (PressInteraction.Press) -> Unit,
  pressCancel: (PressInteraction.Press) -> Unit,
) {
  val multiTapTimeout = viewConfiguration.doubleTapTimeoutMillis
  val touchSlop = viewConfiguration.touchSlop
  val longPressTimeout = viewConfiguration.longPressTimeoutMillis

  awaitEachGesture {
    var pendingDown: PointerInputChange? = awaitFirstDown(requireUnconsumed = false)
    var tapCount = 0
    var lastUpTime = 0L
    var finished = false

    suspend fun AwaitPointerEventScope.trackTap(down: PointerInputChange): EchoTweaksTapResult {
      val press = PressInteraction.Press(down.position)
      pressDown(down.position)
      val longPressDeadline = SystemClock.uptimeMillis() + longPressTimeout
      while (true) {
        val remaining = longPressDeadline - SystemClock.uptimeMillis()
        if (remaining <= 0L) {
          pressUp(press)
          return EchoTweaksTapResult.Up
        }
        val event = withTimeoutOrNull(remaining) { awaitPointerEvent() }
        if (event == null) {
          pressCancel(press)
          return EchoTweaksTapResult.LongPress
        }
        val change = event.changes.firstOrNull { it.id == down.id }
        if (change == null) {
          pressCancel(press)
          return EchoTweaksTapResult.Cancelled
        }
        if (change.changedToUpIgnoreConsumed()) {
          pressUp(press)
          return EchoTweaksTapResult.Up
        }
        if (change.isConsumed) {
          pressCancel(press)
          return EchoTweaksTapResult.Cancelled
        }
        if (change.positionChanged() &&
            (change.position - down.position).getDistance() > touchSlop) {
          pressCancel(press)
          return EchoTweaksTapResult.Cancelled
        }
      }
    }

    fun finishTap() {
      val current = gestures()
      when (tapCount) {
        1 -> onSingleTap()
        2 ->
          when (val action = current.doubleTap) {
            is EchoTweaksMultiTapAction.Run -> action.action()
            EchoTweaksMultiTapAction.Standard -> onSingleTap()
            else -> {}
          }
        3 ->
          when (val action = current.tripleTap) {
            is EchoTweaksMultiTapAction.Run -> action.action()
            EchoTweaksMultiTapAction.Standard -> onSingleTap()
            else -> {}
          }
      }
    }

    while (!finished) {
      val down = pendingDown
      if (down == null) {
        val elapsed = SystemClock.uptimeMillis() - lastUpTime
        val remaining = multiTapTimeout - elapsed
        if (remaining <= 0L) {
          finishTap()
          break
        }
        val next = withTimeoutOrNull(remaining) { awaitFirstDown(requireUnconsumed = false) }
        if (next == null) {
          finishTap()
          break
        }
        pendingDown = next
        continue
      }
      pendingDown = null
      when (trackTap(down)) {
        EchoTweaksTapResult.Cancelled -> {
          finished = true
        }
        EchoTweaksTapResult.LongPress -> {
          onLongPress()
          finished = true
        }
        EchoTweaksTapResult.Up -> {
          tapCount++
          lastUpTime = SystemClock.uptimeMillis()
          val current = gestures()
          val wantsMoreTaps =
            (tapCount == 1 && current.hasMultiTap) ||
              (tapCount == 2 && current.tripleTap !is EchoTweaksMultiTapAction.None)
          if (!wantsMoreTaps) {
            finishTap()
            finished = true
          }
        }
      }
    }
  }
}
