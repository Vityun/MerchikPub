package ua.com.merchik.merchik.features.main

import com.google.gson.GsonBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.com.merchik.merchik.data.Database.Room.AchievementsSDB
import ua.com.merchik.merchik.dataLayer.ContextUI
import java.time.LocalDateTime
import java.time.ZoneId

class AchievementsDisplayFieldsTest {
    @Test fun modelOffersOnlyFieldsWithTitlesAndOneDate() {
        val modelKeys = GsonBuilder().serializeNulls().create()
            .toJsonTree(AchievementsSDB()).asJsonObject.keySet() + AchievementsSDBOverride.BONUS_STATUS_KEY

        assertEquals(
            setOf("id", "dt", "addr_id", "client_id", "user_id", "theme_id", "comment_txt",
                "showcase_id", "showcase_nm", AchievementsSDBOverride.BONUS_STATUS_KEY),
            modelKeys.filter(AchievementsSDBOverride::isDisplayField).toSet()
        )
    }

    @Test fun serverTextAndLocalUnixDateHaveTheSameDisplay() {
        val timestamp = LocalDateTime.of(2026, 12, 14, 12, 30)
            .atZone(ZoneId.systemDefault()).toEpochSecond().toString()
        val textDate = "2026-12-14 12:30:00"
        val shownDate = AchievementsSDBOverride.getValueUI("dt", textDate)

        assertNotEquals(textDate, shownDate)
        assertEquals(shownDate, AchievementsSDBOverride.getValueUI("dt", timestamp))
        assertEquals(shownDate, AchievementsSDBOverride.getValueUI("dt_ut", timestamp))
    }

    @Test fun detailsTranslatesEveryModelFieldWithoutChangingTheList() {
        val modelKeys = GsonBuilder().serializeNulls().create()
            .toJsonTree(AchievementsSDB()).asJsonObject.keySet() + AchievementsSDBOverride.BONUS_STATUS_KEY
        val details = ContextUI.ACHIEVEMENT_DETAILS

        assertEquals(modelKeys, modelKeys.filter { AchievementsSDBOverride.isDisplayField(it, details) }.toSet())
        for (key in modelKeys) {
            val title = AchievementsSDBOverride.detailsFieldTitle(key, details)
            assertFalse("Missing label for $key", title.isNullOrBlank())
            assertNotEquals(key, title)
        }
        assertNotEquals(
            AchievementsSDBOverride.detailsFieldTitle("dt", details),
            AchievementsSDBOverride.detailsFieldTitle("dt_ut", details)
        )
        assertNull(AchievementsSDBOverride.detailsFieldTitle("dt_ut", ContextUI.ACHIEVEMENT))
        assertNull(AchievementsSDBOverride.detailsFieldTitle("sotr_fio", ContextUI.ACHIEVEMENT_FROM_CHAT))
    }

    @Test fun detailsHidesMissingValuesButKeepsMeaningfulZeros() {
        fun present(key: String, value: Any?) = AchievementsSDBOverride.hasDetailsFieldValue(key, value)

        for (empty in listOf(null, "", " \t", "NULL")) {
            assertFalse(present("comment_txt", empty))
        }
        assertFalse(present("ID", -1))
        assertFalse(present("img_after_id", 0))
        assertFalse(present("comment_user", "0"))
        assertFalse(present("dt_ut", 0L))
        assertFalse(present("score_dt", "0000-00-00 00:00:00"))
        assertTrue(present("id", 41))
        assertTrue(present("comment_txt", "0"))
        assertTrue(present("score", "0"))
        assertTrue(present("prem_amount", "0.00"))
        assertTrue(present("confirm_state", 0))
        assertTrue(present("dvi", 0))
    }

    @Test fun storingSettingsDoesNotFreezeTheDefaultsOfThisAchievement() {
        val defaults = mapOf("comment_txt" to false, "score" to true, "prem_reason" to false)
        fun save(previous: Map<String, Boolean>, edited: Map<String, Boolean>) =
            AchievementsSDBOverride.updateDetailsVisibilityOverrides(defaults, previous, edited)

        assertTrue(save(emptyMap(), defaults).isEmpty())

        val overrides = save(emptyMap(), defaults + mapOf("comment_txt" to true, "score" to false))
        assertEquals(mapOf("comment_txt" to true, "score" to false), overrides)

        val nextDefaults = mapOf("comment_txt" to true, "score" to false, "prem_reason" to true)
        assertEquals(overrides, AchievementsSDBOverride.updateDetailsVisibilityOverrides(nextDefaults, overrides, nextDefaults))
        assertTrue(save(overrides, defaults).isEmpty())
    }
}
