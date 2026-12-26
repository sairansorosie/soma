package com.sairansorosie.form.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sairansorosie.soma.R
import com.sairansorosie.form.domain.model.ActivityType
import com.thelightphone.sdk.ui.LightThemeTokens

/** Local vector assets, tinted using the native LightOS content color. */
@Composable
fun ActivityIcon(
    activity: ActivityType,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    decorative: Boolean = false,
    muted: Boolean = false,
) {
    val drawable = when (activity) {
        ActivityType.RUNNING -> R.drawable.ic_activity_running
        ActivityType.WALKING -> R.drawable.ic_activity_walking
        ActivityType.HIKING -> R.drawable.ic_activity_hiking
        ActivityType.CYCLING -> R.drawable.ic_activity_cycling
        ActivityType.SWIMMING -> R.drawable.ic_activity_swimming
        ActivityType.STRENGTH -> R.drawable.ic_activity_strength
        ActivityType.PILATES -> R.drawable.ic_activity_pilates
        ActivityType.YOGA -> R.drawable.ic_activity_yoga
        ActivityType.MEDITATION -> R.drawable.ic_activity_meditation
        ActivityType.SKATING -> R.drawable.ic_activity_skating
        ActivityType.HIIT -> R.drawable.ic_activity_hiit
        ActivityType.OTHER -> R.drawable.ic_activity_other
    }
    Image(
        painter = painterResource(drawable),
        contentDescription = if (decorative) null else activity.label,
        modifier = modifier.size(size),
        colorFilter = ColorFilter.tint(if (muted) LightThemeTokens.colors.contentSecondary else LightThemeTokens.colors.content),
    )
}
