package com.trailpieces.journey

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** A photograph named by the global photographer catalog. */
data class PhotoPointer(
    val packageId: String,
    val photoId: String,
)

data class PhotographerLink(
    val type: String,
    val url: String,
)

/**
 * One profile, shared by many photographs.
 * The phone keeps the last good copy and reads it offline.
 */
data class Photographer(
    val id: String,
    val displayName: String,
    val tagline: String,
    val bio: String,
    val personalNote: String,
    val specialties: List<String>,
    val cover: PhotoPointer?,
    val links: List<PhotographerLink>,
    val featured: List<PhotoPointer>,
)

data class PhotographerRegistry(
    val schemaVersion: Int,
    val version: Int,
    val photographers: List<Photographer>,
) {
    fun find(id: String): Photographer? = photographers.firstOrNull { it.id == id }
}

/**
 * `content/v1/photographers.json`. A bad document is refused so the last good copy stays.
 */
object PhotographerRegistryParser {
    const val SCHEMA_VERSION = 1

    fun parse(json: String): PhotographerRegistry? {
        val root = try {
            JSONObject(json)
        } catch (error: JSONException) {
            return null
        }
        if (root.optInt("schemaVersion", -1) != SCHEMA_VERSION) return null
        val people = root.optJSONArray("photographers") ?: return null
        val parsed = mutableListOf<Photographer>()
        val ids = mutableSetOf<String>()
        for (index in 0 until people.length()) {
            val item = people.optJSONObject(index) ?: return null
            val person = parsePhotographer(item) ?: return null
            if (!ids.add(person.id)) return null
            parsed += person
        }
        return PhotographerRegistry(
            schemaVersion = SCHEMA_VERSION,
            version = root.optInt("version", 1),
            photographers = parsed,
        )
    }

    private fun parsePhotographer(item: JSONObject): Photographer? {
        val id = item.optString("id", "").trim()
        val name = item.optString("displayName", "").trim()
        if (!RemotePaths.isId(id) || name.isEmpty()) return null
        val specialties = stringList(item.optJSONArray("specialties")) ?: return null
        val links = parseLinks(item.optJSONArray("links")) ?: return null
        val featured = parsePointers(item.optJSONArray("featuredPhotos")) ?: return null
        val cover = when {
            item.isNull("coverPhoto") || !item.has("coverPhoto") -> null
            else -> parsePointer(item.optJSONObject("coverPhoto")) ?: return null
        }
        return Photographer(
            id = id,
            displayName = name,
            tagline = item.optString("tagline", ""),
            bio = item.optString("bio", ""),
            personalNote = item.optString("personalNote", ""),
            specialties = specialties,
            cover = cover,
            links = links,
            featured = featured,
        )
    }

    private fun parseLinks(array: JSONArray?): List<PhotographerLink>? {
        if (array == null) return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: return null
                val type = item.optString("type", "").trim()
                val url = item.optString("url", "").trim()
                if (type.isEmpty() || !url.startsWith("https://")) return null
                add(PhotographerLink(type, url))
            }
        }
    }

    private fun parsePointers(array: JSONArray?): List<PhotoPointer>? {
        if (array == null) return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                add(parsePointer(array.optJSONObject(index)) ?: return null)
            }
        }
    }

    private fun parsePointer(item: JSONObject?): PhotoPointer? {
        if (item == null) return null
        val packageId = item.optString("packageId", "").trim()
        val photoId = item.optString("photoId", "").trim()
        if (!RemotePaths.isId(packageId) || !RemotePaths.isId(photoId)) return null
        return PhotoPointer(packageId, photoId)
    }

    private fun stringList(array: JSONArray?): List<String>? {
        if (array == null) return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val value = array.optString(index, "").trim()
                if (value.isEmpty()) return null
                add(value)
            }
        }
    }
}
