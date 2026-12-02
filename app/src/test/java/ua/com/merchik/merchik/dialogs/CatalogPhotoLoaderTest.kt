package ua.com.merchik.merchik.dialogs

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import ua.com.merchik.merchik.data.Database.Room.Planogram.PlanogrammSDB
import ua.com.merchik.merchik.data.Database.Room.SamplePhotoSDB
import ua.com.merchik.merchik.data.RealmModels.StackPhotoDB

class CatalogPhotoLoaderTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun usesServerPhotoNotTheCatalogRowId() {
        assertEquals("17", CatalogPhotoLoader.id(SamplePhotoSDB().apply { id = 81; photoId = 17 }))
        assertEquals("17", CatalogPhotoLoader.id(PlanogrammSDB().apply { id = 82; photoId = 17 }))
        for (shelf in listOf(10, 20)) {
            val row = StackPhotoDB().apply { id = -shelf; showcaseId = shelf; photoServerId = "17" }
            assertEquals("17", CatalogPhotoLoader.id(row))
            assertEquals(-shelf, row.id)
        }
    }

    @Test fun ignoresNoPhotoRowsAndOrdinaryVisitPhotos() {
        assertNull(CatalogPhotoLoader.id(SamplePhotoSDB().apply { photoId = null }))
        assertNull(CatalogPhotoLoader.id(PlanogrammSDB().apply { photoId = 0 }))
        assertNull(CatalogPhotoLoader.id(StackPhotoDB().apply { id = 4; showcaseId = 12; photoServerId = "17" }))
    }

    @Test fun onlyReportScreensOptIntoServerBackedStackPhotos() {
        val row = StackPhotoDB().apply { id = 4; photoServerId = "17" }
        assertNull(CatalogPhotoLoader.id(row))
        assertEquals("17", CatalogPhotoLoader.id(row, reportPhotos = true))
        row.id = -9 // An entry from dynamic_photo without local metadata.
        assertEquals("17", CatalogPhotoLoader.id(row, reportPhotos = true))
        for (invalid in listOf(null, "", "0", "-7", "null")) {
            row.photoServerId = invalid
            assertNull(CatalogPhotoLoader.id(row, reportPhotos = true))
        }
    }

    @Test fun missingOrEmptyFileIsNotCachedAndThumbnailIsNotAnOriginal() {
        val file = folder.newFile()
        val photo = StackPhotoDB().apply { photo_num = file.path; photo_size = "Full" }
        assertFalse(CatalogPhotoLoader.canDisplay(photo, false))
        file.writeBytes(byteArrayOf(1))
        assertTrue(CatalogPhotoLoader.canDisplay(photo, true))
        photo.photo_size = "Small"
        assertTrue(CatalogPhotoLoader.canDisplay(photo, false))
        assertFalse(CatalogPhotoLoader.canDisplay(photo, true))
        assertTrue(file.delete())
        assertFalse(CatalogPhotoLoader.canDisplay(photo, false))
    }
}
