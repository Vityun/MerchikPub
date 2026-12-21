package ua.com.merchik.merchik.Activities.navigationMenu

import android.content.SharedPreferences
import android.view.View
import android.widget.ImageView
import androidx.activity.OnBackPressedCallback
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.drawerlayout.widget.DrawerLayout
import androidx.preference.PreferenceManager
import ua.com.merchik.merchik.Activities.Features.ui.theme.Typography
import ua.com.merchik.merchik.Activities.WorkPlanActivity.feature.WorkPlanTarget
import ua.com.merchik.merchik.Globals
import ua.com.merchik.merchik.R
import ua.com.merchik.merchik.Translate
import ua.com.merchik.merchik.branding.SeasonalBranding
import ua.com.merchik.merchik.data.RealmModels.MenuItemFromWebDB
import ua.com.merchik.merchik.data.RealmModels.WpDataDB
import ua.com.merchik.merchik.data.VisitReassignmentStore
import ua.com.merchik.merchik.dataLayer.model.MenuLeading
import ua.com.merchik.merchik.database.realm.RealmManager
import ua.com.merchik.merchik.features.main.Main.ContextMenuRow
import ua.com.merchik.merchik.features.main.Main.InlineSubmenu
import ua.com.merchik.merchik.features.main.Main.MenuRowDivider
import ua.com.merchik.merchik.features.main.Main.MenuSectionDivider
import ua.com.merchik.merchik.features.main.Main.SubmenuArrow
import ua.com.merchik.merchik.features.main.componentsUI.CounterBadge
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.function.Consumer

class NavigationDrawer(
    owner: OnBackPressedDispatcherOwner,
    host: ComposeView,
    drawer: DrawerLayout,
    headers: List<MenuHeader>,
    onSelect: OnSelect,
    onPlan: Consumer<WorkPlanTarget>,
    onUnreadChats: Runnable
) {
    fun interface OnSelect {
        fun select(anchor: View, id: Int)
    }

    private var counters by mutableStateOf(DrawerCounters(
        chatBadgeOwnerId = headers.firstOrNull { header ->
            header.items.any { it.getID() == CHATS }
        }?.menuItemFromWebDB?.getID() ?: CHATS
    ))

    fun setUnreadChatCount(count: Long) { counters = counters.copy(unreadChats = count) }
    fun setActiveTaskCount(count: Long) { counters = counters.copy(activeTasks = count) }
    fun setActiveReclamationCount(count: Long) { counters = counters.copy(activeReclamations = count) }

    init {
        host.setContent {
            MaterialTheme(typography = Typography) {
                DrawerContent(headers, counters, onSelect, onPlan, onUnreadChats)
            }
        }

        val planIds = setOf(PLAN, PLAN_SUBMENU)
        val hasPlan = headers.any { header ->
            header.menuItemFromWebDB.getID() in planIds || header.items.any { it.getID() in planIds }
        }
        val closeOnBack = object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = drawer.closeDrawer(host)
        }
        var visible = false
        fun updateVisibility(showing: Boolean) {
            if (visible == showing) return
            visible = showing
            if (!showing) {
                closeOnBack.remove()
                return
            }
            // Register on open so Back takes priority over the screen behind the drawer.
            owner.onBackPressedDispatcher.addCallback(owner, closeOnBack)
            if (hasPlan) counters = counters.copy(plan = todayPlanCounts())
        }
        drawer.addDrawerListener(object : DrawerLayout.SimpleDrawerListener() {
            override fun onDrawerSlide(drawerView: View, slideOffset: Float) {
                if (drawerView === host) updateVisibility(slideOffset > 0f)
            }
        })
        // Android can restore an open drawer without dispatching a slide.
        host.post { updateVisibility(drawer.isDrawerVisible(host)) }
    }
}

private fun todayPlanCounts(): PlanCounts {
    val user = Globals.userId
    if (user <= 0 || user == 14041) return PlanCounts(0, 0)
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val visits = RealmManager.INSTANCE.where(WpDataDB::class.java)
        .equalTo("user_id", user)
        .greaterThanOrEqualTo("dt", Date.from(today.atStartOfDay(zone).toInstant()))
        .lessThan("dt", Date.from(today.plusDays(1).atStartOfDay(zone).toInstant()))
        .findAll()
    val reassignments = VisitReassignmentStore.get()
    var planned = 0
    var completed = 0
    for (visit in visits) {
        if (reassignments.wasReassigned(user, visit.id, visit.code_dad2)) continue
        planned++
        if (visit.status == 1) completed++
    }
    return PlanCounts(planned, completed)
}

@Composable
private fun DrawerContent(
    headers: List<MenuHeader>,
    counters: DrawerCounters,
    onSelect: NavigationDrawer.OnSelect,
    onPlan: Consumer<WorkPlanTarget>,
    onUnreadChats: Runnable
) {
    val submenuColor = colorResource(R.color.background_item_filter).copy(alpha = 0.45f)
    Column(Modifier.width(320.dp).fillMaxHeight().background(Color.White)) {
        Row(
            modifier = Modifier.fillMaxWidth().background(colorResource(R.color.main_form_not_trans)).padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painterResource(SeasonalBranding.image(R.mipmap.merchik)),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(56.dp)
            )
            Column(Modifier.weight(1f)) {
                Text("Merchik", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = "${stringResource(R.string.t_check_version)}: ${stringResource(R.string.ver)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.Black.copy(alpha = 0.65f)
                )
            }
        }
        MenuSectionDivider()
        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            itemsIndexed(headers, key = { _, header -> header.menuItemFromWebDB.getID() }) { index, header ->
                if (index > 0) {
                    MenuRowDivider(color = colorResource(R.color.background_item_filter))
                }
                val hasItems = header.items.isNotEmpty()
                var expanded by rememberSaveable { mutableStateOf(false) }
                DrawerRow(
                    header.menuItemFromWebDB, counters, onSelect, onPlan, onUnreadChats,
                    expanded = if (hasItems) expanded else null,
                    onToggle = { if (hasItems) expanded = !expanded }
                )
                if (hasItems) {
                    InlineSubmenu(expanded, Modifier.background(submenuColor)) {
                        header.items.forEachIndexed { subIndex, item ->
                            if (subIndex > 0) MenuRowDivider(nestingLevel = 1, color = Color.White)
                            DrawerRow(item, counters, onSelect, onPlan, onUnreadChats,
                                parentId = header.menuItemFromWebDB.getID())
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerRow(
    item: MenuItemFromWebDB,
    counters: DrawerCounters,
    onSelect: NavigationDrawer.OnSelect,
    onPlan: Consumer<WorkPlanTarget>,
    onUnreadChats: Runnable,
    parentId: Int? = null,
    expanded: Boolean? = null,
    onToggle: () -> Unit = {}
) {
    val id = item.getID() ?: return
    val host = LocalView.current
    val language = id == 131
    var anchor by remember { mutableStateOf<View?>(null) }
    val nested = parentId != null
    val badges = counters.badges(id, parentId)
    ContextMenuRow(
        title = item.nm.orEmpty(),
        modifier = Modifier.heightIn(min = if (nested) 48.dp else 54.dp),
        textStyle = if (nested) {
            MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, letterSpacing = 0.sp)
        } else {
            MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium, letterSpacing = 0.sp)
        },
        textColor = if (nested) colorResource(R.color.option_title_text) else Color.Black.copy(alpha = 0.87f),
        leading = if (language) MenuLeading.None else drawerIcon(item),
        leadingContent = if (language) ({ LanguageFlag { anchor = it } }) else null,
        enabled = true,
        nestingLevel = if (nested) 1 else 0,
        trailing = if (expanded == null && badges.isEmpty()) null else ({
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                badges.forEach { badge ->
                    val click = when {
                        badge.target != null -> Modifier.clickable { onPlan.accept(badge.target) }
                            .padding(horizontal = 3.dp, vertical = 2.dp)
                        id == counters.chatBadgeOwnerId -> Modifier.clickable { onUnreadChats.run() }
                            .padding(horizontal = 3.dp, vertical = 2.dp)
                        else -> Modifier
                    }
                    CounterBadge(
                        label = badge.text,
                        modifier = click,
                        background = Color.LightGray,
                        borderAndTextColor = Color.Black
                    )
                }
                if (expanded != null) SubmenuArrow(expanded, enabled = true)
            }
        }),
        onClick = {
            onSelect.select(anchor ?: host, id)
            onToggle()
        }
    )
}

@Composable
private fun drawerIcon(item: MenuItemFromWebDB): MenuLeading {
    val context = LocalContext.current
    return remember(context, item) {
        val code = item.img?.substringAfterLast('/')?.split('-')?.filter { it.isNotEmpty() }?.getOrNull(1)
        val icon = when {
            item.getID() == 154 -> R.drawable.ic_41
            item.internalName.equals("audio_files", ignoreCase = true) ||
                item.nm.orEmpty().lowercase().replace(" ", "") in setOf("аудіофайли", "аудиофайлы", "audiofiles") ->
                R.drawable.ic_119
            code != null -> context.resources.getIdentifier("ic_$code", "drawable", context.packageName)
            else -> 0
        }
        if (icon == 0) MenuLeading.None else MenuLeading.DrawableIcon(icon)
    }
}

@Composable
private fun LanguageFlag(onAnchor: (View) -> Unit) {
    val context = LocalContext.current
    var lang by remember(context) { mutableStateOf(Translate.getAppLanguage(context)) }
    DisposableEffect(context) {
        val preferences = PreferenceManager.getDefaultSharedPreferences(context)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == "lang") lang = Translate.getAppLanguage(context)
        }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        onDispose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    // Translate.showPopupMenu needs a real View at this row, not the full drawer.
    AndroidView(
        factory = { ImageView(it).also(onAnchor) },
        modifier = Modifier.size(20.dp),
        update = {
            it.setImageResource(when (lang) {
                "RU" -> R.drawable.ru
                "GB" -> R.drawable.gb
                "PL" -> R.drawable.pl
                else -> R.drawable.ua
            })
        }
    )
}
