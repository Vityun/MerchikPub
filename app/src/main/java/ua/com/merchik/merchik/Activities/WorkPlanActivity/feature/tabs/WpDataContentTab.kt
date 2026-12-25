package ua.com.merchik.merchik.Activities.WorkPlanActivity.feature.tabs

import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import ua.com.merchik.merchik.Activities.Features.ui.theme.MerchikTheme
import ua.com.merchik.merchik.Activities.WorkPlanActivity.WPDataActivity
import ua.com.merchik.merchik.Activities.WorkPlanActivity.feature.WpDataTabsDialogViewModel
import ua.com.merchik.merchik.Activities.WorkPlanActivity.feature.helpers.ScrollDataHolder
import ua.com.merchik.merchik.Activities.navigationMenu.WorkPlanDrawer
import ua.com.merchik.merchik.Globals
import ua.com.merchik.merchik.dataLayer.ContextUI
import ua.com.merchik.merchik.dataLayer.ModeUI
import ua.com.merchik.merchik.database.room.RoomManager
import ua.com.merchik.merchik.features.main.DBViewModels.WpDataDBViewModel
import ua.com.merchik.merchik.features.main.Main.MainUI


const val PHONE_TAG = "phone_tag"


@Composable
fun WpDataContentTab(dataIsReady: Boolean, viewModel: WpDataDBViewModel) {
    val context = LocalContext.current
    val activity = LocalActivity.current

    WPDataActivity.textLesson = 8718

    val localReady = dataIsReady

    if (localReady) {
        val dialogViewModel: WpDataTabsDialogViewModel = viewModel()

//        var emptyScenario by rememberSaveable { mutableStateOf(false) }
        val user = remember {
            RoomManager.SQL_DB.usersDao().getUserById(Globals.getCurrentUserId())
        }
        val isEmptyScenario =
            user?.clientId == "92106" &&
                    (user.reportCount == 0)

        LaunchedEffect(dataIsReady) {
            if (isEmptyScenario) {
                dialogViewModel.startRegistrationIfNeeded(
                    activity = activity!!,
                    isEmptyScenario = localReady,
                    user = user
                )
            }
        }

        val shouldShow = activity?.intent
            ?.getBooleanExtra("showWPDataWithFilters", false) == true

        LaunchedEffect(Unit) {
            if (!shouldShow) {
                ScrollDataHolder.instance().init()
            }
        }

        viewModel.contextUI = ContextUI.WP_DATA_IN_CONTAINER
        viewModel.modeUI = ModeUI.FILTER_SELECT
        viewModel.typeWindow = "container"
        viewModel.subTitle = ""
        viewModel.context = context

        LaunchedEffect(viewModel) {
            viewModel.updateContent()
        }

        val lifecycle = LocalLifecycleOwner.current.lifecycle
        LaunchedEffect(viewModel, lifecycle) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                val userId = Globals.getCurrentUserId()
                val filters = viewModel.uiState.map { it.filters }.distinctUntilChanged()
                combine(viewModel.dataItems, filters) { rows, filter -> rows to filter }
                    .collect { (rows, filter) ->
                        if (userId > 0 && userId == Globals.getCurrentUserId() && filter != null) {
                            WorkPlanDrawer.publish(userId, rows, filter, viewModel.automaticPlanDates)
                        }
                    }
            }
        }

        MerchikTheme {
            MainUI(
                context = context,
                modifier = Modifier,
                viewModel = viewModel
            )
        }
        activity?.let {
//            viewModel.startPlanBudgetPolling(it)
        }
    }
}
