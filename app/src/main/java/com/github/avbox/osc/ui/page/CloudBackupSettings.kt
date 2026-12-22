package com.github.avbox.osc.ui.page

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.github.avbox.osc.data.*
import com.github.avbox.osc.ui.components.SettingsCard
import com.github.avbox.osc.ui.components.SettingsCardPosition
import com.github.avbox.osc.ui.components.SettingsGroup
import com.github.avbox.osc.ui.components.SettingsRow
import kotlinx.coroutines.*
import java.io.ByteArrayOutputStream
import java.util.UUID

@Composable
internal fun CloudBackupSettings(localBusy:Boolean,onPreview:(MobileBackup.Preview)->Unit){
    val scope=rememberCoroutineScope()
    var connected by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("检查配置中…") }
    var modal by remember { mutableStateOf("") }
    var files by remember { mutableStateOf(listOf<String>()) }
    var selected by remember { mutableStateOf("") }
    val enabled=!busy && !localBusy
    var details by remember { mutableStateOf("") }
    LaunchedEffect(connected,busy){
        if(connected && !busy)details=runCatching {
            BackupDav.run { journal().use {
                "待上传 ${it.pending} 条 · "+if(it.last==0L)"尚未交换" else "上次交换 "+java.text.DateFormat.getDateTimeInstance().format(java.util.Date(it.last))
            } }
        }.getOrDefault("同步状态不可用")
    }
    LaunchedEffect(Unit){
        connected=BackupDav.connected()
        status=if(connected)"已保存配置" else "未连接"
    }
    fun task(label:String,block:suspend ()->String){
        if(!enabled)return
        busy=true
        status=label
        modal=""
        scope.launch {
            try{status=block()}
            catch(e:CancellationException){throw e}
            catch(e:DavFailure){status=when(e.status){
                401,403->"认证失败或权限不足"
                404->"目录或备份不存在"
                else->"WebDAV 返回 HTTP ${e.status}"
            }}
            catch(_:java.io.IOException){status="网络、证书或文件读写失败"}
            catch(e:IllegalArgumentException){status=if(e.message=="请升级 L-HD 后再恢复") e.message.orEmpty() else "请检查 HTTPS 地址、目录或备份格式"}
            catch(_:Exception){status="操作未完成，请检查连接及文件完整性"}
            finally{busy=false}
        }
    }
    SettingsGroup(title="云端备份"){
        SettingsCard(SettingsCardPosition.FIRST){
            SettingsRow("WebDAV",subtitle=status,valueText=if(connected)"连接配置" else "配置",enabled=enabled,onClick={modal="config"})
        }
        if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if(connected) {
            SettingsCard(SettingsCardPosition.MIDDLE){
                SettingsRow("立即同步",subtitle=details,enabled=enabled,onClick={modal="sync"})
            }
            SettingsCard(SettingsCardPosition.MIDDLE){
                SettingsRow("立即云端备份",enabled=enabled,onClick={modal="upload"})
            }
            SettingsCard(SettingsCardPosition.LAST){
                SettingsRow("云端备份记录",subtitle="预览、合并恢复或删除",enabled=enabled,onClick={
                    task("读取目录…"){
                        files=BackupDav.run { list().filter { DavClient.filename.matches(it) }.sorted() }
                        modal="list"
                        "找到 ${files.size} 份备份"
                    }
                })
            }
        }
    }
    when(modal){
        "config"->{
            var url by remember { mutableStateOf("") }
            var user by remember { mutableStateOf("") }
            var pass by remember { mutableStateOf("") }
            var folder by remember { mutableStateOf("L-HD") }
            AlertDialog(onDismissRequest={modal=""},title={Text("配置 WebDAV")},text={
                Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    Text("填写服务根地址。测试会创建目录并读写、删除一个临时文件。")
                    OutlinedTextField(url,{url=it},label={Text("HTTPS 服务地址")},singleLine=true)
                    OutlinedTextField(folder,{folder=it},label={Text("目录 · 英文、数字、下划线或短横线")},singleLine=true)
                    OutlinedTextField(user,{user=it},label={Text("用户名")},singleLine=true)
                    OutlinedTextField(pass,{pass=it},label={Text("密码或应用密码")},singleLine=true,visualTransformation=PasswordVisualTransformation())
                    if(connected)TextButton(onClick={modal="disconnect"}){Text("断开连接")}
                }
            },confirmButton={Button(enabled=url.isNotBlank()&&folder.isNotBlank(),onClick={
                task("正在验证读写权限…"){
                    BackupDav.connect(url,folder,user,pass)
                    connected=true
                    "读写验证通过，配置已保存"
                }
            }){Text("测试并保存")}},dismissButton={TextButton({modal=""}){Text("取消")}})
        }
        "list"->AlertDialog(onDismissRequest={modal=""},title={Text("云端备份记录")},text={
            if(files.isEmpty())Text("暂无通用备份")
            else LazyColumn(Modifier.heightIn(max=400.dp)){
                items(files,key={it}) { name->
                    Row(Modifier.fillMaxWidth()){
                        TextButton(modifier=Modifier.weight(1f),onClick={
                            task("下载并验证备份…"){
                                val bytes=BackupDav.run { get(DavClient.DIR+name) }
                                val preview=MobileBackup.inspect { bytes.inputStream() }
                                require(bytes.take(2)==listOf(80.toByte(),75.toByte()))
                                onPreview(preview)
                                "已读取备份，等待确认"
                            }
                        }){Text("预览 "+name.take(12))}
                        TextButton({selected=name;modal="delete"}){Text("删除")}
                    }
                }
            }
        },confirmButton={TextButton({modal=""}){Text("关闭")}})
        "sync","upload","disconnect","delete"->{
            val op=modal
            AlertDialog(onDismissRequest={modal=""},title={Text(when(op){
                "sync"->"合并本机与云端数据"
                "upload"->"创建云端备份"
                "disconnect"->"断开 WebDAV"
                else->"删除云端备份"
            })},text={Text(when(op){
                "sync"->"将上传可导出的订阅、历史、进度、收藏及追剧。云端数据会先预览，再由你选择是否合并。暂不传播删除。请确认接口路径中不含密钥。"
                "upload"->"上传未加密的通用备份，包含可导出的订阅、历史、收藏、追剧和进度。请确认接口路径不含密钥。"
                "disconnect"->"仅移除本机连接配置，云端文件会保留。"
                else->"永久删除 ${selected.take(12)}，不会删除本地记录。"
            })},confirmButton={TextButton({
                when(op){
                    "sync"->task("正在交换增量…"){
                        val (file,skipped)=MobileBackup.exchange()
                        if(file!=null)onPreview(file)
                        "交换完成 · 跳过 $skipped 条"+if(file==null)" · 无待合并记录" else " · 等待确认"
                    }
                    "disconnect"->task("正在断开…"){BackupDav.disconnect();connected=false;"未连接"}
                    "delete"->task("正在删除并核对目录…"){BackupDav.run { delete(selected) };"已删除指定备份"}
                    else->task("生成备份…"){
                        val out=ByteArrayOutputStream()
                        val skipped=MobileBackup.exportPortable { out }
                        status="上传并读回校验…"
                        val name=UUID.randomUUID().toString().replace("-","")+".lhdbackup"
                        BackupDav.run { put(DavClient.DIR+name,out.toByteArray()) }
                        "已校验 ${name.take(12)} · 跳过 $skipped 条"
                    }
                }
            }){Text("确定")}},dismissButton={TextButton({modal=""}){Text("取消")}})
        }
    }
}
