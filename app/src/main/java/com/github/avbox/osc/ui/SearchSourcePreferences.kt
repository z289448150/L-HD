package com.github.avbox.osc.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.github.avbox.osc.R
import com.github.avbox.osc.api.SearchSourcesState
import com.github.avbox.osc.ui.components.CardPickerSheet

@Composable
internal fun SearchSourcePreferences(state: SearchSourcesState.Ui, dismiss: () -> Unit, apply: (Set<String>) -> Unit) {
    var picked by remember(state) { mutableStateOf(state.pickedKeys) }
    var filter by remember { mutableStateOf("") }
    val sources = remember(state) { state.sources.distinctBy { it.key } }
    val matches = remember(sources, filter) {
        sources.filter { it.name.orEmpty().contains(filter.trim(), true) || it.key.orEmpty().contains(filter.trim(), true) }
    }
    val keys = remember(matches) { matches.map { it.key.orEmpty() }.toSet() }
    CardPickerSheet(stringResource(R.string.search_sources_menu), dismiss, R.string.common_cancel) {
        Column(Modifier.fillMaxWidth().weight(1f).imePadding().padding(horizontal = 16.dp)) {
            OutlinedTextField(filter, { filter = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.search_sources_filter)) })
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { picked = picked + keys }, enabled = keys.isNotEmpty()) {
                    Text(stringResource(if (filter.isBlank()) R.string.common_select_all else R.string.search_sources_all))
                }
                if (filter.isNotBlank()) TextButton(onClick = { picked = picked - keys }, enabled = keys.isNotEmpty()) {
                    Text(stringResource(R.string.search_sources_clear))
                }
            }
            LazyColumn(Modifier.weight(1f)) {
                if (matches.isEmpty()) item { Text(stringResource(R.string.search_sites_empty)) }
                items(matches, key = { it.key.orEmpty() }) { source ->
                    val key = source.key.orEmpty()
                    Row(Modifier.fillMaxWidth().toggleable(key in picked, role = Role.Checkbox) {
                        picked = if (it) picked + key else picked - key
                    }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(source.name.orEmpty().ifBlank { key }, Modifier.weight(1f))
                        Checkbox(key in picked, onCheckedChange = null)
                    }
                }
            }
            Text(stringResource(if (picked.isEmpty()) R.string.search_sites_none_hint else R.string.search_sources_tip),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = { apply(picked) }, enabled = sources.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                Text(stringResource(R.string.search_sources_apply, picked.size, sources.size))
            }
        }
    }
}
