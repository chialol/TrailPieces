package com.trailpieces.journey

import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FileProgressRepositoryTest {

    @Test
    fun recordsAPhotoOnceAndKeepsTheSamePlayer() = runBlocking {
        val dir = Files.createTempDirectory("journey").toFile()
        val players = FilePlayerRepository(dir.resolve("player.json"))
        val progress = FileProgressRepository(dir.resolve("progress.json"), players)

        val first = progress.recordCompletion("mossyrock")
        val second = progress.recordCompletion("mossyrock")
        val loaded = progress.load()

        assertEquals(setOf("mossyrock"), first.completedPhotoIds)
        assertEquals(first, second)
        assertEquals(first.playerId, loaded.playerId)
        assertEquals(players.current().id, loaded.playerId)
    }

    @Test
    fun anUnfinishedPuzzleIsRestoredAndAFinishedOneForgetsItsPieces() = runBlocking {
        val dir = Files.createTempDirectory("journey").toFile()
        val players = FilePlayerRepository(dir.resolve("player.json"))
        val progress = FileProgressRepository(dir.resolve("progress.json"), players)

        val saved = progress.saveOpenPieces("mianyue", setOf(3, 1))
        val again = FileProgressRepository(dir.resolve("progress.json"), players).load()
        val finished = progress.recordCompletion("mianyue")

        assertEquals(setOf(1, 3), saved.openPieces["mianyue"])
        assertEquals(setOf(1, 3), again.openPieces["mianyue"])
        assertEquals(saved.playedAt["mianyue"], again.playedAt["mianyue"])
        assertEquals(setOf("mianyue"), finished.completedPhotoIds)
        assertEquals(emptyMap(), finished.openPieces)
        assertEquals(emptyMap(), finished.playedAt)
        assertTrue(finished.completedAt.getValue("mianyue") > 0L)
    }

    @Test
    fun progressWrittenBeforeOpenPiecesStillLoads() {
        val parsed = ProgressJson.parse(
            """
            {
              "version": 1,
              "playerId": "player",
              "completedPhotoIds": ["alishan"]
            }
            """.trimIndent(),
        )
        assertEquals(setOf("alishan"), parsed.completedPhotoIds)
        assertEquals(emptyMap(), parsed.openPieces)
    }
}
