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
      entries.firstOrNull { it.storageRoute == null && false } ?: entries.firstOrNull { it.screenRoute == screen.route }
  }
}
