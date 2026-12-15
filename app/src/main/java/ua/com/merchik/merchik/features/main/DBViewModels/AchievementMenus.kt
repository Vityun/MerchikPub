package ua.com.merchik.merchik.features.main.DBViewModels

import ua.com.merchik.merchik.dataLayer.model.ContextMenuHeaderUi
import ua.com.merchik.merchik.dataLayer.model.ContextMenuPayload
import ua.com.merchik.merchik.dataLayer.model.ContextMenuPresets
import ua.com.merchik.merchik.dataLayer.model.ContextMenuUiState
import ua.com.merchik.merchik.dataLayer.model.DataItemUI

internal object AchievementMenus {
    const val CREATE = "achievement_create"
    const val IMPROVE = "achievement_improve"

    private val actions = listOf(
        ContextMenuPresets.Add.copy(actionId = CREATE).toEntry(title = "Створити нове досягнення", enabled = true),
        ContextMenuPresets.Edit.copy(actionId = IMPROVE).toEntry(title = "Покращити досягнення (створити ДІНДОС)")
    )

    fun forItem(item: DataItemUI, grouped: Boolean, hasSelection: Boolean) = ContextMenuUiState(
        payload = ContextMenuPayload(listOf(item)),
        header = ContextMenuHeaderUi(title = "Оберіть дію для досягнення"),
        entries = ContextMenuPresets.listItemEntries(
            primary = listOf(ContextMenuPresets.Open.toEntry()),
            selection = listOf(
                ContextMenuPresets.Mark.toEntry(enabled = !item.selected),
                ContextMenuPresets.Unmark.toEntry(enabled = item.selected),
                ContextMenuPresets.UnmarkAll.toEntry(enabled = hasSelection)
            ),
            grouped = grouped,
            actions = ContextMenuPresets.chooseActionMenu("achievement_actions", actions)
        )
    )

    fun forActions(item: DataItemUI) = ContextMenuPresets.chooseActionDialog(ContextMenuPayload(listOf(item)), actions)
}
