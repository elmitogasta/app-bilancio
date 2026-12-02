package it.marco.bilancio.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import it.marco.bilancio.data.Category

@Composable
fun CategoriesScreen(model: AppModel, onBack: () -> Unit) {
    val v = model.version
    val categories = remember(v) { model.db.categories() }
    var editing by remember { mutableStateOf<Category?>(null) }
    var toDelete by remember { mutableStateOf<Category?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { AppBar("Categorie", onBack = onBack) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editing = Category(0L, "", false, 0, "generic") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) { Icon(Icons.Filled.Add, contentDescription = "Nuova categoria") }
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Text(
                    "Le categorie \"spesa fissa\" riducono il budget e il disponibile giornaliero, " +
                        "ma non fanno diventare arancione o rosso il neon del giorno.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            items(categories, key = { it.id }) { c ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { editing = c },
                    colors = glassColors(),
                    border = GlassBorder
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CategoryIcon(CategoryStyles.of(c.icon))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(c.name, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                if (c.fixed) "Spesa fissa" else "Spesa variabile",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { editing = c }) { Icon(Icons.Filled.Edit, contentDescription = "Modifica") }
                        IconButton(onClick = {
                            val n = model.db.expenseCount(c.id)
                            if (n > 0) {
                                message = "In \"${c.name}\" ci sono $n spese registrate, quindi non posso eliminarla. " +
                                    "Puoi rinominarla oppure spostare prima le spese in un'altra categoria."
                            } else {
                                toDelete = c
                            }
                        }) { Icon(Icons.Filled.Delete, contentDescription = "Elimina") }
                    }
                }
            }
        }
    }

    editing?.let { c ->
        CategoryDialog(
            initial = c,
            onDismiss = { editing = null },
            onSave = { name, fixed, icon ->
                if (c.id == 0L) model.db.addCategory(name, fixed, icon) else model.db.updateCategory(c.id, name, fixed, icon)
                model.changed()
                editing = null
            }
        )
    }

    toDelete?.let { c ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Eliminare \"${c.name}\"?") },
            text = { Text("La categoria non ha spese registrate.") },
            confirmButton = {
                TextButton(onClick = {
                    model.db.deleteCategory(c.id)
                    model.changed()
                    toDelete = null
                }) { Text("Elimina") }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Annulla") } }
        )
    }

    message?.let { m ->
        AlertDialog(
            onDismissRequest = { message = null },
            text = { Text(m) },
            confirmButton = { TextButton(onClick = { message = null }) { Text("OK") } }
        )
    }
}

@Composable
private fun CategoryDialog(initial: Category, onDismiss: () -> Unit, onSave: (String, Boolean, String) -> Unit) {
    var name by remember { mutableStateOf(initial.name) }
    var fixed by remember { mutableStateOf(initial.fixed) }
    var icon by remember { mutableStateOf(CategoryStyles.of(initial.icon).key) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id == 0L) "Nuova categoria" else "Modifica categoria") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { fixed = !fixed }.padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = fixed, onCheckedChange = { fixed = it })
                    Text("Spesa fissa (esclusa dal neon)")
                }
                Text(
                    "Icona",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp, bottom = 6.dp)
                )
                CategoryStyles.ALL.chunked(6).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        row.forEach { st ->
                            val selected = st.key == icon
                            CategoryIcon(
                                st,
                                size = 36.dp,
                                modifier = Modifier
                                    .border(
                                        width = if (selected) 2.dp else 0.dp,
                                        color = if (selected) st.color else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .clip(CircleShape)
                                    .clickable { icon = st.key }
                            )
                        }
                        repeat(6 - row.size) { Spacer(Modifier.size(36.dp)) }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name.trim(), fixed, icon) }, enabled = name.isNotBlank()) { Text("Salva") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } }
    )
}
