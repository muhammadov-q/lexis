package org.example.project.feature.camera.presentation.helpers

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PhotoCropTest {
    private val area = CropArea(left = 0.2f, top = 0.2f, width = 0.4f, height = 0.4f)

    @Test
    fun aDragInsideMovesTheAreaAndKeepsItOnThePhoto() {
        assertEquals(CropEdges.Move, area.edgesAt(0.4f, 0.4f, 0.02f, 0.02f))

        val moved = area.dragged(CropEdges.Move, dx = 0.9f, dy = -0.9f)

        assertNear(CropArea(left = 0.6f, top = 0f, width = 0.4f, height = 0.4f), moved)
    }

    @Test
    fun aDragOnACornerMovesItsTwoEdges() {
        val corner = area.edgesAt(0.61f, 0.19f, 0.02f, 0.02f)
        assertEquals(CropEdges(top = true, right = true), corner)

        val resized = area.dragged(corner!!, dx = 0.1f, dy = -0.1f)

        assertNear(CropArea(left = 0.2f, top = 0.1f, width = 0.5f, height = 0.5f), resized)
    }

    @Test
    fun anEdgeCannotCrossTheOtherSide() {
        val resized = area.dragged(CropEdges(left = true), dx = 0.9f, dy = 0f)

        assertNear(CropArea.MIN_SIZE, resized.width)
        assertNear(0.6f, resized.right)
    }

    @Test
    fun aDragOutsideTheAreaDoesNothing() {
        assertNull(area.edgesAt(0.9f, 0.9f, 0.02f, 0.02f))
    }

    @Test
    fun theAreaBecomesWholePixelsOnThePhoto() {
        assertEquals(PixelRect(x = 40, y = 30, width = 80, height = 60), area.toPixels(200, 150))
        assertEquals(PixelRect(x = 9, y = 9, width = 1, height = 1), CropArea(1f, 1f, 0f, 0f).toPixels(10, 10))
    }

    private fun assertNear(expected: CropArea, actual: CropArea) {
        assertNear(expected.left, actual.left)
        assertNear(expected.top, actual.top)
        assertNear(expected.width, actual.width)
        assertNear(expected.height, actual.height)
    }

    private fun assertNear(expected: Float, actual: Float) {
        assertTrue(kotlin.math.abs(expected - actual) < 0.0001f, "expected $expected but was $actual")
    }
}
