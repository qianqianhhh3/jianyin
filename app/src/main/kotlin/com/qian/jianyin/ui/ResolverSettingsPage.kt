package com.qian.jianyin

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.qian.jianyin.resolver.ResolverApiClient
import com.qian.jianyin.resolver.ResolverKind
import com.qian.jianyin.resolver.ResolverSettingsStore
import com.qian.jianyin.resolver.ResolverTestSongId
import com.qian.jianyin.resolver.validResolverEndpoint
import com.qian.jianyin.resolver.lx.LxHttpClient
import com.qian.jianyin.resolver.lx.LxUserSourceRecord
import com.qian.jianyin.resolver.lx.LxUserSourceStore
import java.io.ByteArrayOutputStream
import java.io.InputStream
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.overscroll.ProvideMochiOverscroll
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.animateMochiColorScheme

@Composable
internal fun ResolverSettingsPage(
    onBack: () -> Unit,
    onChanged: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var revision by remember { mutableStateOf(0) }
    var editing by remember { mutableStateOf<ResolverKind?>(null) }
    var showLxImport by remember { mutableStateOf(false) }
    var lxImportUrl by remember { mutableStateOf("") }
    var lxImportError by remember { mutableStateOf<String?>(null) }
    var lxImportBusy by remember { mutableStateOf(false) }
    var selectedLxScript by remember { mutableStateOf<LxUserSourceRecord?>(null) }
    val lxSources = remember(revision) { LxUserSourceStore.list(context) }
    val listState = rememberLazyListState()

    val lxFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        lxImportBusy = true
        lxImportError = null
        scope.launch {
            val failures = mutableListOf<String>()
            var imported = 0
            withContext(Dispatchers.IO) {
                uris.forEachIndexed { index, uri ->
                    runCatching {
                        LxUserSourceStore.import(context, readLxScriptFromUri(context, uri))
                    }.onSuccess {
                        imported++
                    }.onFailure {
                        failures += "第 ${index + 1} 个文件：${it.message ?: "导入失败"}"
                    }
                }
            }
            lxImportBusy = false
            if (imported > 0) {
                revision++
                onChanged()
            }
            if (failures.isEmpty()) {
                showLxImport = false
                lxImportUrl = ""
                Toast.makeText(context, "已导入 $imported 个 LX 脚本", Toast.LENGTH_SHORT).show()
            } else {
                lxImportError = buildString {
                    if (imported > 0) append("已导入 $imported 个；")
                    append(failures.joinToString("\n"))
                }
            }
        }
    }

    fun importLxFromUrl() {
        if (lxImportBusy) return
        val url = lxImportUrl.trim()
        if (!url.startsWith("http://", ignoreCase = true) &&
            !url.startsWith("https://", ignoreCase = true)
        ) {
            lxImportError = "请输入有效的 http(s) 链接"
            return
        }
        lxImportBusy = true
        lxImportError = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    LxUserSourceStore.import(context, downloadLxScript(url))
                }
            }
            lxImportBusy = false
            result.onSuccess { record ->
                revision++
                onChanged()
                lxImportUrl = ""
                showLxImport = false
                Toast.makeText(
                    context,
                    "已导入 ${record.metadata.name ?: "LX 脚本"}",
                    Toast.LENGTH_SHORT,
                ).show()
            }.onFailure {
                lxImportError = it.message ?: "导入失败"
            }
        }
    }

    fun setLxScriptEnabled(record: LxUserSourceRecord, enabled: Boolean) {
        scope.launch {
            withContext(Dispatchers.IO) {
                LxUserSourceStore.setEnabled(context, record.id, enabled)
            }
            revision++
            onChanged()
        }
    }

    fun removeLxScript(record: LxUserSourceRecord) {
        scope.launch {
            withContext(Dispatchers.IO) { LxUserSourceStore.remove(context, record.id) }
            revision++
            selectedLxScript = null
            onChanged()
        }
    }

    ProvideMochiOverscroll {
        MochiLazyLargeTitleScaffold(
            title = "第三方音源",
            subtitle = "官方音源不可用时按顺序回退",
            listState = listState,
            navigationIcon = { MochiBackButton(onClick = onBack) },
        ) {
            item(key = "sources") {
                MochiListSection(header = "解析顺序：Meting → CHKSZ → UNM → LX 脚本") {
                    ResolverKind.entries.forEach { kind ->
                        val settings = remember(kind, revision) {
                            ResolverSettingsStore.read(context, kind)
                        }
                        MochiListRow(
                            title = kind.label,
                            subtitle = when (kind) {
                                ResolverKind.Meting -> "Meting API"
                                ResolverKind.Chksz -> "CHKSZ API（需要 API Key）"
                                ResolverKind.Unm -> "UNM 匹配接口（仅网易云）"
                            },
                            value = if (settings.configured) "已启用" else "未启用",
                            chevron = true,
                            onClick = { editing = kind },
                            leading = { MochiIcon("link", style = MochiIconStyle.Filled) },
                        )
                    }
                }
            }

            item(key = "lx") {
                MochiListSection(header = "LX 音乐源脚本") {
                    MochiListRow(
                        title = "导入脚本",
                        subtitle = "本地 .js 文件或 HTTP(S) 直链",
                        chevron = true,
                        onClick = {
                            lxImportUrl = ""
                            lxImportError = null
                            showLxImport = true
                        },
                        leading = { MochiIcon("cloud-download", style = MochiIconStyle.Filled) },
                    )
                    if (lxSources.isEmpty()) {
                        MochiListRow(
                            title = "尚未导入脚本",
                            subtitle = "位于 Meting → CHKSZ → UNM 之后",
                            enabled = false,
                            leading = { MochiIcon("document-text", style = MochiIconStyle.Filled) },
                        )
                    } else {
                        lxSources.forEach { source ->
                            val subtitle = listOfNotNull(
                                source.metadata.version?.let { "v$it" },
                                source.metadata.author,
                                source.metadata.expirationTime
                                    ?.takeIf(String::isNotBlank)
                                    ?.let { "到期 $it" },
                                "已停用".takeIf { !source.enabled },
                            ).joinToString(" · ").ifBlank {
                                source.metadata.description ?: source.id
                            }
                            MochiListRow(
                                title = source.metadata.name ?: source.id,
                                subtitle = subtitle,
                                chevron = true,
                                onClick = { selectedLxScript = source },
                                trailing = {
                                    MochiSwitch(
                                        checked = source.enabled,
                                        onCheckedChange = { checked ->
                                            setLxScriptEnabled(source, checked)
                                        },
                                    )
                                },
                                leading = { MochiIcon("document-text", style = MochiIconStyle.Filled) },
                            )
                        }
                    }
                }
            }

            item(key = "note") {
                Text(
                    text = "只有启用的音源会参与回退。官方网易云返回试听片段或无法获取地址时，会依次尝试 Meting、CHKSZ、UNM，最后尝试已启用的 LX 脚本（musicUrl）。",
                    style = MochiTheme.textStyles.footnote,
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }

            item(key = "tail") { Spacer(Modifier.height(160.dp)) }
        }
    }

    editing?.let { kind ->
        ResolverEditDialog(
            kind = kind,
            onDismiss = { editing = null },
            onSaved = {
                revision++
                editing = null
                onChanged()
            },
        )
    }

    if (showLxImport) {
        LxImportDialog(
            url = lxImportUrl,
            onUrlChange = {
                lxImportUrl = it
                lxImportError = null
            },
            error = lxImportError,
            busy = lxImportBusy,
            onPickFile = { lxFileLauncher.launch(arrayOf("*/*")) },
            onImportUrl = { importLxFromUrl() },
            onDismiss = {
                if (!lxImportBusy) showLxImport = false
            },
        )
    }

    selectedLxScript?.let { source ->
        LxScriptDialog(
            source = source,
            onDelete = { removeLxScript(source) },
            onDismiss = { selectedLxScript = null },
        )
    }
}

@Composable
private fun LxImportDialog(
    url: String,
    onUrlChange: (String) -> Unit,
    error: String?,
    busy: Boolean,
    onPickFile: () -> Unit,
    onImportUrl: () -> Unit,
    onDismiss: () -> Unit,
) {
    AppMochiTheme(colors = animateMochiColorScheme(rememberMochiScheme())) {
        MochiDialog(
            visible = true,
            onDismissRequest = { if (!busy) onDismiss() },
            title = "导入 LX 脚本",
            message = "选择本地 .js 文件，或输入 HTTP(S) 直链。单个脚本最大 9 MB，最多保存 20 个；导入后默认启用。",
            actions = persistentListOf(
                MochiDialogAction("取消", MochiDialogActionRole.Cancel, enabled = !busy),
                MochiDialogAction(
                    label = if (busy) "导入中…" else "导入链接",
                    role = MochiDialogActionRole.Primary,
                    enabled = !busy && url.isNotBlank(),
                ) { onImportUrl() },
            ),
            dismissOnOutsideTap = !busy,
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                MochiButton(
                    onClick = onPickFile,
                    enabled = !busy,
                    style = MochiButtonStyle.Tonal,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "选择本地文件",
                        style = MochiTheme.textStyles.body,
                        color = MochiTheme.colorScheme.onSecondaryContainer,
                    )
                }
                Spacer(Modifier.height(12.dp))
                MochiTextField(
                    value = url,
                    onValueChange = onUrlChange,
                    placeholder = "https://.../source.js",
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    singleLine = true,
                )
                if (busy) {
                    Text(
                        text = "下载并校验中…",
                        style = MochiTheme.textStyles.footnote,
                        color = MochiTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                error?.let {
                    Text(
                        text = it,
                        style = MochiTheme.textStyles.footnote,
                        color = MochiTheme.colorScheme.error,
                        maxLines = 8,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun LxScriptDialog(
    source: LxUserSourceRecord,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val details = listOfNotNull(
        source.metadata.description?.takeIf(String::isNotBlank),
        source.metadata.version?.let { "版本：$it" },
        source.metadata.author?.let { "作者：$it" },
        source.metadata.homepage?.takeIf(String::isNotBlank)?.let { "主页：$it" },
        source.metadata.expirationTime?.takeIf(String::isNotBlank)?.let { "到期：$it" },
        if (source.enabled) "状态：已启用" else "状态：已停用",
    ).joinToString("\n").ifBlank { source.id }

    AppMochiTheme(colors = animateMochiColorScheme(rememberMochiScheme())) {
        MochiDialog(
            visible = true,
            onDismissRequest = onDismiss,
            title = source.metadata.name ?: source.id,
            message = "LX Music 用户脚本",
            actions = persistentListOf(
                MochiDialogAction(
                    label = "删除脚本",
                    role = MochiDialogActionRole.Destructive,
                ) { onDelete() },
                MochiDialogAction("取消", MochiDialogActionRole.Cancel),
            ),
            dismissOnOutsideTap = true,
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Text(
                    text = details,
                    style = MochiTheme.textStyles.footnote,
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

private fun readLxScriptFromUri(context: Context, uri: Uri): String {
    val input = context.contentResolver.openInputStream(uri) ?: error("无法读取所选文件")
    return input.use(::readLimitedLxScript)
}

private fun downloadLxScript(url: String): String {
    val request = Request.Builder()
        .url(url)
        .header("User-Agent", "JianYin-Android")
        .build()
    LxHttpClient.shared.newCall(request).execute().use { response ->
        if (!response.isSuccessful) error("下载失败：HTTP ${response.code}")
        val body = response.body ?: error("响应为空")
        if (body.contentLength() > LxUserSourceStore.MaxScriptBytes) {
            error("音乐源脚本过大（最大 9 MB）")
        }
        return body.byteStream().use(::readLimitedLxScript)
    }
}

private fun readLimitedLxScript(input: InputStream): String {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(16 * 1024)
    var total = 0L
    while (true) {
        val read = input.read(buffer)
        if (read < 0) break
        total += read
        if (total > LxUserSourceStore.MaxScriptBytes) {
            error("音乐源脚本过大（最大 9 MB）")
        }
        output.write(buffer, 0, read)
    }
    return output.toString(Charsets.UTF_8.name())
}

@Composable
private fun ResolverEditDialog(
    kind: ResolverKind,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val original = remember(kind) { ResolverSettingsStore.read(context, kind) }
    var endpoint by remember(kind) { mutableStateOf(original.endpoint) }
    var credential by remember(kind) { mutableStateOf(original.credential) }
    var servers by remember(kind) { mutableStateOf(original.servers) }
    var enabled by remember(kind) { mutableStateOf(original.enabled) }
    var testSongId by remember(kind) { mutableStateOf(ResolverTestSongId.toString()) }
    var busy by remember(kind) { mutableStateOf(false) }
    var status by remember(kind) { mutableStateOf<String?>(null) }
    var details by remember(kind) { mutableStateOf<String?>(null) }

    fun draft(): com.qian.jianyin.resolver.ResolverSettings = original.copy(
        endpoint = endpoint.trim(),
        credential = credential.trim(),
        servers = servers.trim(),
        enabled = enabled,
    )

    fun invalidReason(settings: com.qian.jianyin.resolver.ResolverSettings): String? = when {
        settings.endpoint.isNotBlank() && !validResolverEndpoint(settings.endpoint) ->
            "端点必须是有效的 http(s) 地址"
        settings.enabled && !settings.configured -> when {
            kind == ResolverKind.Chksz && settings.credential.isBlank() ->
                "CHKSZ 需要填写 API Key"
            settings.endpoint.isBlank() -> "启用前需要填写端点地址"
            else -> "配置不完整"
        }
        else -> null
    }

    AppMochiTheme(colors = animateMochiColorScheme(rememberMochiScheme())) {
        MochiDialog(
            visible = true,
            onDismissRequest = { if (!busy) onDismiss() },
            title = kind.label,
            message = when (kind) {
                ResolverKind.Meting -> "填写完整的 Meting API 端点，可附加 Auth。"
                ResolverKind.Chksz -> "填写 CHKSZ 根地址或 /api 地址，并填写 API Key。"
                ResolverKind.Unm -> "填写 UNM 服务端点，匹配接口会自动补 /match。"
            },
            actions = persistentListOf(
                MochiDialogAction(
                    label = "清除",
                    role = MochiDialogActionRole.Destructive,
                    enabled = !busy,
                ) {
                    ResolverSettingsStore.clear(context, kind)
                    onSaved()
                },
                MochiDialogAction(
                    label = "保存",
                    role = MochiDialogActionRole.Primary,
                    enabled = !busy,
                ) {
                    val settings = draft()
                    val invalid = invalidReason(settings)
                    if (invalid != null) {
                        status = invalid
                        details = null
                    } else {
                        runCatching { ResolverSettingsStore.write(context, settings) }
                            .onSuccess { onSaved() }
                            .onFailure {
                                status = it.message ?: "保存失败"
                                details = null
                            }
                    }
                },
                MochiDialogAction("取消", MochiDialogActionRole.Cancel, enabled = !busy),
            ),
            dismissOnOutsideTap = !busy,
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 430.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "启用此音源",
                        style = MochiTheme.textStyles.body,
                        color = MochiTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    MochiSwitch(
                        checked = enabled,
                        onCheckedChange = { enabled = it },
                        enabled = !busy,
                    )
                }

                ResolverField(
                    label = "端点",
                    value = endpoint,
                    placeholder = when (kind) {
                        ResolverKind.Meting -> "https://example.com/api.php"
                        ResolverKind.Chksz -> "https://api.chksz.com"
                        ResolverKind.Unm -> "https://example.com"
                    },
                    enabled = !busy,
                    onValueChange = {
                        endpoint = it
                        status = null
                        details = null
                    },
                )

                if (kind != ResolverKind.Unm) {
                    ResolverField(
                        label = if (kind == ResolverKind.Chksz) "API Key" else "Auth（可选）",
                        value = credential,
                        placeholder = if (kind == ResolverKind.Chksz) "必填" else "可留空",
                        enabled = !busy,
                        onValueChange = {
                            credential = it
                            status = null
                            details = null
                        },
                    )
                } else {
                    ResolverField(
                        label = "匹配平台",
                        value = servers,
                        placeholder = "kuwo,kugou,bilibili",
                        enabled = !busy,
                        onValueChange = {
                            servers = it
                            status = null
                            details = null
                        },
                    )
                }

                Text(
                    text = "测试解析（网易云歌曲 ID）",
                    style = MochiTheme.textStyles.footnote,
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
                )
                MochiTextField(
                    value = testSongId,
                    onValueChange = { testSongId = it.filter(Char::isDigit) },
                    placeholder = "22676167",
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    singleLine = true,
                )

                MochiButton(
                    onClick = {
                        if (busy) return@MochiButton
                        val id = testSongId.trim().toLongOrNull()
                        val settings = draft().copy(enabled = true)
                        val invalid = when {
                            id == null || id <= 0 -> "请填写有效的歌曲 ID"
                            !validResolverEndpoint(settings.endpoint) -> "请填写有效的端点地址"
                            kind == ResolverKind.Chksz && settings.credential.isBlank() -> "CHKSZ 需要填写 API Key"
                            else -> null
                        }
                        if (invalid != null) {
                            status = invalid
                            details = null
                        } else {
                            busy = true
                            status = "测试中…"
                            details = null
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    ResolverApiClient().test(
                                        settings = settings,
                                        song = Song(
                                            id = id.toString(),
                                            name = "测试歌曲",
                                            source = SongSource.NETEASE,
                                        ),
                                        quality = "exhigh",
                                    )
                                }
                                busy = false
                                if (result.url != null) {
                                    status = "解析成功"
                                    details = result.url
                                } else {
                                    status = "解析失败"
                                    val response = result.requestError
                                        ?: result.responseBody?.takeIf { it.isNotBlank() }
                                        ?: when {
                                            result.httpStatus == null -> "请求未返回内容"
                                            result.contentType?.startsWith("image/") == true -> "返回的是图片"
                                            else -> "响应为空"
                                        }
                                    details = listOfNotNull(
                                        result.httpStatus?.let { "HTTP $it" },
                                        result.contentType?.let { "类型: $it" },
                                        response,
                                        "响应已截断".takeIf { result.responseTruncated },
                                    ).joinToString("\n").take(1200)
                                }
                            }
                        }
                    },
                    enabled = !busy,
                    style = MochiButtonStyle.Tonal,
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                ) {
                    Text(
                        text = if (busy) "测试中…" else "测试解析",
                        style = MochiTheme.textStyles.body,
                        color = MochiTheme.colorScheme.onSecondaryContainer,
                    )
                }

                status?.let {
                    Text(
                        text = it,
                        style = MochiTheme.textStyles.footnote,
                        color = if (it == "解析成功") {
                            MochiTheme.colorScheme.primary
                        } else {
                            MochiTheme.colorScheme.error
                        },
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                details?.let {
                    Text(
                        text = it,
                        style = MochiTheme.textStyles.footnote,
                        color = MochiTheme.colorScheme.onSurfaceVariant,
                        maxLines = 8,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun ResolverField(
    label: String,
    value: String,
    placeholder: String,
    enabled: Boolean,
    onValueChange: (String) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
        Text(
            text = label,
            style = MochiTheme.textStyles.footnote,
            color = MochiTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
        )
        MochiTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = placeholder,
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
            singleLine = true,
        )
    }
}
