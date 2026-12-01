package gr.car_catalogue.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import gr.car_catalogue.R
import gr.car_catalogue.data.catalogue.VariantRow

/** Small rounded label used for specs in lists ("1798 cc", "Hybrid"). */
@Composable
fun SpecChip(text: String, modifier: Modifier = Modifier, emphasised: Boolean = false) {
    val cs = MaterialTheme.colorScheme
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = if (emphasised) cs.onPrimaryContainer else cs.onSurfaceVariant,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (emphasised) cs.primaryContainer else cs.surfaceContainerHighest)
            .padding(horizontal = 7.dp, vertical = 3.dp),
        maxLines = 1,
    )
}

/** Photo stand-in: a car outline on a soft gradient (photos arrive in a later milestone). */
@Composable
fun CarPlaceholder(modifier: Modifier = Modifier, iconSize: Dp = 48.dp) {
    val cs = MaterialTheme.colorScheme
    val cd = stringResource(R.string.placeholder_photo_cd)
    Box(
        modifier
            .background(Brush.linearGradient(listOf(cs.surfaceContainerHigh, cs.surfaceContainerLow)))
            .semantics { contentDescription = cd },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Outlined.DirectionsCar, null, tint = cs.outline, modifier = Modifier.size(iconSize))
    }
}

/** One variant in a result list. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VariantCard(row: VariantRow, onClick: () -> Unit, modifier: Modifier = Modifier, showBrand: Boolean = true) {
    val cs = MaterialTheme.colorScheme
    Surface(
        color = cs.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClick = onClick),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            CarPlaceholder(Modifier.size(width = 76.dp, height = 56.dp).clip(RoundedCornerShape(10.dp)), iconSize = 30.dp)
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                if (showBrand) {
                    Text(
                        row.brandName.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.primary,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    row.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(yearsText(row.yearFrom, row.yearTo), bodyLabel(row.bodyType)).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (row.engineCc > 0) SpecChip("${Fmt.int(row.engineCc)} ${stringResource(R.string.unit_cc)}")
                    row.powerHp?.let { SpecChip("$it ${stringResource(R.string.unit_hp)}") }
                    fuelLabel(row.fuel)?.let { SpecChip(it) }
                    transmissionLabel(row.transmission)?.let { SpecChip(it) }
                    drivetrainLabel(row.drivetrain)?.let { SpecChip(it) }
                }
            }
        }
    }
}

/** Shimmer-free skeleton row shown while a page loads. */
@Composable
fun VariantCardSkeleton(modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Surface(color = cs.surfaceContainer, shape = RoundedCornerShape(16.dp), modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(width = 76.dp, height = 56.dp).clip(RoundedCornerShape(10.dp)).background(cs.surfaceContainerHigh))
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.fillMaxWidth(0.3f).height(10.dp).clip(RoundedCornerShape(4.dp)).background(cs.surfaceContainerHigh))
                Box(Modifier.fillMaxWidth(0.7f).height(16.dp).clip(RoundedCornerShape(4.dp)).background(cs.surfaceContainerHigh))
                Box(Modifier.fillMaxWidth(0.5f).height(12.dp).clip(RoundedCornerShape(4.dp)).background(cs.surfaceContainerHigh))
            }
        }
    }
}

@Composable
fun CenteredMessage(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
