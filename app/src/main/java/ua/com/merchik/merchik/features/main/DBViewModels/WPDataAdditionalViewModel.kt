package ua.com.merchik.merchik.features.main.DBViewModels

import android.app.Application
import androidx.lifecycle.SavedStateHandle
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ua.com.merchik.merchik.R
import ua.com.merchik.merchik.dataLayer.ContextUI
import ua.com.merchik.merchik.dataLayer.MainRepository
import ua.com.merchik.merchik.dataLayer.ModeUI
import ua.com.merchik.merchik.dataLayer.NameUIRepository
import ua.com.merchik.merchik.dataLayer.model.DataItemUI
import ua.com.merchik.merchik.database.room.RoomManager
import ua.com.merchik.merchik.features.main.Main.Filters
import ua.com.merchik.merchik.features.main.Main.ItemFilter
import ua.com.merchik.merchik.features.main.Main.MainViewModel
import ua.com.merchik.merchik.features.rno.WorkRequestItem
import javax.inject.Inject

@HiltViewModel
class WPDataAdditionalViewModel @Inject constructor(
    application: Application,
    repository: MainRepository,
    nameUIRepository: NameUIRepository,
    savedStateHandle: SavedStateHandle
) : MainViewModel(application, repository, nameUIRepository, savedStateHandle) {
    override val table = WorkRequestItem::class

    private val linkedId get() = dataJson?.toLongOrNull()?.takeIf { it > 0 }

    override fun updateFilters() {
        if (contextUI != ContextUI.WORK_REQUEST_FROM_CHAT) return super.updateFilters()
        val app = getApplication<Application>()
        val title = app.getString(R.string.work_request_number)
        val hint = app.getString(R.string.ui_filter_not_available_edit)
        filters = Filters(subTitle = hint, searchText = uiState.value.filters?.searchText.orEmpty(), items = linkedId?.let {
            val id = listOf(it.toString())
            listOf(ItemFilter(
                title = title, clazz = table, modeUI = ModeUI.ONE_SELECT,
                titleContext = title, subTitleContext = hint,
                leftField = "id", rightField = "id", rightValuesRaw = id, rightValuesUI = id,
                enabled = false
            ))
        }.orEmpty())
    }

    override suspend fun getItems(): List<DataItemUI> = withContext(Dispatchers.IO) {
        val db = RoomManager.SQL_DB
        val dao = db.wpDataAdditionalDao()
        val rows = when (contextUI) {
            ContextUI.WORK_REQUEST_FROM_CHAT -> listOfNotNull(linkedId?.let(dao::getByIdSync))
            ContextUI.DEFAULT -> dao.all
            else -> emptyList()
        }
        val items = rows.map { row ->
            WorkRequestItem.from(row,
                row.clientId.takeIf { it > 0 }?.let { db.customerDao().getById(it.toString())?.nm },
                row.addrId.takeIf { it > 0 }?.let { db.addressDao().getById(it)?.nm })
        }
        repository.toItemUIList(table, items, contextUI, null)
    }
}
