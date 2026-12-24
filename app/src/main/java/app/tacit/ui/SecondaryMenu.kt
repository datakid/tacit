package app.tacit.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.provider.Settings
import android.widget.EditText
import android.widget.Toast
import app.tacit.Graph
import app.tacit.R
import app.tacit.actions.Actions
import app.tacit.actions.PinShortcut
import app.tacit.core.AliasRules
import app.tacit.core.ItemKind
import app.tacit.core.SearchItem
import app.tacit.data.AliasText

class MenuEntry(val label: String, val run: () -> Unit)

object SecondaryMenu {

    fun show(activity: Activity, item: SearchItem, changed: () -> Unit) {
        val entries = ArrayList<MenuEntry>()
        fun add(labelRes: Int, run: () -> Unit) {
            entries.add(MenuEntry(activity.getString(labelRes), run))
        }
        val persistent = item.kind in setOf(ItemKind.APP, ItemKind.CONTACT, ItemKind.SETTING, ItemKind.SNIPPET, ItemKind.ACTION) &&
            !item.key.startsWith("num:") && !item.key.startsWith("act:") && item.key != "url" && item.key != "mail" && item.key != "crash" &&
            !(item.key.startsWith("ql:") && item.key.endsWith(":q"))

        if (persistent) {
            add(R.string.menu_alias) { editAlias(activity, item, changed) }
            val pinned = item.key in Graph.prefs.pins
            add(if (pinned) R.string.menu_unpin else R.string.menu_pin) {
                Graph.prefs.pins = if (pinned) Graph.prefs.pins - item.key else Graph.prefs.pins + item.key
                Graph.requestRebuild()
            }
        }
        when (item.kind) {
            ItemKind.APP -> {
                val pkg = item.payload.substringBefore('/')
                add(R.string.menu_app_info) { Graph.apps.openAppInfo(item.payload) }
                add(R.string.menu_notifications) {
                    Actions.reported(activity, Actions.start(activity, Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, pkg)))
                }
                if (Graph.apps.canUninstall(item.payload)) add(R.string.menu_uninstall) {
                    val intent = Graph.apps.uninstallIntent(item.payload)
                    if (intent == null || !Actions.start(activity, intent)) {
                        Toast.makeText(activity, R.string.uninstall_failed, Toast.LENGTH_SHORT).show()
                    }
                }
                add(R.string.menu_hide) {
                    Graph.prefs.hidden = Graph.prefs.hidden + item.key
                    Graph.requestRebuild()
                }
            }
            ItemKind.CONTACT -> add(R.string.menu_open_contact) { Actions.reported(activity, Actions.openContact(activity, item)) }
            ItemKind.FILE -> {
                add(R.string.menu_alias) { editAlias(activity, item, changed) }
                add(R.string.menu_share) { Actions.reported(activity, Actions.shareFile(activity, item.payload)) }
                add(R.string.menu_open_folder) { Actions.openFolder(activity, item.payload) }
                add(R.string.menu_copy_path) { Graph.clipboard.copy(item.payload, false) }
            }
            ItemKind.CLIPBOARD -> {
                val id = item.key.removePrefix("clip:").toLongOrNull()
                if (item.subtitle != "hidden") add(R.string.menu_save_snippet) { SnippetMaker.saveClip(activity, item.payload) }
                if (id != null) add(R.string.menu_delete) {
                    Graph.clipboard.delete(id)
                    changed()
                }
            }
            ItemKind.SNIPPET -> add(R.string.menu_edit) { activity.startActivity(Intent(activity, SnippetsActivity::class.java)) }
            ItemKind.ACTION -> if (item.key.startsWith("ql:")) {
                val id = item.key.removePrefix("ql:").substringBefore(':')
                add(R.string.menu_edit) {
                    activity.startActivity(Intent(activity, QuicklinksActivity::class.java).putExtra(QuicklinksActivity.EXTRA_EDIT, id))
                }
                val link = Graph.quicklinks.get(id)
                if (link != null && PinShortcut.supported(activity)) add(R.string.menu_add_home) {
                    if (!PinShortcut.request(activity, link)) {
                        Toast.makeText(activity, R.string.ql_pin_unsupported, Toast.LENGTH_LONG).show()
                    }
                }
            } else if (Graph.apps.isPinnedShortcut(item.key)) {
                add(R.string.menu_unpin_shortcut) { Graph.apps.unpinShortcut(item.payload) }
            }
            ItemKind.CALCULATOR, ItemKind.WEB -> {
                add(R.string.menu_copy) {
                    Graph.clipboard.copy(if (item.kind == ItemKind.WEB) item.label else item.payload, false)
                }
                if (item.kind == ItemKind.CALCULATOR && activity is SearchActivity && item.payload.toBigDecimalOrNull() != null) {
                    add(R.string.menu_continue) { activity.continueCalculation(item.payload) }
                }
            }
            else -> Unit
        }
        if (QuicklinkMaker.canCreate(item)) add(R.string.menu_create_quicklink) { QuicklinkMaker.create(activity, item) }
        if (entries.isEmpty()) return
        AlertDialog.Builder(activity)
            .setTitle(item.label)
            .setItems(entries.map { it.label }.toTypedArray()) { _, which -> entries[which].run() }
            .show()
    }

    fun editAlias(activity: Activity, item: SearchItem, changed: () -> Unit) {
        val field = EditText(activity).apply {
            setText(AliasText.join(Graph.aliases.get(item.key)))
            hint = activity.getString(R.string.alias_hint)
            isSingleLine = true
            val pad = Ui.dp(activity, 20)
            setPadding(pad, pad, pad, pad)
        }
        AlertDialog.Builder(activity)
            .setTitle(item.label)
            .setView(field)
            .setPositiveButton(R.string.save) { _, _ ->
                val aliases = AliasText.split(field.text.toString())
                Graph.aliases.set(item.key, aliases)
                Graph.requestRebuild()
                changed()
                val others = AliasRules.otherOwners(Graph.aliases.all(), item.key, aliases).take(3).map(AliasLabels::of)
                if (others.isNotEmpty()) {
                    Toast.makeText(activity, activity.getString(R.string.alias_shared_with, others.joinToString(", ")), Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }
}
