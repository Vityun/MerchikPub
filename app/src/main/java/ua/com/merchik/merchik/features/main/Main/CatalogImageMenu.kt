package ua.com.merchik.merchik.features.main.Main

import android.content.Context
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import ua.com.merchik.merchik.R
import ua.com.merchik.merchik.dataLayer.model.ContextMenuActionIds
import ua.com.merchik.merchik.dataLayer.model.ContextMenuEntry
import ua.com.merchik.merchik.dataLayer.model.ContextMenuHeaderRow
import ua.com.merchik.merchik.dataLayer.model.ContextMenuHeaderUi
import ua.com.merchik.merchik.dataLayer.model.ContextMenuPayload
import ua.com.merchik.merchik.dataLayer.model.ContextMenuPresets
import ua.com.merchik.merchik.dataLayer.model.ContextMenuUiState
import ua.com.merchik.merchik.dataLayer.model.DataItemUI
import ua.com.merchik.merchik.dataLayer.model.MenuLeading
import ua.com.merchik.merchik.database.realm.tables.StackPhotoRealm
import ua.com.merchik.merchik.dialogs.CatalogPhotoSource
import ua.com.merchik.merchik.dialogs.DialogFullPhotoR
import ua.com.merchik.merchik.features.main.DBViewModels.CatalogDeactivationRequest
import ua.com.merchik.merchik.features.main.DBViewModels.DeactivationKind

internal const val OPEN_CATALOG_IMAGE = "catalog_open_image"
internal val LocalCatalogImageMenuOwner = staticCompositionLocalOf<MainViewModel?> { null }

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Modifier.catalogImageClick(item: DataItemUI, index: Int, onClick: () -> Unit): Modifier {
    val owner = LocalCatalogImageMenuOwner.current ?: return clickable(onClick = onClick)
    val target = owner.catalogImageTarget(item, index) ?: return clickable(onClick = onClick)
    return combinedClickable(onClick = onClick, onLongClick = {
        owner.showContextMenu(target.imageMenu(item, index, owner.catalogImageVisitId(item) != null))
    })
}

internal fun CatalogDeactivationRequest.imageMenu(item: DataItemUI, index: Int, hasVisit: Boolean) =
    ContextMenuUiState(
        payload = ContextMenuPayload(selectedItems = listOf(item), imageIndex = index),
        header = ContextMenuHeaderUi(
            title = when (kind) {
                DeactivationKind.PLANOGRAM, DeactivationKind.PLANOGRAM_PHOTO -> "Планограма №$id"
                DeactivationKind.SHOWCASE, DeactivationKind.SHOWCASE_PHOTO -> "Вітрина №$id"
                DeactivationKind.PRODUCT_PHOTO -> "Товар №$id"
                DeactivationKind.SAMPLE_PHOTO -> "Зразок №$id"
            },
            rows = if (name.isBlank()) emptyList() else listOf(ContextMenuHeaderRow("Назва", name))
        ),
        entries = buildList {
            if (kind == DeactivationKind.PRODUCT_PHOTO) {
                add(ContextMenuEntry.Action(ContextMenuActionIds.TOVAR_VIEW_PHOTO, ContextMenuActionIds.TOVAR_VIEW_PHOTO,
                    "Просмотреть фото", MenuLeading.DrawableIcon(R.drawable.ic_eye)))
            } else add(ContextMenuEntry.Action(OPEN_CATALOG_IMAGE, OPEN_CATALOG_IMAGE, "Відкрити фото",
                MenuLeading.DrawableIcon(R.drawable.ic_eye), enabled = hasPhoto))
            actionsMenu(hasVisit)?.let { add(it) }
            add(ContextMenuPresets.Close.toEntry())
        }
    )

internal fun CatalogDeactivationRequest.openCatalogImage(context: Context) {
    if (!hasPhoto) return
    val preview = StackPhotoRealm.stackPhotoDBGetPhotoBySiteId2(photoId)
    DialogFullPhotoR(context).apply {
        hideCamera()
        setClose { dismiss() }
        val source = if (kind == DeactivationKind.SAMPLE_PHOTO) CatalogPhotoSource.SAMPLE else CatalogPhotoSource.DEFAULT
        setCatalogPhotoWithDownload(preview, photoId, source)
        show()
    }
}
