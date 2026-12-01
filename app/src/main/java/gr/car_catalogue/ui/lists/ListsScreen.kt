package gr.car_catalogue.ui.lists

import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import gr.car_catalogue.R
import gr.car_catalogue.ui.components.EmptyState

@Composable
fun ListsScreen() {
    EmptyState(
        icon = Icons.Outlined.FavoriteBorder,
        title = stringResource(R.string.lists_empty_title),
        body = stringResource(R.string.lists_empty_body),
        modifier = Modifier.statusBarsPadding(),
    )
}
