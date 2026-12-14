package com.vigia.cuaderno

import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.app.AlertDialog
import android.app.Dialog
import android.app.ProgressDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.webkit.WebView
import android.widget.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var store: Store
    private lateinit var root: LinearLayout
    private lateinit var content: LinearLayout
    private var page = 0
    private var currentNoteIndex = 0
    private var mapView: OfflineMbtilesView? = null
    private var mapPickTarget = 0
    private var mapPlainFile: File? = null
    private var mapLabeledFile: File? = null
    private var mapShowLabels = true
    private var origin: OfflineMbtilesView.Coordinate? = null
    private var destination: OfflineMbtilesView.Coordinate? = null
    private lateinit var originValue: TextView
    private lateinit var destinationValue: TextView
    private lateinit var resultValue: TextView
    private val bg = Color.rgb(13, 20, 23)
    private val panel = Color.rgb(24, 35, 38)
    private val accent = Color.rgb(190, 221, 156)
    private val muted = Color.rgb(151, 169, 163)
    private val white = Color.rgb(237, 242, 231)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        page = savedInstanceState?.getInt("page") ?: 0
        currentNoteIndex = savedInstanceState?.getInt("noteIndex") ?: 0
        requestedOrientation = if (page == 1) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        window.statusBarColor = bg
        window.navigationBarColor = bg
        store = Store(this)
        val prefs = getSharedPreferences("vigia_maps", MODE_PRIVATE)
        mapPlainFile = prefs.getString("plain_path", null)?.let { File(it).takeIf { file -> file.exists() } }
        mapLabeledFile = prefs.getString("labeled_path", null)?.let { File(it).takeIf { file -> file.exists() } }
        mapShowLabels = prefs.getBoolean("show_labels", true)
        buildShell()
        render()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("page", page)
        outState.putInt("noteIndex", currentNoteIndex)
        super.onSaveInstanceState(outState)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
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
                setOnClickListener { page = i; requestedOrientation = if (i == 1) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT; buildNavSelection() }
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
            addView(label("Esta es la edición paralela de migración. La instalación anterior permanece intacta. Primero exportá allí un respaldo JSON; después elegí ese archivo acá para recuperar registros, tareas y equipo.", 14, muted))
            action("①  IMPORTAR RESPALDO DE LA VERSIÓN ANTERIOR") { confirmImport() }
            action("②  Exportar respaldo JSON") { createBackup() }
            addView(label("Los datos importados quedan guardados localmente en este teléfono. La aplicación anterior no se modifica ni se desinstala.", 12, accent))
        }
    }


    private fun notesPage() {
        val notes = store.notes()
        section("BITÁCORA", "CUADERNO DE CAMPO · APOYADO SOBRE LA MESA")
        if (notes.isEmpty()) {
            val desk = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(18), dp(18), dp(18), dp(18))
                background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    intArrayOf(Color.rgb(91, 61, 42), Color.rgb(126, 86, 55), Color.rgb(72, 48, 35)))
                    .apply { cornerRadius = dp(16).toFloat(); setStroke(dp(2), Color.rgb(155, 112, 70)) }
                elevation = dp(8).toFloat()
            }
            desk.addView(label("V I G Í A", 14, Color.rgb(231, 207, 158), true).apply { gravity = Gravity.CENTER })
            desk.addView(label("CUADERNO DE CAMPO", 23, Color.rgb(245, 226, 188), true).apply {
                gravity = Gravity.CENTER; setPadding(0, dp(18), 0, dp(12))
            })
            desk.addView(label("OBSERVACIONES · DESCUBRIMIENTOS · NATURALEZA", 9, Color.rgb(221, 195, 150)).apply { gravity = Gravity.CENTER })
            desk.addView(label("Una hoja en blanco espera tu primera anotación.", 14, Color.rgb(239, 222, 190)).apply {
                gravity = Gravity.CENTER; setPadding(0, dp(28), 0, dp(18))
            })
            content.addView(desk, LinearLayout.LayoutParams(-1, dp(310)))
            action("＋  ESCRIBIR LA PRIMERA ANOTACIÓN") { noteDialog() }
            return
        }

        currentNoteIndex = currentNoteIndex.coerceIn(0, notes.lastIndex)
        val note = notes[currentNoteIndex]
        val desk = FrameLayout(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(87, 59, 42), Color.rgb(123, 83, 53), Color.rgb(73, 48, 35)))
                .apply { cornerRadius = dp(16).toFloat(); setStroke(dp(2), Color.rgb(153, 111, 70)) }
            setPadding(dp(10), dp(12), dp(10), dp(12))
            elevation = dp(9).toFloat()
        }
        val leather = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(8), dp(8), dp(8))
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.rgb(42, 28, 21), Color.rgb(87, 57, 37), Color.rgb(42, 28, 21)))
                .apply { cornerRadius = dp(10).toFloat(); setStroke(dp(1), Color.rgb(155, 112, 70)) }
        }
        val binding = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(2), dp(5), dp(7), dp(5))
        }
        repeat(13) {
            val ring = View(this).apply {
                background = GradientDrawable().apply {
                    setColor(Color.TRANSPARENT)
                    setStroke(dp(2), Color.rgb(210, 207, 187))
                    cornerRadius = dp(8).toFloat()
                }
            }
            binding.addView(ring, LinearLayout.LayoutParams(dp(13), dp(15)).apply {
                topMargin = dp(3); bottomMargin = dp(3)
            })
        }
        leather.addView(binding, LinearLayout.LayoutParams(dp(25), dp(330)))
        val paper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(16), dp(14))
            background = GradientDrawable().apply {
                setColor(Color.rgb(244, 237, 215))
                cornerRadius = dp(4).toFloat()
                setStroke(dp(1), Color.rgb(204, 190, 157))
            }
            elevation = dp(4).toFloat()
            cameraDistance = 18000f
        }
        paper.addView(label("V I G Í A   /   BITÁCORA", 9, Color.rgb(112, 111, 86), true))
        paper.addView(label("PÁGINA " + (currentNoteIndex + 1) + " DE " + notes.size, 8, Color.rgb(126, 117, 91)).apply {
            setPadding(0, dp(5), 0, dp(8))
        })
        paper.addView(label(note.title, 21, Color.rgb(56, 58, 45), true).apply {
            typeface = Typeface.create("cursive", Typeface.NORMAL)
            setPadding(0, dp(8), 0, dp(5))
        })
        val stamp = runCatching {
            SimpleDateFormat("dd/MM/yyyy · HH:mm", Locale("es", "AR")).format(Date(note.stamp.toLong()))
        }.getOrDefault("Fecha de registro")
        paper.addView(label(stamp, 9, Color.rgb(126, 117, 91)).apply { setPadding(0, 0, 0, dp(10)) })
        paper.addView(label(note.body, 15, Color.rgb(54, 62, 48)).apply {
            typeface = Typeface.create("cursive", Typeface.NORMAL)
            setLineSpacing(dp(3).toFloat(), 1.0f)
            maxLines = 9
            ellipsize = android.text.TextUtils.TruncateAt.END
        }, LinearLayout.LayoutParams(-1, 0, 1f))
        paper.addView(label("TOCÁ LA HOJA PARA LEER COMPLETO", 8, Color.rgb(126, 117, 91), true).apply {
            gravity = Gravity.END; setPadding(0, dp(10), 0, 0)
        })
        var downX = 0f
        var downY = 0f
        paper.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.x; downY = event.y
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val dx = event.x - downX
                    val dy = event.y - downY
                    if (kotlin.math.abs(dx) > dp(42) && kotlin.math.abs(dx) > kotlin.math.abs(dy)) {
                        turnNotebookPage(if (dx < 0) 1 else -1, paper, notes.size)
                    } else if (kotlin.math.abs(dx) < dp(12) && kotlin.math.abs(dy) < dp(12)) {
                        showNoteReader(note)
                    }
                    true
                }
                MotionEvent.ACTION_CANCEL -> true
                else -> true
            }
        }
        leather.addView(paper, LinearLayout.LayoutParams(0, dp(330), 1f))
        desk.addView(leather, FrameLayout.LayoutParams(-1, -1))
        content.addView(desk, LinearLayout.LayoutParams(-1, dp(365)).apply { bottomMargin = dp(12) })

        val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        val previous = Button(this).apply {
            text = "‹  ANTERIOR"; isAllCaps = false; textSize = 11f
            isEnabled = currentNoteIndex > 0
            setTextColor(if (isEnabled) Color.rgb(35, 47, 39) else muted)
            background = shape(if (isEnabled) accent else panel, 10)
            setOnClickListener { turnNotebookPage(-1, paper, notes.size) }
        }
        val counter = label((currentNoteIndex + 1).toString() + " / " + notes.size, 10, muted, true).apply { gravity = Gravity.CENTER }
        val next = Button(this).apply {
            text = "SIGUIENTE  ›"; isAllCaps = false; textSize = 11f
            isEnabled = currentNoteIndex < notes.lastIndex
            setTextColor(if (isEnabled) Color.rgb(35, 47, 39) else muted)
            background = shape(if (isEnabled) accent else panel, 10)
            setOnClickListener { turnNotebookPage(1, paper, notes.size) }
        }
        controls.addView(previous, LinearLayout.LayoutParams(0, dp(46), 1f).apply { marginEnd = dp(5) })
        controls.addView(counter, LinearLayout.LayoutParams(dp(72), dp(46)))
        controls.addView(next, LinearLayout.LayoutParams(0, dp(46), 1f).apply { marginStart = dp(5) })
        content.addView(controls, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
        action("＋  NUEVA ANOTACIÓN") { noteDialog() }
        action("ELIMINAR ESTA ANOTACIÓN") {
            confirmDelete("¿Eliminar esta anotación?") {
                store.deleteNote(note.id)
                currentNoteIndex = (currentNoteIndex - 1).coerceAtLeast(0)
                render()
            }
        }
    }

    private fun turnNotebookPage(direction: Int, sheet: View, total: Int) {
        val target = (currentNoteIndex + direction).coerceIn(0, total - 1)
        if (target == currentNoteIndex) return
        sheet.pivotX = if (direction > 0) 0f else sheet.width.toFloat()
        sheet.pivotY = sheet.height / 2f
        sheet.animate().rotationY(if (direction > 0) -78f else 78f).setDuration(260)
            .withEndAction {
                currentNoteIndex = target
                render()
            }.start()
    }

    private fun showNoteReader(note: Note) {
        val dialog = Dialog(this)
        val paper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(24), dp(24), dp(20))
            background = GradientDrawable().apply {
                setColor(Color.rgb(244, 237, 215))
                cornerRadius = dp(5).toFloat()
                setStroke(dp(1), Color.rgb(190, 176, 145))
            }
        }
        paper.addView(label("V I G Í A   /   CUADERNO DE CAMPO", 10, Color.rgb(91, 112, 76), true))
        paper.addView(label(note.title, 26, Color.rgb(48, 54, 43), true).apply {
            typeface = Typeface.create("cursive", Typeface.NORMAL)
            setPadding(0, dp(14), 0, dp(5))
        })
        val stamp = runCatching {
            SimpleDateFormat("dd/MM/yyyy · HH:mm", Locale("es", "AR")).format(Date(note.stamp.toLong()))
        }.getOrDefault("Fecha de registro")
        paper.addView(label(stamp, 10, Color.rgb(105, 103, 85)).apply { setPadding(0, 0, 0, dp(18)) })
        val body = label(note.body, 19, Color.rgb(54, 62, 48)).apply {
            typeface = Typeface.create("cursive", Typeface.NORMAL)
            setLineSpacing(dp(5).toFloat(), 1.0f)
        }
        val readingScroll = ScrollView(this).apply { isFillViewport = false; addView(body) }
        paper.addView(readingScroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val close = Button(this).apply {
            text = "CERRAR CUADERNO"; isAllCaps = false
            setTextColor(Color.rgb(239, 240, 222))
            background = shape(Color.rgb(66, 83, 57), 8)
            setOnClickListener { dialog.dismiss() }
        }
        paper.addView(close, LinearLayout.LayoutParams(-1, dp(50)).apply { topMargin = dp(16) })
        dialog.setContentView(paper)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
        dialog.window?.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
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
        section("RUMBO", "PLANIFICADOR DE TRAYECTOS · Buscá dos localidades y calculá el recorrido por caminos.")
        val originInput = EditText(this).apply {
            hint = "Localidad de origen (ej. Chazón, Córdoba)"
            setSingleLine(true); setTextColor(white); setHintTextColor(muted); textSize = 15f
            setPadding(dp(14), dp(12), dp(14), dp(12)); background = shape(panel, 11)
        }
        val destinationInput = EditText(this).apply {
            hint = "Localidad de destino (ej. Villa María, Córdoba)"
            setSingleLine(true); setTextColor(white); setHintTextColor(muted); textSize = 15f
            setPadding(dp(14), dp(12), dp(14), dp(12)); background = shape(panel, 11)
        }
        content.addView(label("DESDE", 10, accent, true))
        content.addView(originInput, LinearLayout.LayoutParams(-1, dp(54)).apply { bottomMargin = dp(10) })
        content.addView(label("HASTA", 10, accent, true))
        content.addView(destinationInput, LinearLayout.LayoutParams(-1, dp(54)).apply { bottomMargin = dp(12) })
        val result = label("Escribí las dos localidades para calcular el trayecto.", 15, muted)
        content.addView(result)
        val mapFrame = FrameLayout(this).apply {
            background = shape(Color.rgb(231, 228, 215), 12)
            minimumHeight = dp(280)
        }
        val map = WebView(this).apply {
            setBackgroundColor(Color.rgb(231, 228, 215))
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            isClickable = true
            isFocusable = true
            // Evita que el ScrollView exterior capture el arrastre y el pellizco del mapa.
            setOnTouchListener { view, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_MOVE ->
                        view.parent?.requestDisallowInterceptTouchEvent(true)
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                        view.parent?.requestDisallowInterceptTouchEvent(false)
                }
                false // WebView/Leaflet conserva el control de todos los gestos.
            }
        }
        mapFrame.addView(map, FrameLayout.LayoutParams(-1, dp(300)))
        content.addView(mapFrame, LinearLayout.LayoutParams(-1, dp(300)).apply { topMargin = dp(10); bottomMargin = dp(10) })
        val saved = getSharedPreferences("vigia_routes", MODE_PRIVATE)
        action("CALCULAR DISTANCIA Y MOSTRAR RECORRIDO") {
            val from = originInput.text.toString().trim()
            val to = destinationInput.text.toString().trim()
            if (from.isBlank() || to.isBlank()) {
                result.text = "Completá el origen y el destino."
                return@action
            }
            result.text = "Buscando localidades y calculando la ruta…"
            result.setTextColor(accent)
            Thread {
                try {
                    val route = RoutePlanner.calculate(from, to)
                    val html = RoutePlanner.mapHtml(route)
                    runOnUiThread {
                        result.text = String.format(Locale("es", "AR"),
                            "RECORRIDO POR CAMINOS  %.1f km\nTiempo estimado  %s\nDistancia directa  %.1f km\nRumbo inicial  %.1f°",
                            route.distanceKm, RoutePlanner.durationLabel(route.durationSeconds),
                            route.directKm, route.initialBearing)
                        result.setTextColor(accent)
                        map.loadDataWithBaseURL("https://vigia.local/", html, "text/html", "UTF-8", null)
                        saved.edit().putString("last_from", from).putString("last_to", to)
                            .putString("last_route", route.toJson()).apply()
                    }
                } catch (e: Exception) {
                    runOnUiThread {
                        result.text = "No se pudo calcular: ${e.message ?: "revisá los nombres o la conexión"}"
                        result.setTextColor(Color.rgb(255, 170, 130))
                    }
                }
            }.start()
        }
        action("GUARDAR RECORRIDO EN ESTE TELÉFONO") {
            val json = saved.getString("last_route", null)
            if (json.isNullOrBlank()) {
                Toast.makeText(this, "Primero calculá un recorrido.", Toast.LENGTH_SHORT).show()
            } else {
                saved.edit().putString("saved_route", json)
                    .putString("saved_from", saved.getString("last_from", ""))
                    .putString("saved_to", saved.getString("last_to", "")).apply()
                Toast.makeText(this, "Recorrido guardado para consultarlo después.", Toast.LENGTH_LONG).show()
            }
        }
        val savedFrom = saved.getString("saved_from", null)
        val savedTo = saved.getString("saved_to", null)
        if (!savedFrom.isNullOrBlank() && !savedTo.isNullOrBlank()) {
            action("CARGAR ÚLTIMO RECORRIDO GUARDADO") {
                originInput.setText(savedFrom); destinationInput.setText(savedTo)
                val json = saved.getString("saved_route", null)
                if (!json.isNullOrBlank()) {
                    runCatching {
                        val route = RoutePlanner.fromJson(json)
                        result.text = String.format(Locale("es", "AR"),
                            "RECORRIDO POR CAMINOS  %.1f km\nTiempo estimado  %s\nDistancia directa  %.1f km\nRumbo inicial  %.1f°",
                            route.distanceKm, RoutePlanner.durationLabel(route.durationSeconds),
                            route.directKm, route.initialBearing)
                        map.loadDataWithBaseURL("https://vigia.local/", RoutePlanner.mapHtml(route), "text/html", "UTF-8", null)
                    }.onFailure { Toast.makeText(this, "No se pudo abrir el recorrido guardado.", Toast.LENGTH_SHORT).show() }
                }
            }
        }
        card("CÓMO FUNCIONA") {
            addView(label("La ruta se calcula por la red vial de OpenStreetMap. Al calcular, los nombres de las localidades se envían a sus servicios públicos para buscar los puntos y resolver el camino. Se necesita conexión para buscar y cargar el mapa. Los recorridos guardados quedan en el teléfono.", 13, muted))
            addView(label("La distancia por caminos puede ser mayor que la distancia directa. El tiempo es una estimación y no reemplaza las indicaciones de navegación en vivo.", 12, muted))
        }
    }

    private fun openMapDownloadDialog() {
        val fields = listOf(
            Triple("Latitud del centro", "-33.0800", "lat"),
            Triple("Longitud del centro", "-63.2700", "lon"),
            Triple("Radio en kilómetros", "200", "radius"),
            Triple("Nivel máximo de detalle (8 a 13)", "12", "zoom")
        )
        val inputs = fields.map { item ->
            EditText(this).apply {
                hint = item.first
                setSingleLine(true)
                setText(item.second)
                inputType = android.text.InputType.TYPE_CLASS_NUMBER or
                    android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL or
                    android.text.InputType.TYPE_NUMBER_FLAG_SIGNED
                setTextColor(white)
                setHintTextColor(muted)
                setPadding(dp(12), dp(10), dp(12), dp(10))
                background = shape(panel, 9)
            }
        }
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(4))
        }
        form.addView(label("FUENTE: IGN · ARGENTINA", 11, accent, true))
        form.addView(label("Elegí el centro y la cobertura. La primera descarga está preparada para Chazón y 200 km; podés cambiarla por cualquier otra región.", 13, muted))
        inputs.forEachIndexed { index, input ->
            form.addView(label(fields[index].first.uppercase(Locale("es", "AR")), 10, muted, true))
            form.addView(input, LinearLayout.LayoutParams(-1, dp(48)).apply { bottomMargin = dp(8) })
        }
        AlertDialog.Builder(this)
            .setTitle("DESCARGAR CARTA TOPOGRÁFICA")
            .setView(form)
            .setNegativeButton("CANCELAR", null)
            .setPositiveButton("DESCARGAR", null)
            .create().also { dialog ->
                dialog.setOnShowListener {
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                        val lat = inputs[0].text.toString().trim().replace(',', '.').toDoubleOrNull()
                        val lon = inputs[1].text.toString().trim().replace(',', '.').toDoubleOrNull()
                        val radius = inputs[2].text.toString().trim().replace(',', '.').toDoubleOrNull()
                        val zoom = inputs[3].text.toString().trim().toIntOrNull()
                        if (lat == null || lon == null || radius == null || zoom == null ||
                            lat !in -80.0..80.0 || lon !in -180.0..180.0 || radius !in 5.0..500.0 || zoom !in 8..13) {
                            Toast.makeText(this, "Revisá las coordenadas, el radio (5–500 km) y el detalle (8–13).", Toast.LENGTH_LONG).show()
                            return@setOnClickListener
                        }
                        dialog.dismiss()
                        startIgnMapDownload(lat, lon, radius, zoom)
                    }
                }
                dialog.show()
            }
    }

    private fun startIgnMapDownload(lat: Double, lon: Double, radius: Double, zoom: Int) {
        val progress = ProgressDialog(this).apply {
            setTitle("DESCARGANDO CARTA DEL IGN")
            setMessage("Preparando la región…")
            setProgressStyle(ProgressDialog.STYLE_HORIZONTAL)
            isIndeterminate = false
            max = 100
            setCancelable(false)
            show()
        }
        Thread {
            try {
                val file = OfflineMapDownloader.download(this, lat, lon, radius, zoom) { done, total ->
                    runOnUiThread {
                        if (!isFinishing) {
                            progress.progress = (done * 100 / total).coerceIn(0, 100)
                            progress.setMessage("Descargando teselas topográficas: $done / $total")
                        }
                    }
                }
                runOnUiThread {
                    progress.dismiss()
                    mapLabeledFile = file
                    mapShowLabels = true
                    getSharedPreferences("vigia_maps", MODE_PRIVATE).edit()
                        .putString("labeled_path", file.absolutePath)
                        .putBoolean("show_labels", true)
                        .apply()
                    origin = null
                    destination = null
                    Toast.makeText(this, "Carta IGN descargada y guardada en el teléfono. Ya podés usarla sin internet.", Toast.LENGTH_LONG).show()
                    render()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    progress.dismiss()
                    AlertDialog.Builder(this)
                        .setTitle("NO SE PUDO DESCARGAR")
                        .setMessage(e.message ?: "Error de conexión con el servicio cartográfico.")
                        .setPositiveButton("ACEPTAR", null)
                        .show()
                }
            }
        }.start()
    }

    private fun pickOfflineMap(requestCode: Int) {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        startActivityForResult(intent, requestCode)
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
        paperEditor(title, "ANOTACIÓN RÁPIDA", listOf(Triple(hint, android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, false))) { values ->
            values.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() }?.let(done)
        }
    }

    private fun noteDialog() {
        paperEditor(
            "Nueva página",
            "BITÁCORA · DIARIO DE CAMPO",
            listOf(
                Triple("Título del registro", android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, false),
                Triple("Observaciones, detalles y descubrimientos…", android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, true)
            )
        ) { values ->
            val title = values.getOrNull(0)?.trim().orEmpty()
            val body = values.getOrNull(1)?.trim().orEmpty()
            if (title.isNotEmpty() && body.isNotEmpty()) {
                store.addNote(title, body)
                currentNoteIndex = (store.notes().size - 1).coerceAtLeast(0)
                render()
            } else {
                Toast.makeText(this, "Completá el título y las observaciones.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun gearDialog() {
        paperEditor(
            "Añadir equipo",
            "INVENTARIO DE EXPEDICIÓN",
            listOf(
                Triple("Nombre del elemento", android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, false),
                Triple("Cantidad", android.text.InputType.TYPE_CLASS_NUMBER, false)
            )
        ) { values ->
            val name = values.getOrNull(0)?.trim().orEmpty()
            val quantity = values.getOrNull(1)?.toIntOrNull() ?: 1
            if (name.isNotEmpty()) {
                store.addGear(name, quantity)
                render()
            } else Toast.makeText(this, "Escribí el nombre del elemento.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun paperEditor(
        title: String,
        subtitle: String,
        fields: List<Triple<String, Int, Boolean>>,
        onSave: (List<String>) -> Unit
    ) {
        val paper = Color.rgb(235, 226, 204)
        val ink = Color.rgb(48, 54, 43)
        val fadedInk = Color.rgb(105, 103, 85)
        val dialog = Dialog(this)
        val sheet = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(20), dp(22), dp(18))
            background = GradientDrawable().apply {
                setColor(paper)
                cornerRadius = dp(5).toFloat()
                setStroke(dp(1), Color.rgb(181, 169, 143))
            }
        }
        sheet.addView(TextView(this).apply {
            text = "V I G Í A     /     CUADERNO DE CAMPO"
            textSize = 10f
            setTextColor(Color.rgb(91, 112, 76))
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.08f
        })
        sheet.addView(TextView(this).apply {
            text = title
            textSize = 25f
            setTextColor(ink)
            setTypeface(null, Typeface.BOLD)
            setPadding(0, dp(9), 0, dp(2))
        })
        sheet.addView(TextView(this).apply {
            text = subtitle
            textSize = 10f
            setTextColor(fadedInk)
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, 0, dp(15))
        })
        val editors = mutableListOf<EditText>()
        fields.forEachIndexed { index, field ->
            val input = EditText(this).apply {
                hint = field.first
                inputType = field.second
                setTextColor(ink)
                setHintTextColor(Color.rgb(139, 132, 111))
                textSize = 16f
                setPadding(dp(10), dp(10), dp(10), dp(10))
                background = GradientDrawable().apply {
                    setColor(Color.rgb(242, 235, 219))
                    cornerRadius = dp(3).toFloat()
                    setStroke(dp(1), Color.rgb(202, 191, 166))
                }
                if (field.third) {
                    minLines = 7
                    gravity = Gravity.TOP
                }
            }
            sheet.addView(input, LinearLayout.LayoutParams(-1, if (field.third) dp(180) else dp(52)).apply {
                bottomMargin = dp(11)
            })
            editors += input
        }
        val buttons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            setPadding(0, dp(5), 0, 0)
        }
        val cancel = TextView(this).apply {
            text = "CERRAR"
            textSize = 12f
            setTextColor(fadedInk)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(15), dp(13), dp(15), dp(13))
            setOnClickListener { dialog.dismiss() }
        }
        val save = TextView(this).apply {
            text = "GUARDAR"
            textSize = 12f
            setTextColor(Color.rgb(239, 240, 222))
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(19), dp(13), dp(19), dp(13))
            background = GradientDrawable().apply {
                setColor(Color.rgb(66, 83, 57))
                cornerRadius = dp(4).toFloat()
            }
            setOnClickListener {
                onSave(editors.map { it.text.toString() })
                dialog.dismiss()
            }
        }
        buttons.addView(cancel)
        buttons.addView(save)
        sheet.addView(buttons)
        dialog.setContentView(sheet)
        dialog.window?.let { window ->
            window.setBackgroundDrawableResource(android.R.color.transparent)
            val width = (resources.displayMetrics.widthPixels - dp(30)).coerceAtMost(dp(440))
            window.setLayout(width, WindowManager.LayoutParams.WRAP_CONTENT)
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        dialog.show()
        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels - dp(30)).coerceAtMost(dp(440)),
            WindowManager.LayoutParams.WRAP_CONTENT
        )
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
                4103, 4104 -> {
                    val input = contentResolver.openInputStream(data.data!!)
                        ?: throw IllegalStateException("No se pudo abrir la carta.")
                    val folder = File(filesDir, "offline-maps").apply { mkdirs() }
                    val plain = requestCode == 4103
                    val target = File(folder, if (plain) "carta_sin_nombres.mbtiles" else "carta_con_nombres.mbtiles")
                    input.use { source -> target.outputStream().use { sink -> source.copyTo(sink) } }
                    val prefs = getSharedPreferences("vigia_maps", MODE_PRIVATE).edit()
                    if (plain) {
                        mapPlainFile = target
                        prefs.putString("plain_path", target.absolutePath)
                        mapShowLabels = false
                    } else {
                        mapLabeledFile = target
                        prefs.putString("labeled_path", target.absolutePath)
                        mapShowLabels = true
                    }
                    prefs.putBoolean("show_labels", mapShowLabels).apply()
                    origin = null
                    destination = null
                    Toast.makeText(this, "Carta importada y guardada en el teléfono.", Toast.LENGTH_LONG).show()
                    render()
                }
            }
        } catch (e: Exception) {
            Toast.makeText(this, e.message ?: "No se pudo completar la operación.", Toast.LENGTH_LONG).show()
        }
    }
}
