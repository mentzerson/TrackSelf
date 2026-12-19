package com.trackself.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoStorageTest {

    @Test
    fun acceptsNormalPhotoFileNames() {
        assertTrue(PhotoStorage.isSafePhotoFileName("front_1734567890_abc123.jpg"))
        assertTrue(PhotoStorage.isSafePhotoFileName("side_1.png"))
        assertTrue(PhotoStorage.isSafePhotoFileName("back.jpg"))
    }

    @Test
    fun rejectsTraversalAndInvalidPhotoFileNames() {
        assertFalse(PhotoStorage.isSafePhotoFileName(null))
        assertFalse(PhotoStorage.isSafePhotoFileName(""))
        assertFalse(PhotoStorage.isSafePhotoFileName("   "))
        assertFalse(PhotoStorage.isSafePhotoFileName("../databases/trackself.db"))
        assertFalse(PhotoStorage.isSafePhotoFileName("..\\databases\\trackself.db"))
        assertFalse(PhotoStorage.isSafePhotoFileName("sub/photo.jpg"))
        assertFalse(PhotoStorage.isSafePhotoFileName("sub\\photo.jpg"))
        assertFalse(PhotoStorage.isSafePhotoFileName(".."))
        assertFalse(PhotoStorage.isSafePhotoFileName("photo..jpg"))
        assertFalse(PhotoStorage.isSafePhotoFileName(" photo.jpg"))
        assertFalse(PhotoStorage.isSafePhotoFileName("photo.jpg "))
        assertFalse(PhotoStorage.isSafePhotoFileName("photo\u0000.jpg"))
    }

    @Test
    fun computeInSampleSizeScalesDownLargeImagesOnly() {
        assertEquals(1, PhotoStorage.computeInSampleSize(1200, 900, 1600))
        assertEquals(1, PhotoStorage.computeInSampleSize(3200, 2400, 1600))
        assertEquals(2, PhotoStorage.computeInSampleSize(4000, 3000, 1600))
        assertEquals(4, PhotoStorage.computeInSampleSize(8000, 6000, 1600))
        assertEquals(1, PhotoStorage.computeInSampleSize(0, 1000, 1600))
        assertEquals(1, PhotoStorage.computeInSampleSize(1000, -1, 1600))
    }
}
