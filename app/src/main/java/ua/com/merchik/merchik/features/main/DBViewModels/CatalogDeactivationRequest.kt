package ua.com.merchik.merchik.features.main.DBViewModels

import MessageDialogData
import android.content.Context
import android.widget.Toast
import ua.com.merchik.merchik.Globals
import ua.com.merchik.merchik.R
import ua.com.merchik.merchik.data.Database.Room.Planogram.PlanogrammSDB
import ua.com.merchik.merchik.data.Database.Room.Planogram.PlanogrammVizitShowcaseSDB
import ua.com.merchik.merchik.data.Database.Room.SamplePhotoSDB
import ua.com.merchik.merchik.data.RealmModels.LogDB
import ua.com.merchik.merchik.data.RealmModels.TovarDB
import ua.com.merchik.merchik.data.RealmModels.WpDataDB
import ua.com.merchik.merchik.dataLayer.model.ContextMenuActionIds
import ua.com.merchik.merchik.dataLayer.model.ContextMenuEntry
import ua.com.merchik.merchik.dataLayer.model.ContextMenuPresets
import ua.com.merchik.merchik.dataLayer.model.MenuLeading
import ua.com.merchik.merchik.dataLayer.model.SubmenuPresentation
import ua.com.merchik.merchik.database.realm.RealmManager
import ua.com.merchik.merchik.dialogs.DialogData
import ua.com.merchik.merchik.dialogs.features.dialogMessage.DialogStatus

internal enum class DeactivationKind(
    val theme: Int, val actionId: String, val label: String, val genitive: String,
    val actionTitle: String = "Позначити як не актуальну",
    val replacesPhoto: Boolean = false
) {
    SHOWCASE(1403, ContextMenuActionIds.SHOWCASE_NOT_ACTUAL, "Витрина", "витрины"),
    PLANOGRAM(1427, ContextMenuActionIds.PLANOGRAM_NOT_ACTUAL, "Планограмма", "планограммы", "Планограма неактуальна"),
    PLANOGRAM_PHOTO(1428, ContextMenuActionIds.PLANOGRAM_PHOTO_OUTDATED, "Планограмма", "планограммы",
        "Фото планограми застаріло", replacesPhoto = true),
    SHOWCASE_PHOTO(1429, ContextMenuActionIds.SHOWCASE_PHOTO_OUTDATED, "Витрина", "витрины",
        "Фото вітрини застаріло", replacesPhoto = true),
    PRODUCT_PHOTO(1430, ContextMenuActionIds.TOVAR_PHOTO_OUTDATED, "Товар", "товара",
        "Фото товара устарело", replacesPhoto = true),
    SAMPLE_PHOTO(1431, ContextMenuActionIds.SAMPLE_PHOTO_OUTDATED, "Образец", "образца",
        "Зразок неактуальний", replacesPhoto = true);

    fun menuAction(enabled: Boolean = true) =
        ContextMenuEntry.Action(actionId, actionId, actionTitle, MenuLeading.DrawableIcon(R.drawable.ic_hide), enabled = enabled)

    fun actionsMenu(actions: List<ContextMenuEntry.Action> = listOf(menuAction())) = ContextMenuEntry.Submenu(
        id = "${actionId}_actions", title = "Обрати дію", leading = MenuLeading.DrawableIcon(R.drawable.ic_21),
        items = actions + listOf(
            ContextMenuEntry.Divider("${actionId}_divider"),
            ContextMenuPresets.Close.toEntry(id = "${actionId}_close")
        ),
        presentation = SubmenuPresentation.OVERLAY
    )
}

internal data class CatalogDeactivationRequest(
    val kind: DeactivationKind, val id: Long, val name: String, val photoId: String
) {
    companion object {
        private const val MIN_REASON = 10

        fun forProductPhoto(product: TovarDB): CatalogDeactivationRequest? {
            val id = product.getiD()?.toIntOrNull()?.takeIf { it > 0 } ?: return null
            return CatalogDeactivationRequest(DeactivationKind.PRODUCT_PHOTO, id.toLong(), product.nm.orEmpty(),
                product.photoId?.toLongOrNull()?.takeIf { it > 0 }?.toString().orEmpty())
        }

        fun productPhotoActions(hasPhoto: Boolean) = listOf(
            ContextMenuEntry.Action(ContextMenuActionIds.TOVAR_TAKE_PHOTO, ContextMenuActionIds.TOVAR_TAKE_PHOTO,
                "Изготовить фото товара", MenuLeading.DrawableIcon(android.R.drawable.ic_menu_camera), enabled = false),
            DeactivationKind.PRODUCT_PHOTO.menuAction(enabled = hasPhoto)
        )

        fun forPlanogram(plan: PlanogrammSDB): CatalogDeactivationRequest? {
            val id = plan.id?.takeIf { it > 0 } ?: return null
            return CatalogDeactivationRequest(DeactivationKind.PLANOGRAM, id.toLong(), plan.nm.orEmpty(),
                plan.photoId?.takeIf { it > 0 }?.toString().orEmpty())
        }

        fun forSamplePhoto(sample: SamplePhotoSDB): CatalogDeactivationRequest? {
            val id = sample.id?.takeIf { it > 0 } ?: return null
            return CatalogDeactivationRequest(DeactivationKind.SAMPLE_PHOTO, id.toLong(), sample.nm.orEmpty(),
                sample.photoId?.takeIf { it > 0 }?.toString().orEmpty())
        }

        fun forVisitImage(row: PlanogrammVizitShowcaseSDB, index: Int): CatalogDeactivationRequest? {
            val (kind, objectId, photoId) = when (index) {
                0 -> Triple(DeactivationKind.PLANOGRAM, row.planogram_id, row.planogram_photo_id)
                1 -> Triple(DeactivationKind.SHOWCASE, row.showcase_id, row.showcase_photo_id)
                else -> return null
            }
            val id = objectId?.takeIf { it > 0 } ?: return null
            return CatalogDeactivationRequest(kind, id.toLong(), "", photoId?.takeIf { it > 0 }?.toString().orEmpty())
        }
    }

    val hasPhoto: Boolean get() = (photoId.toLongOrNull() ?: 0) > 0

    private val requestKinds: List<DeactivationKind>
        get() = when (kind) {
            DeactivationKind.PLANOGRAM -> listOf(kind, DeactivationKind.PLANOGRAM_PHOTO)
            DeactivationKind.SHOWCASE -> listOf(kind, DeactivationKind.SHOWCASE_PHOTO)
            else -> listOf(kind)
        }

    fun requestForAction(actionId: String): CatalogDeactivationRequest? =
        requestKinds.firstOrNull { it.actionId == actionId && (!it.replacesPhoto || hasPhoto) }
            ?.let { copy(kind = it) }

    fun actionsMenu(hasVisit: Boolean): ContextMenuEntry.Submenu? {
        if (kind == DeactivationKind.PRODUCT_PHOTO) return kind.actionsMenu(productPhotoActions(hasPhoto))
        val actions = buildList {
            for (requestKind in requestKinds) {
                if (requestKind.replacesPhoto || hasVisit) {
                    add(requestKind.menuAction(enabled = !requestKind.replacesPhoto || hasPhoto))
                }
            }
        }
        return actions.takeIf { it.isNotEmpty() }?.let(kind::actionsMenu)
    }

    private val dialogTitle get() = if (kind.replacesPhoto) kind.actionTitle else "Пометить как не актуальную"

    private fun canSubmit(hasVisit: Boolean): Boolean =
        id > 0 && if (kind.replacesPhoto) hasPhoto else hasVisit

    fun logRow(wp: WpDataDB?, reason: String, rowId: Int, now: Long, author: Int, session: String?): LogDB {
        val visit = wp?.takeIf { it.code_dad2 > 0 }
        val comment = reason.trim()
        require(canSubmit(visit != null) && comment.length >= MIN_REASON)
        val text = buildString {
            if (kind.replacesPhoto) append("Заявка на замену фото ${kind.genitive}.")
            else append("${kind.label} не актуальна. Заявка на удаление ${kind.genitive} из списка актуальных.")
            append(" ${kind.label}: №$id")
            if (name.isNotBlank()) append(" $name")
            if (hasPhoto) append(". Фото ${kind.genitive}: $photoId")
            if (visit != null) append(". Визит: ${visit.code_dad2}")
            append(" | Комментарий пользователя: $comment")
        }
        return LogDB(rowId, now, text, kind.theme, visit?.client_id, visit?.addr_id, id, author.takeIf { it > 0 } ?: visit?.user_id,
            null, session, visit?.dt?.toString(), visit?.code_dad2?.toString(), visit?.theme_id?.toString())
    }

    fun show(context: Context, visit: () -> WpDataDB?, message: (MessageDialogData) -> Unit) {
        val wp = visit()
        if (!canSubmit(wp != null && wp.code_dad2 > 0)) {
            Toast.makeText(context, "Не вдалося визначити запис або відвідування для заявки.", Toast.LENGTH_LONG).show()
            return
        }
        message(MessageDialogData(
            title = dialogTitle, subTitle = "Поданная заявка будет обработана на протяжении нескольких дней.",
            message = if (kind.replacesPhoto) "Подать заявку на замену фото ${kind.genitive} №$id?"
                else "Подать заявку на удаление текущей ${kind.genitive} №$id из списка актуальных?",
            status = DialogStatus.NORMAL, positivText = "Да", cancelText = "Нет",
            onButtonOkClicked = { showReason(context, wp, message) }
        ))
    }

    private fun showReason(context: Context, wp: WpDataDB?, message: (MessageDialogData) -> Unit) {
        val dialog = DialogData(context)
        dialog.setTitle(dialogTitle)
        dialog.setText("Укажите причину: ${kind.label} №$id $name")
        dialog.setOperation(DialogData.Operations.TEXT, "", null, null)
        dialog.setOkNotClose("Сохранить") {
            val reason = dialog.operationResult.orEmpty().trim()
            if (reason.length < MIN_REASON) {
                Toast.makeText(context, "Введите причину минимум $MIN_REASON символов", Toast.LENGTH_LONG).show()
                return@setOkNotClose
            }
            try {
                val row = logRow(wp, reason, RealmManager.getLastIdLogDB() + 1, System.currentTimeMillis() / 1000,
                    Globals.getCurrentUserId(), Globals.session)
                RealmManager.setRowToLog(listOf(row))
            } catch (e: Exception) {
                Globals.writeToMLOG("ERROR", "CatalogDeactivationRequest", "kind=$kind, id=$id, dad2=${wp?.code_dad2}: $e")
                Toast.makeText(context, "Не удалось сохранить заявку. Попробуйте еще раз.", Toast.LENGTH_LONG).show()
                return@setOkNotClose
            }
            Globals.writeToMLOG("INFO", "CatalogDeactivationRequest",
                "Created LogDB theme=${kind.theme}, kind=$kind, id=$id, photoId=$photoId, codeDad2=${wp?.code_dad2}")
            dialog.dismiss()
            message(MessageDialogData(title = dialogTitle, subTitle = null, status = DialogStatus.NORMAL,
                message = "Заявка сохранена и будет передана при обмене.",
                positivText = "Ок"))
        }
        dialog.setCancel("Отмена", dialog::dismiss)
        dialog.setClose(dialog::dismiss)
        dialog.show()
    }
}
