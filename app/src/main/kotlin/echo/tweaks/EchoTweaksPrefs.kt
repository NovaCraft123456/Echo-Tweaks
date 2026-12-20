/*
 * Echo Tweaks - a modified build of Echo Music.
 * Copyright (C) 2026 Echo Tweaks contributors.
 * Licensed under the GNU General Public License v3.0. See the LICENSE file.
 */
package echo.tweaks

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import echo.music.iad1tya.R
import echo.music.iad1tya.ui.screens.Screens
import echo.music.iad1tya.utils.rememberPreference

/** Main tabs on the floating navigation bar that can have their own gestures. */
enum class EchoTweaksTab(
  val storageKey: String,
  val screenRoute: String,
  val titleRes: Int,
) {
  HOME("home", Screens.Home.route, R.string.home),
  PODCAST("podcast", Screens.Podcast.route, R.string.podcast),
  LIBRARY("library", Screens.Library.route, R.string.filter_library),
  LISTEN_TOGETHER("listen_together", Screens.ListenTogether.route, R.string.together),
  SEARCH("search", Screens.Search.route, R.string.search);

  companion object {
    fun fromScreen(screen: Screens): EchoTweaksTab? =
      entries.firstOrNull { it.screenRoute == screen.route }
  }
}

/** Gestures that can be assigned to a tab. Single tap is never changed. */
enum class EchoTweaksGesture(val storageKey: String, val titleRes: Int) {
  DOUBLE_TAP("double_tap", R.string.echo_tweaks_gesture_double_tap),
  TRIPLE_TAP("triple_tap", R.string.echo_tweaks_gesture_triple_tap),
  LONG_PRESS("long_press", R.string.echo_tweaks_gesture_long_press),
}

/** Actions that a gesture can run. */
enum class EchoTweaksAction(val storageKey: String, val titleRes: Int) {
  DEFAULT("default", R.string.echo_tweaks_action_default),
  OFF("off", R.string.echo_tweaks_action_off),
  OPEN_HOME("open_home", R.string.echo_tweaks_action_open_home),
  OPEN_LIBRARY("open_library", R.string.echo_tweaks_action_open_library),
  OPEN_SEARCH("open_search", R.string.echo_tweaks_action_open_search),
  OPEN_PODCAST("open_podcast", R.string.echo_tweaks_action_open_podcast),
  SCROLL_TO_TOP("scroll_to_top", R.string.echo_tweaks_action_scroll_to_top),
  OPEN_PLAYER("open_player", R.string.echo_tweaks_action_open_player),
  PLAY_PAUSE("play_pause", R.string.echo_tweaks_action_play_pause),
  NEXT_TRACK("next_track", R.string.echo_tweaks_action_next_track),
  PREVIOUS_TRACK("previous_track", R.string.echo_tweaks_action_previous_track),
  SHUFFLE("shuffle", R.string.echo_tweaks_action_shuffle),
  EXPAND_BAR("expand_bar", R.string.echo_tweaks_action_expand_bar);

  companion object {
    fun fromStorage(value: String?): EchoTweaksAction =
      entries.firstOrNull { it.storageKey == value } ?: DEFAULT
  }
}

/** DataStore keys for Echo Tweaks. All keys start with "echo_tweaks". */
object EchoTweaksPrefs {
  val EnabledKey: Preferences.Key<Boolean> = booleanPreferencesKey("echo_tweaks_enabled")

  val FloatingBarHintDismissedKey: Preferences.Key<Boolean> =
    booleanPreferencesKey("echo_tweaks_floating_bar_hint_dismissed")

  fun actionKey(tab: EchoTweaksTab, gesture: EchoTweaksGesture): Preferences.Key<String> =
    stringPreferencesKey("echo_tweaks_${tab.storageKey}_${gesture.storageKey}")
}

/** Full Echo Tweaks configuration. The default instance changes nothing. */
@Immutable
data class EchoTweaksConfig(
  val enabled: Boolean = false,
  val actions: Map<EchoTweaksTab, Map<EchoTweaksGesture, EchoTweaksAction>> = emptyMap(),
) {
  fun actionFor(tab: EchoTweaksTab?, gesture: EchoTweaksGesture): EchoTweaksAction =
    if (!enabled || tab == null) EchoTweaksAction.DEFAULT
    else actions[tab]?.get(gesture) ?: EchoTweaksAction.DEFAULT

  fun actionFor(screen: Screens, gesture: EchoTweaksGesture): EchoTweaksAction =
    actionFor(EchoTweaksTab.fromScreen(screen), gesture)
}

@Composable
fun rememberEchoTweaksConfig(): EchoTweaksConfig {
  val (enabled) = rememberPreference(EchoTweaksPrefs.EnabledKey, defaultValue = false)
  val actions = mutableMapOf<EchoTweaksTab, Map<EchoTweaksGesture, EchoTweaksAction>>()
  EchoTweaksTab.entries.forEach { tab ->
    val perGesture = mutableMapOf<EchoTweaksGesture, EchoTweaksAction>()
    EchoTweaksGesture.entries.forEach { gesture ->
      val (stored) =
        rememberPreference(
          EchoTweaksPrefs.actionKey(tab, gesture),
          defaultValue = EchoTweaksAction.DEFAULT.storageKey,
        )
      perGesture[gesture] = EchoTweaksAction.fromStorage(stored)
    }
    actions[tab] = perGesture
  }
  return EchoTweaksConfig(enabled = enabled, actions = actions)
}
