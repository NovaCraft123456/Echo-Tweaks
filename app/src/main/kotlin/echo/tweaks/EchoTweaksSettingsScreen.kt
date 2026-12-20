/*
 * Echo Tweaks - a modified build of Echo Music.
 * Copyright (C) 2026 Echo Tweaks contributors.
 * Licensed under the GNU General Public License v3.0. See the LICENSE file.
 */
package echo.tweaks

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.UseFloatingNavBarKey
import echo.music.iad1tya.ui.component.IconButton
import echo.music.iad1tya.ui.component.Material3SettingsGroup
import echo.music.iad1tya.ui.component.Material3SettingsItem
import echo.music.iad1tya.ui.utils.backToMain
import echo.music.iad1tya.utils.rememberPreference

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EchoTweaksSettingsScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
) {
  val scrollState = rememberScrollState()
  val (enabled, onEnabledChange) = rememberPreference(EchoTweaksPrefs.EnabledKey, defaultValue = false)
  val (useFloatingNavBar) = rememberPreference(UseFloatingNavBarKey, defaultValue = false)

  Column(
    Modifier.windowInsetsPadding(LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal))
      .verticalScroll(scrollState)
      .padding(horizontal = 16.dp),
  ) {
    Spacer(
      Modifier.windowInsetsPadding(LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Top)),
    )
    Spacer(modifier = Modifier.height(16.dp))

    Material3SettingsGroup(
      scrollState = scrollState,
      title = stringResource(R.string.echo_tweaks_title),
      items =
        listOf(
          Material3SettingsItem(
            icon = painterResource(R.drawable.tune),
            title = { Text(stringResource(R.string.echo_tweaks_enable)) },
            description = { Text(stringResource(R.string.echo_tweaks_enable_desc)) },
            trailingContent = {
              EchoTweaksSwitch(checked = enabled, onCheckedChange = onEnabledChange)
            },
            onClick = { onEnabledChange(!enabled) },
          ),
        ),
    )

    if (!useFloatingNavBar) {
      Spacer(modifier = Modifier.height(12.dp))
      Material3SettingsGroup(
        scrollState = scrollState,
        items =
          listOf(
            Material3SettingsItem(
              icon = painterResource(R.drawable.nav_bar),
              title = { Text(stringResource(R.string.echo_tweaks_floating_bar_required)) },
              enabled = false,
            ),
          ),
      )
    }

    EchoTweaksTab.entries.forEach { tab ->
      Spacer(modifier = Modifier.height(16.dp))
      Material3SettingsGroup(
        scrollState = scrollState,
        title = stringResource(tab.titleRes),
        items =
          EchoTweaksGesture.entries.map { gesture ->
            EchoTweaksGestureRow(tab = tab, gesture = gesture, enabled = enabled)
          },
      )
    }

    Spacer(modifier = Modifier.height(12.dp))
    Text(
      text = stringResource(R.string.echo_tweaks_single_tap_hint),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(horizontal = 8.dp),
    )

    Spacer(modifier = Modifier.height(24.dp))
    Spacer(
      Modifier.windowInsetsPadding(
        LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom),
      ),
    )
  }

  TopAppBar(
    title = { Text(stringResource(R.string.echo_tweaks_title)) },
    navigationIcon = {
      IconButton(onClick = navController::navigateUp, onLongClick = navController::backToMain) {
        Icon(
          painterResource(R.drawable.arrow_back),
          contentDescription = stringResource(R.string.back_button_desc),
        )
      }
    },
    scrollBehavior = scrollBehavior,
  )
}

@Composable
private fun EchoTweaksGestureRow(
  tab: EchoTweaksTab,
  gesture: EchoTweaksGesture,
  enabled: Boolean,
): Material3SettingsItem {
  val key = remember(tab, gesture) { EchoTweaksPrefs.actionKey(tab, gesture) }
  val (stored, onStoredChange) =
    rememberPreference(key, defaultValue = EchoTweaksAction.DEFAULT.storageKey)
  val current = EchoTweaksAction.fromStorage(stored)
  var expanded by remember { mutableStateOf(false) }

  return Material3SettingsItem(
    icon = painterResource(R.drawable.swipe),
    title = { Text(stringResource(gesture.titleRes)) },
    enabled = enabled,
    trailingContent = {
      Box(contentAlignment = Alignment.CenterEnd) {
        TextButton(onClick = { expanded = true }, enabled = enabled) {
          Text(stringResource(current.titleRes))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
          EchoTweaksAction.entries.forEach { action ->
            DropdownMenuItem(
              text = { Text(stringResource(action.titleRes)) },
              onClick = {
                onStoredChange(action.storageKey)
                expanded = false
              },
            )
          }
        }
      }
    },
    onClick = { if (enabled) expanded = true },
  )
}

@Composable
private fun EchoTweaksSwitch(
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Switch(
    checked = checked,
    onCheckedChange = onCheckedChange,
    thumbContent = {
      Icon(
        painter = painterResource(id = if (checked) R.drawable.check else R.drawable.close),
        contentDescription = null,
        modifier = Modifier.size(SwitchDefaults.IconSize),
      )
    },
  )
}
