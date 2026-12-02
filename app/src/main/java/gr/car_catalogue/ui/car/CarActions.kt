package gr.car_catalogue.ui.car

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import gr.car_catalogue.R
import gr.car_catalogue.data.catalogue.CarDetail
import gr.car_catalogue.data.user.SavedCar
import gr.car_catalogue.domain.links.CarGr
import gr.car_catalogue.ui.theme.LocalExtraColors
import gr.car_catalogue.ui.LocalAppContainer
import kotlinx.coroutines.launch

/** Name stored with a saved car, readable even if the catalogue id disappears in an update. */
fun CarDetail.savedCar(): SavedCar {
    val v = variant
    val years = if (v.yearFrom == v.yearTo) "${v.yearFrom}" else "${v.yearFrom}–${v.yearTo}"
    return SavedCar(v.id, "${brand.name} ${v.name} ($years)")
}

/**
 * Bottom bar of the car page: favourite, add to list, compare, and "Find used" on car.gr.
 */
@Composable
fun CarActions(d: CarDetail, onOpenCompare: () -> Unit) {
    val user = LocalAppContainer.current.user
    val car = remember(d.variant.id) { d.savedCar() }
    val isFav by remember(car.variantId) { user.isFavourite(car.variantId) }.collectAsStateWithLifecycle(false)
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var showLists by remember { mutableStateOf(false) }
    val added = stringResource(R.string.compare_added)
    val open = stringResource(R.string.compare_open)
    val favCd = stringResource(if (isFav) R.string.fav_remove else R.string.fav_add)
    val noBrowser = stringResource(R.string.no_browser)

    Box {
        SnackbarHost(snackbar, Modifier.align(Alignment.TopCenter).padding(bottom = 8.dp))
    }
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 2.dp) {
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconToggleButton(checked = isFav, onCheckedChange = { scope.launch { user.setFavourite(car, it) } }) {
                Icon(
                    if (isFav) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = favCd,
                    tint = if (isFav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FilledTonalIconButton(onClick = { showLists = true }) {
                Icon(Icons.AutoMirrored.Outlined.PlaylistAdd, stringResource(R.string.add_to_list))
            }
            FilledTonalIconButton(onClick = {
                scope.launch {
                    user.addToCompare(car)
                    if (snackbar.showSnackbar(added, actionLabel = open) == SnackbarResult.ActionPerformed) onOpenCompare()
                }
            }) {
                Icon(Icons.AutoMirrored.Outlined.CompareArrows, stringResource(R.string.add_to_compare))
            }
            Spacer(Modifier.weight(1f))
            FindUsedButton(d, onNoBrowser = { scope.launch { snackbar.showSnackbar(noBrowser) } })
        }
    }
    if (showLists) AddToListSheet(car, onDismiss = { showLists = false })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddToListSheet(car: SavedCar, onDismiss: () -> Unit) {
    val user = LocalAppContainer.current.user
    val lists by remember { user.lists() }.collectAsStateWithLifecycle(emptyList())
    val member by remember(car.variantId) { user.listsContaining(car.variantId) }.collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    var newName by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        // imePadding keeps the name field and its button above the keyboard.
        Column(Modifier.imePadding().padding(bottom = 16.dp)) {
            Text(stringResource(R.string.add_to_list), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 20.dp))
            Spacer(Modifier.height(8.dp))
            lists.forEach { l ->
                val checked = l.id in member
                ListItem(
                    headlineContent = { Text(l.name) },
                    leadingContent = { Checkbox(checked = checked, onCheckedChange = null) },
                    modifier = Modifier.toggleable(checked, role = Role.Checkbox) { on ->
                        scope.launch { if (on) user.addToList(l.id, car) else user.removeFromList(l.id, car.variantId) }
                    },
                )
            }
            if (lists.isNotEmpty()) HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                val create = {
                    val name = newName.trim()
                    if (name.isNotEmpty()) scope.launch { val id = user.createList(name); user.addToList(id, car); newName = "" }
                }
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it.take(60) },
                    label = { Text(stringResource(R.string.new_list_name)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { create() }),
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = { create() },
                    enabled = newName.isNotBlank(),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.create_and_add)) }
            }
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

/** Opens car.gr's used-car search for this brand and model in the browser. */
@Composable
private fun FindUsedButton(d: CarDetail, onNoBrowser: () -> Unit) {
    val context = LocalContext.current
    val url = CarGr.searchUrl(d.brand.carGrSlug, d.model.carGrName ?: d.model.name, d.brand.carGrModelPages)
    Button(
        onClick = {
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE))
            } catch (_: ActivityNotFoundException) {
                onNoBrowser()
            }
        },
        modifier = Modifier.heightIn(min = 48.dp),
        colors = ButtonDefaults.buttonColors(containerColor = LocalExtraColors.current.cta, contentColor = LocalExtraColors.current.onCta),
    ) {
        Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, Modifier.size(18.dp))
        Spacer(Modifier.size(8.dp))
        Text(stringResource(R.string.find_used))
    }
}
