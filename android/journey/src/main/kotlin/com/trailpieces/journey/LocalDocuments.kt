package com.trailpieces.journey

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

fun PlayerProgress.withCompletion(photoId: String): PlayerProgress {
    val completed = if (photoId in completedPhotoIds) completedPhotoIds else completedPhotoIds + photoId
    val open = if (photoId in openPieces) openPieces - photoId else openPieces
    if (completed == completedPhotoIds && open == openPieces) return this
    return copy(completedPhotoIds = completed, openPieces = open)
}

/** Remembers a puzzle the player left with at least one piece home. An empty set clears it. */
fun PlayerProgress.withOpenPieces(photoId: String, pieceIds: Set<Int>): PlayerProgress {
    if (photoId in completedPhotoIds) {
        if (photoId !in openPieces) return this
        return copy(openPieces = openPieces - photoId)
    }
    val open = if (pieceIds.isEmpty()) openPieces - photoId else openPieces + (photoId to pieceIds)
    if (open == openPieces) return this
    return copy(openPieces = open)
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
        return PlayerProgress(
            playerId = playerId,
            completedPhotoIds = completed,
            openPieces = parseOpenPieces(root.optJSONObject("openPieces")),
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
            .toString(2)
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
