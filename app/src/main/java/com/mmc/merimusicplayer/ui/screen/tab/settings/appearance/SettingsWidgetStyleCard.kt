package com.mmc.merimusicplayer.ui.screen.tab.settings.appearance

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.mmc.merimusicplayer.common.R as CoreCommonR
import com.mmc.merimusicplayer.ui.screen.tab.settings.component.settingsItemClickable
import com.mmc.merimusicplayer.ui.screen.tab.settings.page.MiuixSettingsSectionCard
import com.mmc.merimusicplayer.ui.screen.tab.settings.page.MiuixSettingsSectionIntro
import com.mmc.merimusicplayer.widget.PlaybackWidgetPreferences
import com.mmc.merimusicplayer.widget.PlaybackWidgetStyle
import com.mmc.merimusicplayer.widget.PlaybackWidgetUpdater

/** 个性化设置里的「桌面小组件」卡片：三套外观 + 翻面说明 */
@Composable
internal fun SettingsWidgetStyleCard() {
    val context = LocalContext.current
    var style by remember { mutableStateOf(PlaybackWidgetPreferences.style(context)) }
    MiuixSettingsSectionCard {
        MiuixSettingsSectionIntro(
            title = stringResource(CoreCommonR.string.settings_widget_style_section),
            description = stringResource(CoreCommonR.string.settings_widget_style_section_desc),
        )
        PlaybackWidgetStyle.entries.forEach { option ->
            ListItem(
                modifier = Modifier
                    .fillMaxWidth()
                    .settingsItemClickable {
                        if (style != option) {
                            style = option
                            PlaybackWidgetPreferences.setStyle(context, option)
                            PlaybackWidgetUpdater.refreshForConfigurationChange(context)
                        }
                    },
                headlineContent = { Text(stringResource(option.titleRes())) },
                supportingContent = { Text(stringResource(option.descriptionRes())) },
                leadingContent = {
                    RadioButton(
                        selected = style == option,
                        onClick = null,
                    )
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )
        }
    }
}

private fun PlaybackWidgetStyle.titleRes(): Int = when (this) {
    PlaybackWidgetStyle.FROSTED -> CoreCommonR.string.settings_widget_style_frosted
    PlaybackWidgetStyle.LIGHT -> CoreCommonR.string.settings_widget_style_light
    PlaybackWidgetStyle.DARK -> CoreCommonR.string.settings_widget_style_dark
}

private fun PlaybackWidgetStyle.descriptionRes(): Int = when (this) {
    PlaybackWidgetStyle.FROSTED -> CoreCommonR.string.settings_widget_style_frosted_desc
    PlaybackWidgetStyle.LIGHT -> CoreCommonR.string.settings_widget_style_light_desc
    PlaybackWidgetStyle.DARK -> CoreCommonR.string.settings_widget_style_dark_desc
}
