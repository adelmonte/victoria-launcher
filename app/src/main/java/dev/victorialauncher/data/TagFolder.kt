// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/** A named set of tags the app-list filter can apply in one tap. */
data class TagFolder(
    val id: String,
    val name: String,
    val tags: List<String>,
)

internal fun tagFoldersToJson(folders: List<TagFolder>): String {
    val array = JSONArray()
    folders.forEach { folder ->
        array.put(
            JSONObject().apply {
                put("id", folder.id)
                put("name", folder.name)
                put("tags", JSONArray().apply { folder.tags.forEach { put(it) } })
            }
        )
    }
    return array.toString()
}

internal fun tagFoldersFromJson(json: String?): List<TagFolder> {
    if (json.isNullOrBlank()) return emptyList()
    return runCatching {
        val array = JSONArray(json)
        (0 until array.length()).mapNotNull { i ->
            val obj = array.optJSONObject(i) ?: return@mapNotNull null
            val id = obj.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val tagsArray = obj.optJSONArray("tags") ?: JSONArray()
            val tags = (0 until tagsArray.length())
                .mapNotNull { tagsArray.optString(it).trim().takeIf(String::isNotBlank) }
                .distinctBy { it.lowercase(Locale.ROOT) }
            TagFolder(
                id = id,
                name = obj.optString("name").takeIf { it.isNotBlank() } ?: return@mapNotNull null,
                tags = tags,
            )
        }
    }.getOrDefault(emptyList())
}
