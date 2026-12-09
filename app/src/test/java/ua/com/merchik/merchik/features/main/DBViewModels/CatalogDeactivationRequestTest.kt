package ua.com.merchik.merchik.features.main.DBViewModels

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.com.merchik.merchik.data.Database.Room.Planogram.PlanogrammSDB
import ua.com.merchik.merchik.data.Database.Room.Planogram.PlanogrammVizitShowcaseSDB
import ua.com.merchik.merchik.data.Database.Room.SamplePhotoSDB
import ua.com.merchik.merchik.data.RealmModels.TovarDB
import ua.com.merchik.merchik.data.RealmModels.WpDataDB
import ua.com.merchik.merchik.dataLayer.ContextUI
import ua.com.merchik.merchik.dataLayer.model.ContextMenuActionIds
import ua.com.merchik.merchik.dataLayer.model.ContextMenuEntry
import ua.com.merchik.merchik.dataLayer.model.ContextMenuPayload
import ua.com.merchik.merchik.dataLayer.model.DataItemUI
import ua.com.merchik.merchik.features.main.Main.OPEN_CATALOG_IMAGE
import ua.com.merchik.merchik.features.main.Main.imageMenu

class CatalogDeactivationRequestTest {
    private fun visit() = WpDataDB().apply {
        code_dad2 = 1234567890123456789L
        addr_id = 34
        theme_id = 998
        user_id = 71
        client_id = "0019"
    }

    @Test fun requiresARealPlanogramNotThePhotoOrFooter() {
        val plan = PlanogrammSDB().apply { id = 895; nm = "Стелаж"; photoId = 445566L }
        val request = CatalogDeactivationRequest.forPlanogram(plan)!!
        assertEquals(895L, request.id)
        assertEquals("445566", request.photoId)
        plan.id = -999
        assertNull(CatalogDeactivationRequest.forPlanogram(plan))
        plan.id = 0
        assertNull(CatalogDeactivationRequest.forPlanogram(plan))
    }

    @Test fun planogramStatusAndPhotoAreSeparateRequestsForTheSamePlan() {
        val target = CatalogDeactivationRequest(DeactivationKind.PLANOGRAM, 895, "Стелаж", "445566")
        val status = target.requestForAction(ContextMenuActionIds.PLANOGRAM_NOT_ACTUAL)!!
        val image = target.requestForAction(ContextMenuActionIds.PLANOGRAM_PHOTO_OUTDATED)!!
        val statusRow = status.logRow(visit(), "Стелаж замінили", 7, 1234, 71, null)
        val photoRow = image.logRow(visit(), "Фото вже застаріле", 8, 1234, 71, null)
        assertEquals(1427, statusRow.tp.toInt())
        assertEquals(1428, photoRow.tp.toInt())
        assertEquals(895L, statusRow.obj_id.toLong())
        assertEquals(895L, photoRow.obj_id.toLong())
        assertEquals("1234567890123456789", photoRow.obj_id2)
        assertTrue(photoRow.comments.contains("Фото планограммы: 445566"))
        assertTrue(photoRow.comments.contains("замену фото"))
        assertFalse(photoRow.comments.contains("удаление"))
        assertNull(photoRow.dt)
        assertNull(target.requestForAction(ContextMenuActionIds.SHOWCASE_PHOTO_OUTDATED))
        assertThrows(IllegalArgumentException::class.java) {
            status.logRow(null, "Стелаж замінили", 7, 1234, 71, null)
        }
    }

    @Test fun visitImageTargetsThePressedCatalogObjectNotTheVisitRowOrReportPhoto() {
        val row = PlanogrammVizitShowcaseSDB().apply {
            id = 900
            planogram_id = 895
            planogram_photo_id = 71
            showcase_id = 65753
            showcase_photo_id = 72
            photo_do_id = 73
        }
        assertEquals(CatalogDeactivationRequest(DeactivationKind.PLANOGRAM, 895, "", "71"),
            CatalogDeactivationRequest.forVisitImage(row, 0))
        assertEquals(CatalogDeactivationRequest(DeactivationKind.SHOWCASE, 65753, "", "72"),
            CatalogDeactivationRequest.forVisitImage(row, 1))
        assertNull(CatalogDeactivationRequest.forVisitImage(row, 2))
        row.showcase_id = 0
        assertNull(CatalogDeactivationRequest.forVisitImage(row, 1))
        row.planogram_photo_id = null
        assertEquals("", CatalogDeactivationRequest.forVisitImage(row, 0)?.photoId)
    }

    @Test fun imageMenuSeparatesStatusAndPhotoActionsAndDisablesUnavailablePhotos() {
        val row = PlanogrammVizitShowcaseSDB().apply { id = 900 }
        val item = DataItemUI(rawObj = listOf(row), rawFields = emptyList(), fields = emptyList(),
            selected = false, stableId = 900L)
        val kinds = listOf(
            DeactivationKind.PLANOGRAM to DeactivationKind.PLANOGRAM_PHOTO,
            DeactivationKind.SHOWCASE to DeactivationKind.SHOWCASE_PHOTO
        )
        for ((index, pair) in kinds.withIndex()) {
            val (kind, photoKind) = pair
            val target = CatalogDeactivationRequest(kind, 895, "", "71")
            val menu = target.imageMenu(item, index, hasVisit = true)
            assertEquals(index, menu.payload.imageIndex)
            assertEquals(item, menu.payload.firstItem)
            val open = menu.entries.first() as ContextMenuEntry.Action
            assertEquals(OPEN_CATALOG_IMAGE, open.actionId)
            assertEquals(true, open.enabled)
            val actions = menu.entries.filterIsInstance<ContextMenuEntry.Submenu>().single()
                .items.filterIsInstance<ContextMenuEntry.Action>()
            assertEquals(listOf(kind.actionId, photoKind.actionId, ContextMenuActionIds.CLOSE), actions.map { it.actionId })
            assertTrue(actions[1].enabled)
            val noVisit = target.copy(photoId = "").imageMenu(item, index, hasVisit = false)
            assertEquals(false, (noVisit.entries.first() as ContextMenuEntry.Action).enabled)
            val noVisitActions = noVisit.entries.filterIsInstance<ContextMenuEntry.Submenu>().single()
                .items.filterIsInstance<ContextMenuEntry.Action>()
            assertEquals(listOf(photoKind.actionId, ContextMenuActionIds.CLOSE), noVisitActions.map { it.actionId })
            assertFalse(noVisitActions[0].enabled)
            assertNull(target.copy(photoId = "").requestForAction(photoKind.actionId))
        }
    }

    @Test fun productPhotoHasItsOwnViewerAndActionsEvenOutsideAVisit() {
        val product = TovarDB().apply { setiD("797131"); nm = "HAVIT"; photoId = "41552" }
        val item = DataItemUI(rawObj = listOf(product), rawFields = emptyList(), fields = emptyList(),
            selected = false, stableId = 99L)
        val target = CatalogDeactivationRequest.forProductPhoto(product)!!
        assertEquals(CatalogDeactivationRequest(DeactivationKind.PRODUCT_PHOTO, 797131, "HAVIT", "41552"), target)
        for (hasVisit in listOf(false, true)) {
            val menu = target.imageMenu(item, 0, hasVisit)
            assertEquals(item, menu.payload.firstItem)
            assertEquals(0, menu.payload.imageIndex)
            val open = menu.entries.first() as ContextMenuEntry.Action
            assertEquals(ContextMenuActionIds.TOVAR_VIEW_PHOTO, open.actionId)
            assertEquals("Просмотреть фото", open.title)
            assertTrue(open.enabled)
            val actions = menu.entries.filterIsInstance<ContextMenuEntry.Submenu>().single()
                .items.filterIsInstance<ContextMenuEntry.Action>()
            assertEquals(listOf(ContextMenuActionIds.TOVAR_TAKE_PHOTO, ContextMenuActionIds.TOVAR_PHOTO_OUTDATED,
                ContextMenuActionIds.CLOSE), actions.map { it.actionId })
            assertEquals("Изготовить фото товара", actions[0].title)
            assertFalse(actions[0].enabled)
            assertEquals("Фото товара устарело", actions[1].title)
            assertTrue(actions[1].enabled)
        }
        val row = target.logRow(null, "На фото старая упаковка", 7, 1234, 71, null)
        assertEquals(1430, row.tp.toInt())
        assertEquals(797131L, row.obj_id.toLong())
        assertTrue(row.comments.contains("Фото товара: 41552"))
        assertNull(target.requestForAction(ContextMenuActionIds.TOVAR_TAKE_PHOTO))
    }

    @Test fun productPreviewCanResolvePhotoByProductIdButNeverTargetsAnInvalidProduct() {
        val product = TovarDB().apply { setiD("42"); photoId = "0" }
        val item = DataItemUI(rawObj = listOf(product), rawFields = emptyList(), fields = emptyList(),
            selected = false, stableId = 99L)
        val target = CatalogDeactivationRequest.forProductPhoto(product)!!
        assertEquals("", target.photoId)
        assertTrue((target.imageMenu(item, 0, false).entries.first() as ContextMenuEntry.Action).enabled)
        product.setiD("-999")
        assertNull(CatalogDeactivationRequest.forProductPhoto(product))
    }

    private fun productItem(id: String, photo: String, selected: Boolean = false): DataItemUI {
        val product = TovarDB().apply { setiD(id); photoId = photo }
        return DataItemUI(rawObj = listOf(product), rawFields = emptyList(), fields = emptyList(),
            selected = selected, stableId = id.toLong())
    }

    @Test fun productOptionsPlaceTheSamePhotoActionsBetweenTheDividerAndClear() {
        val item = productItem("42", "41552")
        val payload = ContextMenuPayload(listOf(item))
        val footer = payload.productServiceFooter(ContextUI.TOVAR_FROM_TOVAR_TABS)
        assertTrue(footer.first() is ContextMenuEntry.Divider)
        val actions = footer.drop(1).map { it as ContextMenuEntry.Action }
        assertEquals(listOf(ContextMenuActionIds.TOVAR_TAKE_PHOTO, ContextMenuActionIds.TOVAR_PHOTO_OUTDATED,
            ContextMenuActionIds.TOVAR_CLEAR_DATA), actions.map { it.actionId })
        val imageActions = CatalogDeactivationRequest.forProductPhoto(item.rawObj.single() as TovarDB)!!
            .actionsMenu(hasVisit = true)!!.items.filterIsInstance<ContextMenuEntry.Action>()
        assertEquals(imageActions.take(2), actions.take(2))
        assertFalse(actions.first().enabled)
        assertTrue(actions[1].enabled)
        assertTrue(payload.productServiceFooter(ContextUI.TOVAR_FROM_OPTION_175121).isEmpty())
    }

    @Test fun outdatedPhotoInProductOptionsRequiresOneTargetWithItsOwnCatalogPhoto() {
        fun enabled(vararg items: DataItemUI) = ContextMenuPayload(items.toList())
            .productServiceFooter(ContextUI.TOVAR_FROM_TOVAR_TABS).filterIsInstance<ContextMenuEntry.Action>()
            .single { it.actionId == ContextMenuActionIds.TOVAR_PHOTO_OUTDATED }.enabled
        val withPhoto = productItem("42", "41552")
        val withoutPhoto = productItem("43", "0")
        assertFalse(enabled(withoutPhoto))
        assertFalse(enabled(productItem("-999", "41552")))
        assertFalse(enabled(withPhoto, withoutPhoto))
        assertFalse(enabled(withPhoto.copy(selected = true), withoutPhoto.copy(selected = true)))
        assertFalse(enabled(withPhoto, withoutPhoto.copy(selected = true)))
        assertTrue(enabled(withoutPhoto, withPhoto.copy(selected = true)))
    }

    @Test fun showcaseKeepsExistingUploadFieldsAndReason() {
        val request = CatalogDeactivationRequest(DeactivationKind.SHOWCASE, 65753, "Молоко", "345")
        val row = request.logRow(visit(), "  Вітрину замінили  ", 5, 1000, 0, null)
        assertEquals(1403, row.tp.toInt())
        assertEquals(65753L, row.obj_id.toLong())
        assertEquals("1234567890123456789", row.obj_id2)
        assertEquals("998", row.obj_id2_theme_id)
        assertEquals(34, row.addr_id.toInt())
        assertEquals("0019", row.client_id)
        assertEquals(71, row.author.toInt())
        assertNull(row.dt)
        assertEquals("Витрина не актуальна. Заявка на удаление витрины из списка актуальных." +
            " Витрина: №65753 Молоко. Фото витрины: 345. Визит: 1234567890123456789" +
            " | Комментарий пользователя: Вітрину замінили", row.comments)
        assertThrows(IllegalArgumentException::class.java) {
            request.logRow(visit(), "  коротко  ", 5, 1000, 0, null)
        }
        val photoRow = request.requestForAction(ContextMenuActionIds.SHOWCASE_PHOTO_OUTDATED)!!
            .logRow(visit(), "Фото вітрини застаріло", 6, 1000, 0, null)
        assertEquals(1429, photoRow.tp.toInt())
        assertEquals(65753L, photoRow.obj_id.toLong())
        assertEquals(row.obj_id2, photoRow.obj_id2)
        assertTrue(photoRow.comments.contains("Фото витрины: 345"))
    }

    @Test fun sampleComplaintUsesSampleRecordAndCanBeQueuedWithoutAVisit() {
        val sample = SamplePhotoSDB().apply { id = 302; id1c = 78; photoId = 6039; nm = "Зразок" }
        val target = CatalogDeactivationRequest.forSamplePhoto(sample)!!
        val action = target.actionsMenu(hasVisit = false)!!.items.first() as ContextMenuEntry.Action
        assertEquals(ContextMenuActionIds.SAMPLE_PHOTO_OUTDATED, action.actionId)
        assertTrue(action.enabled)
        val request = target.requestForAction(action.actionId)!!
        val row = request.logRow(null, "На зразку застаріла інформація", 9, 1234, 71, "session")
        assertEquals(1431, row.tp.toInt())
        assertEquals(302L, row.obj_id.toLong())
        assertTrue(row.comments.contains("Фото образца: 6039"))
        assertEquals(71, row.author.toInt())
        assertNull(row.obj_id2)
        assertNull(row.obj_id2_theme_id)
        assertNull(row.addr_id)
        assertNull(row.client_id)
        assertNull(row.dt)
    }
}
