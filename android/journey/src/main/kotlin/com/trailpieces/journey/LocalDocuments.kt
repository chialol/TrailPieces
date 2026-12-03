package com.trailpieces.journey

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

fun PlayerProgress.withCompletion(photoId: String, at: Long = System.currentTimeMillis()): PlayerProgress {
    val completed = if (photoId in completedPhotoIds) completedPhotoIds else completedPhotoIds + photoId
    val open = openPieces - photoId
    val played = playedAt - photoId
    val finishedAt = if (photoId in completedAt) completedAt else completedAt + (photoId to at)
    if (
        completed == completedPhotoIds &&
        open == openPieces &&
        played == playedAt &&
        finishedAt == completedAt
    ) {
        return this
    }
    return copy(
        completedPhotoIds = completed,
        openPieces = open,
        playedAt = played,
        completedAt = finishedAt,
    )
}

/**
 * Remembers a puzzle the player left with at least one piece home.
 * An empty set clears it. The same pieces saved again still move [playedAt] forward.
 */
fun PlayerProgress.withOpenPieces(
    photoId: String,
    pieceIds: Set<Int>,
    at: Long = System.currentTimeMillis(),
): PlayerProgress {
    if (photoId in completedPhotoIds || pieceIds.isEmpty()) {
        if (photoId !in openPieces && photoId !in playedAt) return this
        return copy(openPieces = openPieces - photoId, playedAt = playedAt - photoId)
    }
    val open = openPieces + (photoId to pieceIds)
    val played = playedAt + (photoId to at)
    if (open == openPieces && played == playedAt) return this
    return copy(openPieces = open, playedAt = played)
}

object PlayerJson {
    const val VERSION = 1

    fun parse(json: String): Player {
        val root = JSONObject(json)
        val version = root.getInt("version")
        if (version != VERSION) {
            throw CatalogFormatException("Unsupported player version $version")
        }
        val kind = when (val raw = root.getString("kind")) {
            "local" -> PlayerKind.Local
            "account" -> PlayerKind.Account
            else -> throw CatalogFormatException("Unknown player kind $raw")
        }
        val name = if (root.isNull("displayName")) null else root.optString("displayName", "").ifBlank { null }
        val id = root.getString("id").trim()
        if (id.isEmpty()) throw CatalogFormatException("Player is missing an id")
        return Player(id = id, displayName = name, kind = kind)
    }

    fun write(player: Player): String {
        return JSONObject()
            .put("version", VERSION)
            .put("id", player.id)
            .put("displayName", player.displayName ?: JSONObject.NULL)
            .put("kind", if (player.kind == PlayerKind.Local) "local" else "account")
            .toString(2)
    }
}

object ProgressJson {
    const val VERSION = 1

    fun parse(json: String): PlayerProgress {
        val root = JSONObject(json)
        val version = root.getInt("version")
        if (version != VERSION) {
            throw CatalogFormatException("Unsupported progress version $version")
        }
        val playerId = root.getString("playerId").trim()
        if (playerId.isEmpty()) throw CatalogFormatException("Progress is missing a playerId")
        val ids = root.getJSONArray("completedPhotoIds")
        val completed = buildSet {
            for (index in 0 until ids.length()) {
                val id = ids.optString(index, "").trim()
                if (id.isEmpty()) throw CatalogFormatException("Progress lists an empty photo id")
                add(id)
            }
        }
        val openPieces = parseOpenPieces(root.optJSONObject("openPieces"))
        return PlayerProgress(
            playerId = playerId,
            completedPhotoIds = completed,
            openPieces = openPieces,
            playedAt = parseTimes(root.optJSONObject("playedAt")).filterKeys { it in openPieces },
            completedAt = parseTimes(root.optJSONObject("completedAt")).filterKeys { it in completed },
        )
    }

    fun write(progress: PlayerProgress): String {
        val ids = JSONArray()
        progress.completedPhotoIds.sorted().forEach { ids.put(it) }
        val open = JSONObject()
        progress.openPieces.keys.sorted().forEach { photoId ->
            val pieces = JSONArray()
            progress.openPieces.getValue(photoId).sorted().forEach { pieces.put(it) }
            if (pieces.length() > 0) open.put(photoId, pieces)
        }
        return JSONObject()
            .put("version", VERSION)
            .put("playerId", progress.playerId)
            .put("completedPhotoIds", ids)
            .put("openPieces", open)
            .put("playedAt", timesJson(progress.playedAt))
            .put("completedAt", timesJson(progress.completedAt))
            .toString(2)
    }

    private fun timesJson(times: Map<String, Long>): JSONObject {
        val raw = JSONObject()
        times.keys.sorted().forEach { photoId -> raw.put(photoId, times.getValue(photoId)) }
        return raw
    }

    private fun parseTimes(raw: JSONObject?): Map<String, Long> {
        if (raw == null) return emptyMap()
        val parsed = linkedMapOf<String, Long>()
        val names = raw.keys()
        while (names.hasNext()) {
            val photoId = names.next().trim()
            if (photoId.isEmpty()) throw CatalogFormatException("Progress lists an empty photo id")
            val value = raw.opt(photoId)
            if (value !is Number) throw CatalogFormatException("Progress time for $photoId must be a number")
            parsed[photoId] = value.toLong()
        }
        return parsed
    }

    private fun parseOpenPieces(raw: JSONObject?): Map<String, Set<Int>> {
        if (raw == null) return emptyMap()
        val parsed = linkedMapOf<String, Set<Int>>()
        val names = raw.keys()
        while (names.hasNext()) {
            val photoId = names.next().trim()
            if (photoId.isEmpty()) throw CatalogFormatException("Progress lists an empty photo id")
            val pieces = raw.optJSONArray(photoId)
                ?: throw CatalogFormatException("Progress pieces for $photoId must be a list")
            val ids = buildSet {
                for (index in 0 until pieces.length()) {
                    if (pieces.isNull(index)) throw CatalogFormatException("Progress lists an empty piece")
                    add(pieces.getInt(index))
                }
            }
            if (ids.isNotEmpty()) parsed[photoId] = ids
        }
        return parsed
    }
}

class FilePlayerRepository(
    private val file: File,
) : PlayerRepository {
    private val gate = Mutex()

    override suspend fun current(): Player = gate.withLock {
        if (file.exists()) {
            PlayerJson.parse(file.readText())
        } else {
            val created = Player(
                id = UUID.randomUUID().toString(),
                displayName = null,
                kind = PlayerKind.Local,
            )
            file.parentFile?.mkdirs()
            file.writeText(PlayerJson.write(created))
            created
        }
    }
}

class FileProgressRepository(
    private val file: File,
    private val players: PlayerRepository,
) : ProgressRepository {
    private val lock = Any()
    private var memory: PlayerProgress? = null

    override suspend fun load(): PlayerProgress = synchronized(lock) { cachedOrRead() }

    override suspend fun recordCompletion(photoId: String): PlayerProgress = synchronized(lock) {
        write(cachedOrRead().withCompletion(photoId))
    }

    override suspend fun saveOpenPieces(photoId: String, pieceIds: Set<Int>): PlayerProgress = synchronized(lock) {
        write(cachedOrRead().withOpenPieces(photoId, pieceIds))
    }

    private fun write(next: PlayerProgress): PlayerProgress {
        memory = next
        file.parentFile?.mkdirs()
        file.writeText(ProgressJson.write(next))
        return next
    }

    private fun cachedOrRead(): PlayerProgress {
        memory?.let { return it }
        val loaded = if (file.exists()) {
            ProgressJson.parse(file.readText())
        } else {
            PlayerProgress(playerId = runBlocking { players.current().id }, emptySet())
        }
        memory = loaded
        return loaded
    }
}
