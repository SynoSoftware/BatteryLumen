package com.synosoftware.battery.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text as AppText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.synosoftware.battery.R
import com.synosoftware.battery.ui.theme.caution

/** The answer a screen opens with. A state the person should act on carries the warning icon. */
@Composable
fun AnswerTitle(text: String, warns: Boolean, style: TextStyle) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (warns) {
            Icon(
                painter = painterResource(R.drawable.lucide_triangle_alert),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.caution,
                modifier = Modifier.size(30.dp),
            )
        }
        AppText(text = text, style = style, modifier = Modifier.semantics { heading() })
    }
}

@Composable
fun ActionLine(text: String) {
    AppText(text = text, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
}

@Composable
fun QuietLine(text: String) {
    AppText(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** The big battery at the left, and what belongs to its levels at the right. */
@Composable
fun BatteryHero(battery: @Composable () -> Unit, beside: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 12.dp).heightIn(min = BATTERY_HEIGHT)) {
        battery()
        Box(Modifier.matchParentSize().padding(start = 172.dp), content = beside)
    }
}

/** A name and its value beside the battery, [top] below its upper edge. */
@Composable
fun HeroTag(
    name: String,
    value: String?,
    top: Dp,
    @DrawableRes iconRes: Int? = null,
    iconTint: Color = MaterialTheme.colorScheme.onSurface,
    control: (@Composable () -> Unit)? = null,
) {
    Column(Modifier.offset(y = top)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (iconRes != null) {
                Icon(painterResource(iconRes), contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
            }
            AppText(text = name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        }
        if (value != null) QuietLine(value)
        if (control != null) Box(Modifier.padding(top = 4.dp)) { control() }
    }
}
