package ua.com.merchik.merchik.features.main.DBViewModels

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ua.com.merchik.merchik.data.Database.Room.AchievementsSDB

class AchievementPhotoPreviewTest {
    @Test fun previewMatchesTheOrderOfBeforeAndAfterThumbnails() {
        val row = AchievementsSDB().apply {
            imgBeforeId = 101
            imgAfterId = 202
            img_before_hash = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
            img_after_hash = "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb"
        }

        assertEquals(AchievementPhotoRef("101", row.img_before_hash), row.photoForPreview(0))
        assertEquals(AchievementPhotoRef("202", row.img_after_hash), row.photoForPreview(1))
        assertNull(row.photoForPreview(2))
    }

    @Test fun localAfterPhotoDoesNotUseTheBeforePhotoId() {
        val row = AchievementsSDB().apply {
            imgBeforeId = 101
            imgAfterId = 0
            img_after_hash = "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb"
        }

        assertEquals(AchievementPhotoRef(null, row.img_after_hash), row.photoForPreview(1))
        assertEquals(AchievementPhotoRef("101", null), row.photoForPreview(0))
    }
}
