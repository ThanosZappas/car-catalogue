package gr.car_catalogue.ui.lists

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import gr.car_catalogue.R
import gr.car_catalogue.data.catalogue.VariantRow
import gr.car_catalogue.data.user.SavedCar
import gr.car_catalogue.ui.LocalAppContainer
import gr.car_catalogue.ui.components.EmptyState
import gr.car_catalogue.ui.components.VariantCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Id used for the built-in Favourites list. */
const val FAVOURITES_ID = -1L

@Composable
fun ListsScreen(onOpenList: (Long) -> Unit) {
    val container = LocalAppContainer.current
    val user = container.user
    val favourites by remember { user.favourites() }.collectAsStateWithLifecycle(emptyList())
    val lists by remember { user.lists() }.collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var menu by remember { mutableStateOf(false) }
    var naming by remember { mutableStateOf(false) }
    val exported = stringResource(R.string.export_done)
    val failed = stringResource(R.string.import_failed)
    val importedFmt = stringResource(R.string.import_done)

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val ok = runCatching {
                val text = user.exportJson()
                withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri)!!.use { it.write(text.toByteArray()) } }
            }.isSuccess
            snackbar.showSnackbar(if (ok) exported else failed)
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val result = runCatching {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
                }
                user.importJson(text)
            }
            snackbar.showSnackbar(
                result.fold({ String.format(importedFmt, it.favouritesAdded, it.listsCreated, it.carsAdded) }, { failed }),
            )
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { naming = true },
                icon = { Icon(Icons.Outlined.Add, null) },
                text = { Text(stringResource(R.string.new_list)) },
            )
        },
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0),
    ) { inner ->
        LazyColumn(
            Modifier.fillMaxSize().padding(inner),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Row(Modifier.statusBarsPadding().padding(start = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.nav_lists), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.more_options)) }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text(stringResource(R.string.export_lists)) }, onClick = {
                                menu = false
                                exportLauncher.launch("car-catalogue-lists.json")
                            })
                            DropdownMenuItem(text = { Text(stringResource(R.string.import_lists)) }, onClick = {
                                menu = false
                                importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                            })
                        }
                    }
                }
            }
            item {
                ListRow(
                    icon = { Icon(Icons.Outlined.FavoriteBorder, null, tint = MaterialTheme.colorScheme.onPrimaryContainer) },
                    accent = true,
                    title = stringResource(R.string.favourites),
                    subtitle = pluralStringResource(R.plurals.cars, favourites.size, favourites.size),
                    onClick = { onOpenList(FAVOURITES_ID) },
                )
            }
            items(lists, key = { it.id }) { l ->
                ListRow(
                    icon = { Icon(Icons.AutoMirrored.Outlined.List, null) },
                    title = l.name,
                    subtitle = pluralStringResource(R.plurals.cars, l.itemCount, l.itemCount),
                    onClick = { onOpenList(l.id) },
                )
            }
            if (lists.isEmpty() && favourites.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.lists_empty_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(8.dp),
                    )
                }
            }
        }
    }
    if (naming) {
        NameDialog(
            title = stringResource(R.string.new_list),
            initial = "",
            onDismiss = { naming = false },
            onConfirm = { name -> naming = false; scope.launch { onOpenList(user.createList(name)) } },
        )
    }
}

@Composable
private fun ListRow(icon: @Composable () -> Unit, title: String, subtitle: String, onClick: () -> Unit, accent: Boolean = false) {
    val cs = MaterialTheme.colorScheme
    Surface(
        color = cs.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable(role = Role.Button, onClick = onClick),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(color = if (accent) cs.primaryContainer else cs.surfaceContainerHighest, shape = RoundedCornerShape(12.dp)) {
                Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) { icon() }
            }
            Spacer(Modifier.size(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun NameDialog(title: String, initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(60) },
                label = { Text(stringResource(R.string.new_list_name)) },
                singleLine = true,
            )
        },
        confirmButton = { TextButton(onClick = { onConfirm(name.trim()) }, enabled = name.isNotBlank()) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** One list (or Favourites): its cars, with remove, rename and delete. */
@Composable
fun ListDetailScreen(listId: Long, onBack: () -> Unit, onOpenCar: (String) -> Unit) {
    val container = LocalAppContainer.current
    val user = container.user
    val isFav = listId == FAVOURITES_ID
    val favourites by remember { user.favourites() }.collectAsStateWithLifecycle(emptyList())
    val items by remember(listId) { user.items(listId) }.collectAsStateWithLifecycle(emptyList())
    val list by remember(listId) { user.list(listId) }.collectAsStateWithLifecycle(null)
    val saved: List<SavedCar> = if (isFav) favourites.map { SavedCar(it.variantId, it.label) } else items.map { SavedCar(it.variantId, it.label) }
    val rows by produceState(emptyMap<String, VariantRow>(), saved) { value = container.catalogue.rows(saved.map { it.variantId }) }
    val scope = rememberCoroutineScope()
    var menu by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val title = if (isFav) stringResource(R.string.favourites) else list?.name ?: ""

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(Modifier.statusBarsPadding(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.action_back)) }
                Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                if (!isFav) {
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.more_options)) }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.rename_list)) },
                                leadingIcon = { Icon(Icons.Outlined.Edit, null) },
                                onClick = { menu = false; renaming = true },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.delete_list)) },
                                leadingIcon = { Icon(Icons.Outlined.Delete, null) },
                                onClick = { menu = false; confirmDelete = true },
                            )
                        }
                    }
                }
            }
        }
        if (saved.isEmpty()) {
            item {
                EmptyState(
                    Icons.Outlined.DirectionsCar,
                    stringResource(R.string.list_empty_title),
                    stringResource(R.string.list_empty_body),
                    modifier = Modifier.padding(top = 48.dp),
                )
            }
        }
        items(saved, key = { it.variantId }) { car ->
            val remove = stringResource(R.string.remove_from_list, car.label)
            Row(verticalAlignment = Alignment.CenterVertically) {
                val row = rows[car.variantId]
                Box(Modifier.weight(1f)) {
                    if (row != null) VariantCard(row, onClick = { onOpenCar(car.variantId) })
                    else MissingCar(car.label)
                }
                IconButton(onClick = {
                    scope.launch {
                        if (isFav) user.setFavourite(car, false) else user.removeFromList(listId, car.variantId)
                    }
                }) { Icon(Icons.Outlined.Close, remove) }
            }
        }
    }
    if (renaming) {
        NameDialog(stringResource(R.string.rename_list), list?.name ?: "", onDismiss = { renaming = false }) { name ->
            renaming = false
            scope.launch { user.renameList(listId, name) }
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_list_title, list?.name ?: "")) },
            text = { Text(stringResource(R.string.delete_list_body)) },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; scope.launch { user.deleteList(listId); onBack() } }) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun MissingCar(label: String) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.car_missing_from_catalogue), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
