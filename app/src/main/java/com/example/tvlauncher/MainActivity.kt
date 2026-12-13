package com.example.tvlauncher

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView

data class AppItem(val label: String, val pkg: String, val icon: Drawable, val intent: Intent)

class MainActivity : Activity() {

    private lateinit var grid: RecyclerView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        grid = findViewById(R.id.grid)
        grid.layoutManager = GridLayoutManager(this, 5)
    }

    override fun onResume() {
        super.onResume()
        grid.adapter = AppAdapter(loadApps()) { startActivity(it.intent) }
        grid.post { grid.getChildAt(0)?.requestFocus() }
    }

    // Un launcher ne doit pas se fermer avec « Retour »
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {}

    private fun loadApps(): List<AppItem> {
        val pm = packageManager
        fun query(category: String): List<ResolveInfo> =
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(category), 0)

        // Applis TV d'abord ; à défaut, applis classiques
        val results = query(Intent.CATEGORY_LEANBACK_LAUNCHER)
            .ifEmpty { query(Intent.CATEGORY_LAUNCHER) }

        return results
            .filter { it.activityInfo.packageName != packageName }
            .map { ri ->
                val pkg = ri.activityInfo.packageName
                val launch = Intent(Intent.ACTION_MAIN)
                    .setClassName(pkg, ri.activityInfo.name)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                AppItem(
                    label = ri.loadLabel(pm).toString(),
                    pkg = pkg,
                    icon = ri.activityInfo.loadBanner(pm) ?: ri.loadIcon(pm),
                    intent = launch
                )
            }
            .sortedBy { it.label.lowercase() }
    }
}

class AppAdapter(
    private val items: List<AppItem>,
    private val onClick: (AppItem) -> Unit
) : RecyclerView.Adapter<AppAdapter.VH>() {

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val icon: ImageView = v.findViewById(R.id.icon)
        val label: TextView = v.findViewById(R.id.label)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_app, parent, false)
        return VH(v)
    }

    override fun onBindViewHolder(h: VH, position: Int) {
        val item = items[position]
        h.icon.setImageDrawable(item.icon)
        h.label.text = item.label
        h.itemView.setOnClickListener { onClick(item) }
        h.itemView.setOnFocusChangeListener { v, focused ->
            val s = if (focused) 1.12f else 1f
            v.animate().scaleX(s).scaleY(s).setDuration(120).start()
            v.elevation = if (focused) 12f else 0f
        }
    }

    override fun getItemCount() = items.size
}
