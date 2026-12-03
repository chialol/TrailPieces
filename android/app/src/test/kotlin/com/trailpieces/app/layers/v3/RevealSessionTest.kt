package com.trailpieces.app.layers.v3

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RevealSessionTest {
    @Test
    fun aGrabReportsAndAMissDoesNotLock() {
        val feedback = RecordingFeedback()
        val session = RevealSession(scene(), feedback)
        val imageTopLeft = Offset(0f, 100f)

        session.startDrag(1)
        assertEquals(listOf(1), feedback.lifted)
        assertEquals(
            PlaceOutcome.Missed,
            session.tryPlace(Offset(0f, 0f), imageTopLeft, imageWidthPx = 1000f, snapThresholdPx = 72f),
        )
        assertTrue(feedback.locked.isEmpty())

        session.startDrag(1)
        assertEquals(
            PlaceOutcome.Locked,
            session.tryPlace(Offset(100f, 300f), imageTopLeft, imageWidthPx = 1000f, snapThresholdPx = 72f),
        )
        assertEquals(listOf(1, 1), feedback.lifted)
        assertEquals(listOf(1), feedback.locked)

        session.startDrag(1)
        assertNull(session.draggingId)
        assertEquals(listOf(1, 1), feedback.lifted)
    }

    @Test
    fun anyUnplacedPieceCanBeDragged() {
        val session = RevealSession(scene())
        session.startDrag(2)
        assertEquals(2, session.draggingId)
        session.cancelDrag()
        session.startDrag(1)
        assertEquals(1, session.draggingId)
    }

    @Test
    fun aLaterPieceCanLockBeforeAnEarlierOne() {
        val feedback = RecordingFeedback()
        val session = RevealSession(scene(), feedback)
        val imageTopLeft = Offset(0f, 100f)

        session.startDrag(2)
        assertEquals(
            PlaceOutcome.Locked,
            session.tryPlace(Offset(420f, 220f), imageTopLeft, imageWidthPx = 1000f, snapThresholdPx = 72f),
        )
        assertEquals(listOf(2), session.placedIds)
        session.startDrag(2)
        assertNull(session.draggingId)

        session.startDrag(1)
        assertEquals(
            PlaceOutcome.Locked,
            session.tryPlace(Offset(100f, 300f), imageTopLeft, imageWidthPx = 1000f, snapThresholdPx = 72f),
        )
        assertTrue(session.isComplete)
        assertEquals(listOf(2, 1), feedback.locked)
        assertEquals(1, feedback.aliveCount)
    }

    @Test
    fun lockAndMissDoNotForceTheNextPiece() {
        val feedback = RecordingFeedback()
        val session = RevealSession(scene(), feedback)
        val imageTopLeft = Offset(0f, 100f)

        session.startDrag(1)
        assertEquals(
            PlaceOutcome.Locked,
            session.tryPlace(Offset(100f, 300f), imageTopLeft, imageWidthPx = 1000f, snapThresholdPx = 72f),
        )
        assertEquals(listOf(1), feedback.locked)
        assertNull(session.inspected)
        assertNull(session.draggingId)

        session.startDrag(2)
        assertEquals(
            PlaceOutcome.Missed,
            session.tryPlace(Offset(0f, 0f), imageTopLeft, imageWidthPx = 1000f, snapThresholdPx = 72f),
        )
        assertEquals(listOf(1), session.placedIds)
        assertNull(session.draggingId)

        session.startDrag(2)
        assertEquals(
            PlaceOutcome.Locked,
            session.tryPlace(Offset(420f, 220f), imageTopLeft, imageWidthPx = 1000f, snapThresholdPx = 72f),
        )
        assertTrue(session.isComplete)
        assertEquals(listOf(1, 2), feedback.locked)
        assertEquals(1, feedback.aliveCount)
    }

    @Test
    fun tapOpensAPieceAndTappingItAgainClosesIt() {
        val session = RevealSession(scene())
        session.select(2)
        assertEquals(2, session.inspected?.id)
        session.select(1)
        assertEquals(1, session.inspected?.id)
        session.select(1)
        assertNull(session.inspected)
        session.select(2)
        session.deselect()
        assertNull(session.inspected)
    }

    @Test
    fun anOpenPieceCannotBeDraggedUntilItIsPutBack() {
        val session = RevealSession(scene())
        session.select(2)
        session.startDrag(2)
        assertNull(session.draggingId)
        assertEquals(2, session.inspected?.id)

        session.startDrag(1)
        assertNull(session.draggingId)
        assertEquals(2, session.inspected?.id)

        session.deselect()
        session.startDrag(2)
        assertEquals(2, session.draggingId)
        assertNull(session.inspected)
    }

    @Test
    fun aMissAfterPuttingThePieceBackLeavesItUnplaced() {
        val session = RevealSession(scene())
        val imageTopLeft = Offset(0f, 100f)
        session.select(2)
        session.deselect()
        session.startDrag(2)
        assertEquals(
            PlaceOutcome.Missed,
            session.tryPlace(Offset(0f, 0f), imageTopLeft, imageWidthPx = 1000f, snapThresholdPx = 72f),
        )
        assertEquals(emptyList<Int>(), session.placedIds)
        assertNull(session.inspected)
        assertNull(session.draggingId)

        session.startDrag(2)
        assertEquals(
            PlaceOutcome.Locked,
            session.tryPlace(Offset(420f, 220f), imageTopLeft, imageWidthPx = 1000f, snapThresholdPx = 72f),
        )
        assertNull(session.inspected)
    }

    @Test
    fun savedPiecesComeBackHome() {
        val session = RevealSession(scene())
        session.restorePlaced(setOf(1, 99))
        assertEquals(listOf(1), session.placedIds)
        assertEquals(false, session.isComplete)
    }

    @Test
    fun aSecondDragDoesNotStealThePiece() {
        val session = RevealSession(scene())
        session.startDrag(2)
        session.startDrag(1)
        assertEquals(2, session.draggingId)
    }

    @Test
    fun homeFollowsPanAndDisplayScale() {
        val session = RevealSession(scene())
        val meadow = session.pieces.first()
        val panned = session.homeTopLeftInRoot(meadow, Offset(-300f, 50f), imageWidthPx = 2000f)
        assertEquals(-300f + 100f * 2f, panned.x, 0.01f)
        assertEquals(50f + 200f * 2f, panned.y, 0.01f)
    }

    @Test
    fun grabPointStaysUnderTheFingerWhenThePieceGrows() {
        val finger = Offset(400f, 900f)
        val fraction = Offset(0.25f, 0.8f)
        val icon = anchoredTopLeft(finger, fraction, widthPx = 80f, heightPx = 48f)
        val full = anchoredTopLeft(finger, fraction, widthPx = 1800f, heightPx = 640f)
        assertEquals(finger.x, icon.x + 0.25f * 80f, 0.01f)
        assertEquals(finger.y, icon.y + 0.8f * 48f, 0.01f)
        assertEquals(finger.x, full.x + 0.25f * 1800f, 0.01f)
        assertEquals(finger.y, full.y + 0.8f * 640f, 0.01f)
    }

    @Test
    fun aVerticalMoveClaimsThePieceAndASidewaysMoveScrolls() {
        assertEquals(StripGesture.Pending, classifyStripMove(dx = 2f, dy = 3f, slop = 12f))
        assertEquals(StripGesture.Drag, classifyStripMove(dx = 4f, dy = 20f, slop = 12f))
        assertEquals(StripGesture.Drag, classifyStripMove(dx = 4f, dy = -20f, slop = 12f))
        assertEquals(StripGesture.Scroll, classifyStripMove(dx = 20f, dy = 4f, slop = 12f))
    }

    @Test
    fun landscapeFillsHeightAndPans() {
        val fit = PhotoFit.of(scene(width = 3000, height = 2000), viewportWidthPx = 1080f, viewportHeightPx = 2000f)
        assertEquals(2000f, fit.heightPx, 0.01f)
        assertEquals(3000f, fit.widthPx, 0.01f)
        assertTrue(fit.pans(1080f))
    }

    @Test
    fun portraitFitsWithoutPanning() {
        val wide = PhotoFit.of(scene(width = 1606, height = 1920), viewportWidthPx = 1080f, viewportHeightPx = 2000f)
        assertEquals(1080f, wide.widthPx, 0.01f)
        assertEquals(1080f * 1920f / 1606f, wide.heightPx, 0.5f)
        assertFalse(wide.pans(1080f))

        val tall = PhotoFit.of(scene(width = 1000, height = 3000), viewportWidthPx = 1080f, viewportHeightPx = 2000f)
        assertEquals(2000f, tall.heightPx, 0.5f)
        assertFalse(tall.pans(1080f))
    }

    @Test
    fun containedFitShowsTheWholeLandscapePhoto() {
        val scene = scene(width = 3000, height = 2000)
        val fit = PhotoFit.contained(scene, viewportWidthPx = 1080f, viewportHeightPx = 2000f)
        assertEquals(1080f, fit.widthPx, 0.01f)
        assertEquals(720f, fit.heightPx, 0.01f)
        assertFalse(fit.pans(1080f))
    }

    @Test
    fun lensPullbackKeepsTheViewCenterUntilThePhotoFits() {
        val play = PhotoFit(widthPx = 3000f, heightPx = 2000f)
        val contain = PhotoFit(widthPx = 1080f, heightPx = 720f)
        val start = lensFrame(play, contain, viewportWidthPx = 1080f, startScrollPx = 960f, t = 0f)
        assertEquals(3000f, start.fit.widthPx, 0.01f)
        assertEquals(960f, start.scrollPx, 0.01f)

        val end = lensFrame(play, contain, viewportWidthPx = 1080f, startScrollPx = 960f, t = 1f)
        assertEquals(1080f, end.fit.widthPx, 0.01f)
        assertEquals(0f, end.scrollPx, 0.01f)
        assertTrue(end.fit.heightPx <= 2000f)
    }

    @Test
    fun pinchCannotGoSmallerThanTheWholePhoto() {
        assertEquals(1f, pinchScale(current = 1f, zoom = 0.4f, maxScale = 3f), 0.01f)
        assertEquals(3f, pinchScale(current = 2.5f, zoom = 2f, maxScale = 3f), 0.01f)
    }

    @Test
    fun aFilledPortraitOpensABandByShrinking() {
        val band = settledBand(containHeightPx = 2000f, viewportHeightPx = 2000f, minBandPx = 168f, maxBandPx = 300f)
        assertEquals(BandMode.Shrink, band.mode)
        assertEquals(168f, band.bandPx, 0.01f)
    }

    @Test
    fun aLandscapeLetterboxHoldsTheBandWithoutShrinking() {
        val band = settledBand(containHeightPx = 720f, viewportHeightPx = 2000f, minBandPx = 168f, maxBandPx = 300f)
        assertEquals(BandMode.Overlay, band.mode)
        assertEquals(300f, band.bandPx, 0.01f)
    }

    private fun scene(width: Int = 1000, height: Int = 500): RevealScene = RevealScene(
        id = "mountain",
        title = "Mountain",
        width = width,
        height = height,
        plateFile = "plate.webp",
        aliveFile = "alive.webp",
        coverFile = "cover.webp",
        liftPad = 40,
        pieces = listOf(
            piece(id = 2, label = "river", bbox = LayerBBox(400, 100, 600, 250)),
            piece(id = 1, label = "meadow", bbox = LayerBBox(100, 200, 300, 400)),
        ),
    )

    private fun piece(id: Int, label: String, bbox: LayerBBox) = RevealPiece(
        id = id,
        order = id,
        label = label,
        cropFile = "crop/piece_0$id.webp",
        liftFile = "lift/piece_0$id.webp",
        iconFile = "icon/piece_0$id.webp",
        bbox = bbox,
    )

    private class RecordingFeedback : RevealFeedback {
        val lifted = mutableListOf<Int>()
        val locked = mutableListOf<Int>()
        var aliveCount = 0
        override fun onLift(pieceId: Int) {
            lifted += pieceId
        }

        override fun onCorrectRelease(pieceId: Int) {
            locked += pieceId
        }

        override fun onSceneAlive() {
            aliveCount++
        }
    }
}
