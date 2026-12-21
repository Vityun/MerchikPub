package ua.com.merchik.merchik.Activities.WorkPlanActivity.feature

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import ua.com.merchik.merchik.Activities.WorkPlanActivity.WPDataActivity

enum class WorkPlanTarget {
    PLAN, ADDITIONAL, TODAY, COMPLETED, REMAINING
}

class WorkPlanNavigation(private val state: SavedStateHandle) : ViewModel() {
    // A new activity receives the same request in its default SavedStateHandle arguments.
    val pending = state.getStateFlow<WorkPlanTarget?>(TARGET, null)

    fun consume() {
        state[TARGET] = null
    }

    companion object {
        private const val TARGET = "workPlanDrawerTarget"

        @JvmStatic
        fun open(activity: ComponentActivity, target: WorkPlanTarget) {
            if (activity is WPDataActivity) {
                ViewModelProvider(activity)[WorkPlanNavigation::class.java].state[TARGET] = target
            } else {
                activity.startActivity(Intent(activity, WPDataActivity::class.java).putExtra(TARGET, target))
            }
        }
    }
}
