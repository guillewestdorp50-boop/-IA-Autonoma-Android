package com.vigia.cuaderno

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var store: Store
    private lateinit var root: LinearLayout
    private lateinit var content: LinearLayout
    private var page = 0
    private val bg = Color.rgb(13, 20, 23)
    private val panel = Color.rgb(24, 35, 38)
    private val accent = Color.rgb(190, 221, 156)
    private val muted = Color.rgb(151, 169, 163)
    private val white = Color.rgb(237, 242, 231)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        store = Store(this)
        buildShell()
        render()
    }

    private fun buildShell() {
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(bg); setPadding(dp(18), dp(18), dp(18), dp(10)) }
        val header = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(8), 0, dp(18)) }
        header.addView(label("V I G Í A", 12, accent, true))
        header.addView(label("CUADERNO DE CAMPO", 25, white, true))
        header.addView(label("Todo lo importante queda en tu dispositivo.", 13, muted))
        root.addView(header)
        val nav = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(0, 0, 0, dp(12)) }
        listOf("INICIO", "BITÁCORA", "TAREAS", "EQUIPO", "RUMBO").forEachIndexed { i, s ->
            val b = Button(this).apply {
                text = s; textSize = 9f; isAllCaps = false; setTextColor(if (page == i) bg else muted)
                background = shape(if (page == i) accent else panel, 10)
                setPadding(dp(5), 0, dp(5), 0)
                setOnClickListener { page = i; buildNavSelection() }
            }
            nav.addView(b, LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(3) })
        }
        root.addView(nav)
        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this).apply { isFillViewport = true; addView(content) }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(label("VIGÍA  ·  MODO LOCAL  ·  SIN CUENTAS NI SERVIDORES", 10, muted).apply { gravity = Gravity.CENTER; setPadding(0, dp(12), 0, dp(4)) })
        setContentView(root)
    }

    private fun buildNavSelection() {
        root.removeAllViews()
        buildShell()
        render()
    }

    private fun render() {
        content.removeAllViews()
        when (page) {
            0 -> home()
            1 -> notesPage()
            2 -> tasksPage()
            3 -> gearPage()
            4 -> bearingPage()
        }
    }

    private fun home() {
        val notes = store.notes(); val tasks = store.tasks(); val gear = store.gear()
        card("PANEL DE SITUACIÓN") {
            addView(label("Preparado para salir.", 22, white, true))
            addView(label("Tu registro, tus pendientes y tu equipo. Sin conexión.", 14, muted))
            addView(rowStats("REGISTROS", notes.size.toString(), "PENDIENTES", tasks.count { !it.done }.toString(), "ELEMENTOS", gear.size.toString()))
        }
        card("ACCESO RÁPIDO") {
            action("＋  Nuevo registro") { noteDialog() }
            action("＋  Nueva tarea") { textDialog("Nueva tarea", "Escribí qué necesitás hacer") { store.addTask(it); render() } }
            action("＋  Agregar equipo") { gearDialog() }
        }
        card("PRIVACIDAD Y CONTROL") {
            addView(label("VIGÍA guarda todo localmente en una base SQLite del teléfono. No solicita cuenta, ubicación, micrófono ni conexión a internet.", 14, muted))
            action("Exportar respaldo JSON") { createBackup() }
            action("Importar respaldo JSON") { confirmImport() }
        }
    }

    private fun notesPage() {
        section("BITÁCORA", "Dejá constancia de lo que pasó. Cada registro se guarda al confirmarlo.")
        action("＋  Escribir registro") { noteDialog() }
        store.notes().forEach { n ->
            card(n.title) {
                addView(label(n.body, 14, white))
                addView(label("REGISTRO · " + runCatching { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(n.stamp.toLong())) }.getOrDefault("fecha guardada"), 10, muted))
                action("Eliminar registro") { confirmDelete("¿Eliminar este registro?") { store.deleteNote(n.id); render() } }
            }
        }
        if (store.notes().isEmpty()) empty("Todavía no hay registros. El primero lo escribís vos.")
    }

    private fun tasksPage() {
        section("TAREAS", "Una lista sencilla que sobrevive al cierre de la aplicación.")
        action("＋  Agregar tarea") { textDialog("Nueva tarea", "Escribí la tarea") { store.addTask(it); render() } }
        store.tasks().forEach { t ->
            val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; background = shape(panel, 14); setPadding(dp(10), dp(5), dp(10), dp(5)) }
            val check = CheckBox(this).apply { text = t.text; textSize = 15f; setTextColor(white); isChecked = t.done; buttonTintList = android.content.res.ColorStateList.valueOf(accent); setOnCheckedChangeListener { _, checked -> store.toggleTask(t.id, checked); render() } }
            line.addView(check, LinearLayout.LayoutParams(0, -2, 1f))
            val remove = Button(this).apply {
                text = "×"; textSize = 20f; isAllCaps = false; setTextColor(white)
                background = shape(Color.rgb(70, 48, 45), 10)
                setOnClickListener { confirmDelete("¿Eliminar esta tarea?") { store.deleteTask(t.id); render() } }
            }
            line.addView(remove, LinearLayout.LayoutParams(dp(44), dp(44)))
            content.addView(line, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
        }
        if (store.tasks().isEmpty()) empty("No hay tareas pendientes. Buen momento para planificar.")
    }

    private fun gearPage() {
        section("EQUIPO", "Inventario rápido: qué llevás y en qué cantidad.")
        action("＋  Añadir elemento") { gearDialog() }
        store.gear().forEach { g ->
            val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; background = shape(panel, 14); setPadding(dp(12), dp(7), dp(8), dp(7)) }
            val details = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            details.addView(label(g.name, 15, white, true))
            details.addView(label("CANTIDAD  ${g.quantity}", 11, accent))
            line.addView(details, LinearLayout.LayoutParams(0, -2, 1f))
            val minus = Button(this).apply { text = "−"; isAllCaps = false; setTextColor(white); background = shape(Color.rgb(48, 62, 59), 9); setOnClickListener { store.setGearQuantity(g.id, g.quantity - 1); render() } }
            val plus = Button(this).apply { text = "+"; isAllCaps = false; setTextColor(bg); background = shape(accent, 9); setOnClickListener { store.setGearQuantity(g.id, g.quantity + 1); render() } }
            line.addView(minus, LinearLayout.LayoutParams(dp(42), dp(42)).apply { marginEnd = dp(5) })
            line.addView(plus, LinearLayout.LayoutParams(dp(42), dp(42)))
            content.addView(line, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
        }
        if (store.gear().isEmpty()) empty("Tu inventario está vacío.")
    }

    private fun bearingPage() {
        section("RUMBO", "Calculadora geográfica offline. El núcleo de cálculo está escrito en C++ nativo.")
        val fields = listOf("Latitud de origen", "Longitud de origen", "Latitud de destino", "Longitud de destino").map { name ->
            val e = EditText(this).apply { hint = name; setHintTextColor(muted); setTextColor(white); textSize = 15f; inputType = 12290; background = shape(panel, 10); setPadding(dp(12), dp(10), dp(12), dp(10)) }
            content.addView(e, LinearLayout.LayoutParams(-1, dp(52)).apply { bottomMargin = dp(8) }); e
        }
        val result = label("Ingresá dos coordenadas para calcular distancia y orientación.", 15, muted)
        content.addView(result)
        action("CALCULAR DISTANCIA Y RUMBO") {
            try {
                val v = fields.map { it.text.toString().trim().replace(',', '.').toDouble() }
                require(v[0] in -90.0..90.0 && v[2] in -90.0..90.0 && v[1] in -180.0..180.0 && v[3] in -180.0..180.0)
                val km = NativeCore.distanceKm(v[0], v[1], v[2], v[3])
                val bearing = NativeCore.bearingDegrees(v[0], v[1], v[2], v[3])
                result.text = String.format(Locale.getDefault(), "DISTANCIA  %.3f km\nRUMBO  %.1f°", km, bearing)
                result.setTextColor(accent)
            } catch (_: Exception) { result.text = "Coordenadas inválidas. Latitud: −90 a 90. Longitud: −180 a 180."; result.setTextColor(Color.rgb(255, 170, 130)) }
        }
        card("REFERENCIA") { addView(label("0° Norte · 90° Este · 180° Sur · 270° Oeste. La distancia usa el modelo Haversine sobre la esfera terrestre.", 13, muted)) }
    }

    private fun section(title: String, subtitle: String) {
        content.addView(label(title, 23, white, true))
        content.addView(label(subtitle, 13, muted).apply { setPadding(0, dp(2), 0, dp(12)) })
    }
    private fun card(title: String, body: LinearLayout.() -> Unit) {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = shape(panel, 18); setPadding(dp(15), dp(14), dp(15), dp(14)) }
        box.addView(label(title.uppercase(Locale.getDefault()), 11, accent, true).apply { setPadding(0, 0, 0, dp(8)) })
        box.body()
        content.addView(box, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
    }
    private fun action(text: String, run: () -> Unit) {
        val b = Button(this).apply { this.text = text; textSize = 13f; isAllCaps = false; setTextColor(bg); background = shape(accent, 12); setOnClickListener { run() } }
        content.addView(b, LinearLayout.LayoutParams(-1, dp(48)).apply { bottomMargin = dp(8) })
    }
    private fun rowStats(a: String, av: String, b: String, bv: String, c: String, cv: String): LinearLayout {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(18), 0, dp(2)) }
        listOf(a to av, b to bv, c to cv).forEach { pair ->
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            col.addView(label(pair.second, 24, accent, true)); col.addView(label(pair.first, 9, muted, true))
            row.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
        }
        return row
    }
    private fun empty(msg: String) { content.addView(label(msg, 14, muted).apply { gravity = Gravity.CENTER; setPadding(dp(20), dp(26), dp(20), dp(26)) }) }
    private fun label(text: String, size: Int, color: Int, bold: Boolean = false) = TextView(this).apply {
        this.text = text; textSize = size.toFloat(); setTextColor(color); if (bold) setTypeface(null, Typeface.BOLD)
    }
    private fun shape(color: Int, radius: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat() }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun textDialog(title: String, hint: String, done: (String) -> Unit) {
        val input = EditText(this).apply { this.hint = hint; setTextColor(Color.BLACK); setPadding(dp(12), dp(8), dp(12), dp(8)) }
        AlertDialog.Builder(this).setTitle(title).setView(input).setNegativeButton("Cancelar", null).setPositiveButton("Guardar") { _, _ -> input.text.toString().trim().takeIf { it.isNotEmpty() }?.let(done) }.show()
    }
    private fun noteDialog() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), 0, dp(18), 0) }
        val title = EditText(this).apply { hint = "Título"; setTextColor(Color.BLACK) }
        val body = EditText(this).apply { hint = "Escribí lo importante…"; setTextColor(Color.BLACK); minLines = 4; gravity = Gravity.TOP }
        box.addView(title); box.addView(body)
        AlertDialog.Builder(this).setTitle("Nuevo registro").setView(box).setNegativeButton("Cancelar", null).setPositiveButton("Guardar") { _, _ ->
            val t = title.text.toString().trim(); val b = body.text.toString().trim()
            if (t.isNotEmpty() && b.isNotEmpty()) { store.addNote(t, b); render() }
        }.show()
    }
    private fun gearDialog() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), 0, dp(18), 0) }
        val name = EditText(this).apply { hint = "Nombre del elemento"; setTextColor(Color.BLACK) }
        val qty = EditText(this).apply { hint = "Cantidad"; inputType = 2; setTextColor(Color.BLACK); setText("1") }
        box.addView(name); box.addView(qty)
        AlertDialog.Builder(this).setTitle("Añadir equipo").setView(box).setNegativeButton("Cancelar", null).setPositiveButton("Guardar") { _, _ ->
            val n = name.text.toString().trim(); if (n.isNotEmpty()) { store.addGear(n, qty.text.toString().toIntOrNull() ?: 1); render() }
        }.show()
    }
    private fun confirmDelete(message: String, run: () -> Unit) {
        AlertDialog.Builder(this).setMessage(message)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Eliminar") { _, _ -> run() }.show()
    }

    private fun createBackup() {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
            putExtra(Intent.EXTRA_TITLE, "vigia-respaldo.json")
        }
        startActivityForResult(intent, 4101)
    }

    private fun confirmImport() {
        AlertDialog.Builder(this)
            .setTitle("Restaurar respaldo")
            .setMessage("La importación reemplaza los registros, tareas y elementos actuales por los del archivo elegido. Exportá primero un respaldo si querés conservarlos.")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Elegir archivo") { _, _ ->
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "application/json"
                }
                startActivityForResult(intent, 4102)
            }.show()
    }

    @Deprecated("Handled for compatibility with the native Android document picker")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data?.data == null) return
        try {
            when (requestCode) {
                4101 -> {
                    val output = contentResolver.openOutputStream(data.data!!)
                        ?: throw IllegalStateException("No se pudo crear el archivo.")
                    output.bufferedWriter(Charsets.UTF_8).use { it.write(store.exportJson()) }
                    Toast.makeText(this, "Respaldo exportado.", Toast.LENGTH_LONG).show()
                }
                4102 -> {
                    val raw = contentResolver.openInputStream(data.data!!)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: throw IllegalStateException("No se pudo leer el archivo.")
                    store.importJson(raw)
                    render()
                    Toast.makeText(this, "Respaldo restaurado.", Toast.LENGTH_LONG).show()
                }
            }
        } catch (e: Exception) {
            Toast.makeText(this, e.message ?: "No se pudo completar la operación.", Toast.LENGTH_LONG).show()
        }
    }
}
