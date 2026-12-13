package com.example.tvlauncher

import android.app.Activity
import android.content.Intent
import android.content.pm.ResolveInfo
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.util.Calendar

data class AppItem(val label: String, val pkg: String, val icon: Drawable, val intent: Intent)

class MainActivity : Activity() {

    private lateinit var grid: RecyclerView
    private lateinit var favs: RecyclerView
    private lateinit var favLabel: TextView
    private lateinit var greeting: TextView
    private var allApps = listOf<AppItem>()
    private val prefs by lazy { getSharedPreferences("launcher", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        grid = findViewById(R.id.grid)
        favs = findViewById(R.id.favs)
        favLabel = findViewById(R.id.favLabel)
        greeting = findViewById(R.id.greeting)
        grid.layoutManager = GridLayoutManager(this, 6)
        favs.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        findViewById<View>(R.id.settings).setOnClickListener {
            startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    override fun onResume() {
        super.onResume()
        allApps = loadApps()
        greeting.text = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Bonjour"
            in 12..17 -> "Bon après-midi"
            in 18..22 -> "Bonsoir"
            else -> "Bonne nuit"
        }
        refresh()
    }

    private fun refresh() {
        val pinned = prefs.getStringSet("favs", emptySet()) ?: emptySet()
        val favApps = allApps.filter { it.pkg in pinned }
        val show = if (favApps.isEmpty()) View.GONE else View.VISIBLE
        favLabel.visibility = show
        favs.visibility = show
        val favWidth = (resources.displayMetrics.density * 190).toInt()
        favs.adapter = AppAdapter(favApps, pinned, favWidth, ::launch, ::toggleFav)
        grid.adapter = AppAdapter(allApps, pinned, 0, ::launch, ::toggleFav)
        grid.post { grid.getChildAt(0)?.requestFocus() }
    }

    private fun launch(item: AppItem) {
        try { startActivity(item.intent) }
        catch (e: Exception) {
            Toast.makeText(this, "Impossible d'ouvrir ${item.label}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun toggleFav(item: AppItem) {
        val set = (prefs.getStringSet("favs", emptySet()) ?: emptySet()).toMutableSet()
        val added = set.add(item.pkg)
        if (!added) set.remove(item.pkg)
        prefs.edit().putStringSet("favs", set).apply()
        Toast.makeText(this, if (added) "${item.label} ajouté aux favoris" else "${item.label} retiré des favoris", Toast.LENGTH_SHORT).show()
        refresh()
    }

    // Un launcher ne doit pas se fermer avec « Retour »
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {}

    private fun loadApps(): List<AppItem> {
        val pm = packageManager
        fun query(category: String): List<ResolveInfo> =
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(category), 0)

        val results = query(Intent.CATEGORY_LEANBACK_LAUNCHER)
            .ifEmpty { query(Intent.CATEGORY_LAUNCHER) }

        return results
            .filter { it.activityInfo.packageName != packageName }
            .distinctBy { it.activityInfo.packageName }
            .mapNotNull { ri ->
                val pkg = ri.activityInfo.packageName
                // On demande à Android le bon point d'entrée de chaque appli (version TV d'abord)
                val launch = (pm.getLeanbackLaunchIntentForPackage(pkg)
                    ?: pm.getLaunchIntentForPackage(pkg))
                    ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    ?: return@mapNotNull null
                AppItem(ri.loadLabel(pm).toString(), pkg, ri.activityInfo.loadBanner(pm) ?: ri.loadIcon(pm), launch)
            }
            .sortedBy { it.label.lowercase() }
    }
}

class AppAdapter(
    private val items: List<AppItem>,
    private val pinned: Set<String>,
    private val itemWidth: Int,
    private val onClick: (AppItem) -> Unit,
    private val onLongClick: (AppItem) -> Unit
) : RecyclerView.Adapter<AppAdapter.VH>() {

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val icon: ImageView = v.findViewById(R.id.icon)
        val label: TextView = v.findViewById(R.id.label)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_app, parent, false)
        if (itemWidth > 0) v.layoutParams = RecyclerView.LayoutParams(itemWidth, ViewGroup.LayoutParams.WRAP_CONTENT)
        return VH(v)
    }

    override fun onBindViewHolder(h: VH, position: Int) {
        val item = items[position]
        h.icon.setImageDrawable(item.icon)
        h.label.text = (if (item.pkg in pinned) "★ " else "") + item.label
        h.itemView.setOnClickListener { onClick(item) }
        h.itemView.setOnLongClickListener { onLongClick(item); true }
        h.itemView.setOnFocusChangeListener { v, focused ->
            val s = if (focused) 1.1f else 1f
            v.animate().scaleX(s).scaleY(s).setDuration(120).start()
            v.elevation = if (focused) 12f else 0f
        }
    }

    override fun getItemCount() = items.size
}
