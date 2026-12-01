package gr.car_catalogue.ui.compare

import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import gr.car_catalogue.R
import gr.car_catalogue.ui.components.EmptyState

@Composable
fun CompareScreen() {
    EmptyState(
        icon = Icons.AutoMirrored.Outlined.CompareArrows,
        title = stringResource(R.string.compare_empty_title),
        body = stringResource(R.string.compare_empty_body),
        modifier = Modifier.statusBarsPadding(),
    )
}
