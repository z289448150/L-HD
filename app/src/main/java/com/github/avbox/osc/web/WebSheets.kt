package com.github.avbox.osc.web

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.avbox.osc.R

// ---------------------------------------------------------------------------
// 站点库 Sheet
// ---------------------------------------------------------------------------

@Composable
internal fun WebSiteSheet(
    sites: List<WebSite>,
    selectedId: String?,
    onDismiss: () -> Unit,
    onSelect: (WebSite) -> Unit,
    onEdit: (WebSite) -> Unit,
    onDelete: (WebSite) -> Unit,
    onAdd: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(22.dp)
    val surface = webCardColor()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
    ) {
        // 与右上角「更多」菜单一致的卡片样式，锚定在站点胶囊下方展开
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = 78.dp, end = 40.dp, top = 72.dp)
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .shadow(20.dp, shape, clip = false, ambientColor = Color.Black.copy(alpha = .16f), spotColor = Color.Black.copy(alpha = .2f))
                .clip(shape)
                .background(surface)
                .border(1.dp, Color.White.copy(alpha = if (webIsLight()) .85f else .08f), shape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .padding(7.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 3.dp, top = 3.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.web_sites_title),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(6.dp))
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(scheme.onSurface.copy(alpha = 0.06f))
                        .padding(horizontal = 7.dp, vertical = 1.5.dp),
                ) {
                    Text(sites.size.toString(), fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = scheme.onSurfaceVariant)
                }
                Spacer(Modifier.weight(1f))
                Row(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(scheme.primaryContainer)
                        .clickable(onClick = onAdd)
                        .padding(horizontal = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = scheme.onPrimaryContainer, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.web_add_site), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = scheme.onPrimaryContainer)
                }
            }
            if (sites.isEmpty()) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 22.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        stringResource(R.string.web_sites_empty),
                        fontSize = 12.5.sp,
                        color = scheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items(sites, key = { it.id }) { site ->
                        WebSiteRow(
                            site = site,
                            selected = site.id == selectedId,
                            onClick = { onSelect(site) },
                            onEdit = { onEdit(site) },
                            onDelete = { onDelete(site) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WebSiteRow(
    site: WebSite,
    selected: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val rowShape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(if (selected) scheme.primary.copy(alpha = 0.10f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(start = 9.dp, end = 3.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WebSiteBadge(site, size = 32.dp, corner = 10.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = site.displayTitle,
                    fontSize = 13.5.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (site.isDefault) {
                    Spacer(Modifier.width(6.dp))
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(scheme.primary.copy(alpha = 0.12f))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    ) {
                        Text(stringResource(R.string.web_default), fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = scheme.primary)
                    }
                }
            }
            Spacer(Modifier.height(1.dp))
            Text(
                text = site.host,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(4.dp))
        if (selected) {
            Box(
                Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(scheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = scheme.onPrimary, modifier = Modifier.size(12.dp))
            }
            Spacer(Modifier.width(2.dp))
        }
        RowActionButton(
            icon = Icons.Rounded.Edit,
            contentDescription = stringResource(R.string.web_edit_site),
            tint = scheme.onSurfaceVariant,
            onClick = onEdit,
        )
        RowActionButton(
            icon = Icons.Rounded.DeleteOutline,
            contentDescription = stringResource(R.string.web_delete_site),
            tint = scheme.onSurfaceVariant,
            onClick = onDelete,
        )
    }
}

@Composable
private fun RowActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(17.dp))
    }
}

// ---------------------------------------------------------------------------
// 添加 / 编辑站点弹窗
// ---------------------------------------------------------------------------

@Composable
internal fun WebSiteEditDialog(
    initial: WebSite?,
    onDismiss: () -> Unit,
    onSave: (title: String, url: String, makeDefault: Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val editing = initial != null
    var title by remember(initial?.id) { mutableStateOf(initial?.title.orEmpty()) }
    var url by remember(initial?.id) { mutableStateOf(initial?.url.orEmpty()) }
    var makeDefault by remember(initial?.id) { mutableStateOf(initial?.isDefault ?: false) }
    var urlError by remember(initial?.id) { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().imePadding()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.36f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        )
        val cardShape = RoundedCornerShape(28.dp)
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 20.dp)
                .widthIn(max = 450.dp)
                .fillMaxWidth()
                .shadow(28.dp, cardShape, clip = false, ambientColor = Color.Black.copy(alpha = .20f), spotColor = Color.Black.copy(alpha = .24f))
                .clip(cardShape)
                .background(webCardColor())
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 18.dp),
        ) {
            Text(
                text = stringResource(if (editing) R.string.web_edit_site else R.string.web_add_site),
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurface,
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = stringResource(R.string.web_edit_subtitle),
                fontSize = 12.5.sp,
                color = scheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.web_site_name),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 3.dp, bottom = 7.dp),
            )
            WebTextField(
                value = title,
                onValueChange = { title = it.take(40) },
                placeholder = stringResource(R.string.web_site_name_hint),
                isError = false,
            )

            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.web_site_url),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 3.dp, bottom = 7.dp),
            )
            WebTextField(
                value = url,
                onValueChange = {
                    url = it.take(2048)
                    urlError = false
                },
                placeholder = stringResource(R.string.web_site_url_hint),
                isError = urlError,
                keyboardType = KeyboardType.Uri,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(if (urlError) R.string.web_url_error else R.string.web_url_hint),
                fontSize = 11.5.sp,
                color = if (urlError) Color(0xFFC54A44) else scheme.onSurfaceVariant.copy(alpha = 0.8f),
                modifier = Modifier.padding(start = 3.dp),
            )

            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (editing) {
                    val defaultLabel = if (makeDefault) stringResource(R.string.web_default_set) else stringResource(R.string.web_set_default)
                    Text(
                        text = defaultLabel,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (makeDefault) scheme.primary else scheme.onSurfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                if (!initial.isDefault) makeDefault = !makeDefault
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .height(44.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(stringResource(R.string.web_cancel), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = scheme.onSurfaceVariant)
                }
                Spacer(Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .height(42.dp)
                        .clip(RoundedCornerShape(21.dp))
                        .background(scheme.primary)
                        .clickable {
                            val normalized = normalizeWebUrl(url)
                            if (normalized == null) {
                                urlError = true
                            } else {
                                onSave(title, normalized, makeDefault)
                            }
                        }
                        .padding(horizontal = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(stringResource(R.string.web_save), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = scheme.onPrimary)
                }
            }
        }
    }
}

@Composable
private fun WebTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    isError: Boolean,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(16.dp)
    val borderColor = when {
        isError -> Color(0xFFE08B86)
        focused -> scheme.primary.copy(alpha = 0.6f)
        else -> Color.Transparent
    }
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = TextStyle(fontSize = 14.sp, color = scheme.onSurface),
        cursorBrush = SolidColor(scheme.primary),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        interactionSource = interaction,
        modifier = Modifier.fillMaxWidth(),
        decorationBox = { inner ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(shape)
                    .background(if (isError) Color(0xFFFFF5F4) else webFieldColor())
                    .border(1.5.dp, borderColor, shape)
                    .padding(horizontal = 15.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isEmpty()) {
                    Text(placeholder, fontSize = 14.sp, color = scheme.onSurfaceVariant.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                inner()
            }
        },
    )
}
