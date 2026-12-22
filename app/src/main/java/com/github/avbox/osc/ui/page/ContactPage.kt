package com.github.avbox.osc.ui.page

import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.github.avbox.osc.ui.components.SettingsGroup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import org.json.JSONObject

@Composable
internal fun ContactPage() {
    val ctx = LocalContext.current
    val data = remember { JSONObject(ctx.assets.open("contact/contact.json").bufferedReader().use { it.readText() }) }
    val items = data.getJSONArray("items")
    var selected by rememberSaveable { mutableIntStateOf(-1) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth >= 620.dp) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                repeat(items.length()) { i ->
                    Box(Modifier.weight(1f)) { ContactCard(items.getJSONObject(i)) { selected = i } }
                }
            }
        } else Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            repeat(items.length()) { i -> ContactCard(items.getJSONObject(i)) { selected = i } }
        }
    }
    val tips = data.getJSONArray("tips")
    repeat(tips.length()) { Text(tips.getString(it), style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant) }
    if (selected in 0 until items.length()) {
        val item = items.getJSONObject(selected)
        val image = item.getString("image")
        val scope = rememberCoroutineScope()
        val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/jpeg")) { uri ->
            if (uri != null) scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        ctx.assets.open("contact/$image").use { input ->
                            requireNotNull(ctx.contentResolver.openOutputStream(uri)).use { input.copyTo(it) }
                        }
                    }.isSuccess
                }
                Toast.makeText(ctx, if (ok) "二维码已保存" else "保存失败，请重试", Toast.LENGTH_SHORT).show()
            }
        }
        AlertDialog(onDismissRequest = { selected = -1 },
            title = { Text(item.getString("title")) },
            text = { BoxWithConstraints(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center) {
                ContactPicture(item, "crop", Modifier.size(minOf(maxWidth, maxHeight)))
            } },
            confirmButton = { TextButton(onClick = {
                try { save.launch(image) } catch (_: android.content.ActivityNotFoundException) {
                    Toast.makeText(ctx,"未找到文件保存工具",Toast.LENGTH_SHORT).show()
                }
            }) { Text("保存二维码") } },
            dismissButton = { TextButton(onClick = { selected = -1 }) { Text("关闭") } })
    }
}

@Composable
private fun ContactCard(item: JSONObject, show: () -> Unit) {
    val ctx = LocalContext.current
    val number = item.getString("number")
    val label = item.getString("label")
    SettingsGroup(null) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ContactPicture(item,"mark",Modifier.size(34.dp))
                Text(item.getString("title")+" · "+item.getString("name"),Modifier.padding(start=12.dp),style=MaterialTheme.typography.titleMedium)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("$label  $number",Modifier.weight(1f,fill=false),style=MaterialTheme.typography.bodyLarge)
                IconButton(onClick = {
                    ctx.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(label,number))
                    Toast.makeText(ctx,"已复制$label",Toast.LENGTH_SHORT).show()
                }) {
                    Icon(androidx.compose.ui.res.painterResource(com.github.avbox.osc.R.drawable.ic_contact_copy),"复制$label",Modifier.size(19.dp))
                }
            }
            Text(item.getString("note"),style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick=show,modifier=Modifier.align(Alignment.End)) { Text("查看二维码") }
        }
    }
}

@Composable
private fun ContactPicture(item: JSONObject, key: String, modifier: Modifier) {
    val assets = LocalContext.current.assets
    val picture by produceState<ImageBitmap?>(null,item,key) {
        value = withContext(Dispatchers.IO) {
            val r = item.getJSONArray(key)
            val x = r.getInt(0)
            val y = r.getInt(1)
            val side = r.getInt(2)
            assets.open("contact/"+item.getString("image")).use { input ->
                val decoder = BitmapRegionDecoder.newInstance(input,false) ?: return@use null
                try { decoder.decodeRegion(Rect(x,y,x+side,y+side), BitmapFactory.Options())?.asImageBitmap() }
                finally { decoder.recycle() }
            }
        }
    }
    Box(modifier.background(Color.White,RoundedCornerShape(6.dp)),contentAlignment=Alignment.Center) {
        picture?.let { Image(it,item.getString("title"),Modifier.fillMaxSize()) }
    }
}

