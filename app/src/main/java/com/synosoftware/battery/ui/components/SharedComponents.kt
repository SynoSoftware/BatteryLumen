package com.synosoftware.battery.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text as AppText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.synosoftware.battery.R
import com.synosoftware.battery.domain.EvidenceGrade
import com.synosoftware.battery.i18n.Localized
import com.synosoftware.battery.i18n.asString
import com.synosoftware.battery.i18n.evidenceText
import com.synosoftware.battery.ui.theme.caution

/** The card every screen groups its content in: a full-width surface with a padded column. */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    spacing: Dp = 12.dp,
    /** For a card that opens something. */
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = MaterialTheme.shapes.large
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(spacing),
            content = content,
        )
    }
}

@Composable
fun cardBorder(alpha: Float = 0.65f): BorderStroke {
    return BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = alpha))
}

@Composable
fun EvidenceBadge(
    grade: EvidenceGrade,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    Badge(
        text = evidenceText(grade).asString(),
        tone = evidenceTone(grade),
        compact = compact,
        modifier = modifier,
    )
}

/** A compact badge shows only the first letter of [text]. */
@Composable
private fun Badge(
    text: String,
    tone: BadgeTone,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = tone.container,
        contentColor = tone.content,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, tone.border),
        tonalElevation = 0.dp,
    ) {
        AppText(
            text = if (compact) text.take(1).uppercase() else text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = if (compact) 8.dp else 12.dp, vertical = 5.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun IconBadge(
    @DrawableRes resId: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = tint,
        border = cardBorder(alpha = 0.45f),
        tonalElevation = 0.dp,
    ) {
        LucideIcon(
            resId = resId,
            contentDescription = contentDescription,
            modifier = Modifier.padding(8.dp).size(18.dp),
        )
    }
}

/**
 * The neutral button of the app: one word after its icon. [description] says what the word leaves
 * out. A button that [destroys] data turns red while it is touched or has the focus.
 */
@Composable
fun AppButton(
    label: String,
    @DrawableRes iconRes: Int,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    destroys: Boolean = false,
) {
    val interactions = remember { MutableInteractionSource() }
    val isPressed by interactions.collectIsPressedAsState()
    val isHovered by interactions.collectIsHoveredAsState()
    val isFocused by interactions.collectIsFocusedAsState()
    val warns = destroys && (isPressed || isHovered || isFocused)
    val scheme = MaterialTheme.colorScheme
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.semantics { contentDescription = description },
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (warns) scheme.errorContainer else scheme.surfaceContainerHigh,
            contentColor = if (warns) scheme.onErrorContainer else scheme.onSurface,
        ),
        border = null,
        interactionSource = interactions,
        contentPadding = PaddingValues(start = 12.dp, end = 16.dp),
    ) {
        LucideIcon(resId = iconRes, contentDescription = null, modifier = Modifier.size(20.dp))
        AppText(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

/** One choice out of a few. */
@Composable
fun <Choice> ChoiceRow(
    choices: List<Choice>,
    selected: Choice,
    labelForChoice: @Composable (Choice) -> String,
    onSelected: (Choice) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        choices.forEach { choice ->
            CheckChip(text = labelForChoice(choice), selected = choice == selected, onClick = { onSelected(choice) })
        }
    }
}

/** A chip whose check marks it as selected, so the colour does not say it alone. */
@Composable
fun CheckChip(text: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { AppText(text = text, maxLines = 1) },
        leadingIcon = if (selected) {
            {
                LucideIcon(
                    resId = R.drawable.lucide_check,
                    contentDescription = null,
                    modifier = Modifier.size(FilterChipDefaults.IconSize),
                )
            }
        } else {
            null
        },
    )
}

/** A sheet from the bottom, in the language of the page that opens it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSheet(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val context = LocalContext.current
    ModalBottomSheet(onDismissRequest = onDismiss) { Localized(context, content) }
}

/** The name of a card or of a graph. */
@Composable
fun CardTitle(text: String, modifier: Modifier = Modifier) {
    AppText(text = text, style = MaterialTheme.typography.titleMedium, modifier = modifier)
}

/** A fact on one line: its name at the left, its value at the right, and a control for it when it has one. */
@Composable
fun FactRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    control: @Composable () -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AppText(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        AppText(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
        )
        control()
    }
}

enum class StatusTone {
    NEUTRAL,
    GOOD,
    CAUTION,
}

/** One line that says how something stands. Only the icon carries the colour. */
@Composable
fun StatusLine(
    text: String,
    tone: StatusTone,
    modifier: Modifier = Modifier,
    control: @Composable () -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            painter = painterResource(
                when (tone) {
                    StatusTone.NEUTRAL -> R.drawable.lucide_info
                    StatusTone.GOOD -> R.drawable.lucide_check
                    StatusTone.CAUTION -> R.drawable.lucide_triangle_alert
                },
            ),
            contentDescription = null,
            tint = when (tone) {
                StatusTone.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
                StatusTone.GOOD -> MaterialTheme.colorScheme.primary
                StatusTone.CAUTION -> MaterialTheme.colorScheme.caution
            },
            modifier = Modifier.size(20.dp),
        )
        AppText(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        control()
    }
}

private data class BadgeTone(
    val container: Color,
    val content: Color,
    val border: Color,
)

@Composable
private fun evidenceTone(grade: EvidenceGrade): BadgeTone {
    return when (grade) {
        EvidenceGrade.MEASURED -> BadgeTone(
            container = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
            content = MaterialTheme.colorScheme.primary,
            border = MaterialTheme.colorScheme.primary.copy(alpha = 0.38f),
        )
        EvidenceGrade.ESTIMATED -> BadgeTone(
            container = MaterialTheme.colorScheme.surfaceContainerLowest,
            content = MaterialTheme.colorScheme.primary,
            border = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
        )
        EvidenceGrade.INFERRED -> BadgeTone(
            container = MaterialTheme.colorScheme.surfaceContainerHigh,
            content = MaterialTheme.colorScheme.onSurfaceVariant,
            border = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.9f),
        )
        EvidenceGrade.EXPERIMENTAL -> BadgeTone(
            container = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.75f),
            content = MaterialTheme.colorScheme.onTertiaryContainer,
            border = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.95f),
        )
    }
}
