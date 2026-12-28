package com.veruxen.orbing.app

import android.content.Context
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject

/** イベントアイコン用絵文字ピッカー (client/app EmojiSelecter.vue 相当). */

data class EmojiItem(val char: String, val name: String, val category: String)

object EmojiData {
    private var cache: Map<String, List<EmojiItem>>? = null

    /** assets/emoji-data.json を読み込む ({カテゴリ: [{char, name}]} 形式) */
    fun load(context: Context): Map<String, List<EmojiItem>> {
        cache?.let { return it }
        val json = context.assets.open("emoji-data.json").bufferedReader().use { it.readText() }
        val root = JSONObject(json)
        val map = LinkedHashMap<String, List<EmojiItem>>()
        for (cat in root.keys()) {
            val arr = root.getJSONArray(cat)
            val items = ArrayList<EmojiItem>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                items += EmojiItem(o.getString("char"), o.getString("name"), cat)
            }
            map[cat] = items
        }
        cache = map
        return map
    }
}

private const val HISTORY_TAB = "履歴"

/**
 * 絵文字選択モーダル.
 * - カテゴリタブ (履歴 + データのカテゴリ), 検索 (空白区切り AND), ランダム
 * - 長押しでカテゴリ移動 (prefs.emojiOverrides に永続化)
 * - onPick で選んだ絵文字を返す (履歴記録は呼び出し側)
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EmojiPickerDialog(
    current: String,
    history: List<String>,
    overrides: Map<String, String>,
    onPick: (String) -> Unit,
    onOverride: (char: String, category: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val data = remember { EmojiData.load(context) }
    // カテゴリ上書きを反映した実効カテゴリ
    fun effectiveCat(item: EmojiItem) = overrides[item.char] ?: item.category

    var tab by remember {
        mutableStateOf(if (history.isNotEmpty()) HISTORY_TAB else data.keys.first())
    }
    var query by remember { mutableStateOf("") }
    var moveTarget by remember { mutableStateOf<EmojiItem?>(null) }

    val searching = query.isNotBlank()
    val tokens = query.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val shown: List<EmojiItem> = when {
        searching -> data.values.flatten().filter { item ->
            val hay = "${item.name} ${effectiveCat(item)} ${item.char}"
            tokens.all { it in hay }
        }
        tab == HISTORY_TAB -> history.map { c ->
            data.values.flatten().firstOrNull { it.char == c } ?: EmojiItem(c, "", HISTORY_TAB)
        }
        else -> (data[tab] ?: emptyList()).filter { effectiveCat(it) == tab }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(orb.overlay)
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .background(orb.bg, RoundedCornerShape(12.dp))
                .clickable(enabled = false) {} // パネル内タップは裏の dismiss に流さない
                .padding(12.dp),
        ) {
            // 検索 + ランダム
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 13.sp, color = orb.text),
                    cursorBrush = SolidColor(orb.primary),
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .fieldBorder()
                        .padding(horizontal = 10.dp),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (query.isEmpty()) Text("検索", fontSize = 13.sp, color = orb.textLight)
                            inner()
                        }
                    },
                )
                Row(
                    Modifier
                        .padding(start = 8.dp)
                        .height(36.dp)
                        .fieldBorder()
                        .clickable {
                            val pool = data.values.flatten()
                            if (pool.isNotEmpty()) onPick(pool.random().char)
                        }
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Fa("shuffle", size = 11.sp, color = orb.text)
                    Text("ランダム", fontSize = 11.sp, color = orb.text,
                        modifier = Modifier.padding(start = 4.dp))
                }
            }

            // カテゴリタブ (検索中は隠す)
            if (!searching) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .horizontalScroll(rememberScrollState()),
                ) {
                    val tabs = listOf(HISTORY_TAB) + data.keys
                    tabs.forEach { name ->
                        Text(
                            text = name,
                            fontSize = 12.sp,
                            fontWeight = if (tab == name) FontWeight.Bold else FontWeight.Normal,
                            color = if (tab == name) orb.primary else orb.textLight,
                            modifier = Modifier
                                .clickable { tab = name }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            // 長押し中のカテゴリ移動メニュー
            moveTarget?.let { target ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .fieldBorder()
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(target.char, fontSize = 18.sp)
                    Text("を移動:", fontSize = 11.sp, color = orb.textLight,
                        modifier = Modifier.padding(start = 6.dp))
                    (listOf("(元)") + data.keys.toList()).forEach { cat ->
                        Text(
                            text = cat,
                            fontSize = 11.sp,
                            color = orb.primary,
                            modifier = Modifier
                                .clickable {
                                    onOverride(target.char, if (cat == "(元)") "" else cat)
                                    moveTarget = null
                                }
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            // 絵文字グリッド
            LazyVerticalGrid(
                columns = GridCells.Fixed(8),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .padding(top = 8.dp),
            ) {
                items(shown, key = { it.char }) { item ->
                    Box(
                        Modifier
                            .size(40.dp)
                            .background(
                                if (item.char == current) orb.selBg else androidx.compose.ui.graphics.Color.Transparent,
                                RoundedCornerShape(6.dp),
                            )
                            .combinedClickable(
                                onClick = { onPick(item.char) },
                                onLongClick = { if (!searching) moveTarget = item },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(item.char, fontSize = 20.sp)
                    }
                }
            }
            if (shown.isEmpty()) {
                Text(
                    if (tab == HISTORY_TAB) "まだ履歴がありません" else "見つかりません",
                    fontSize = 12.sp,
                    color = orb.textLight,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}
