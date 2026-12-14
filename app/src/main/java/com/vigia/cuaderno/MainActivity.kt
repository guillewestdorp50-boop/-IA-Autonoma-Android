package com.vigia.cuaderno

import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var store: Store
    private lateinit var root: LinearLayout
    private lateinit var content: LinearLayout
    private var page = 0
    private var currentNoteIndex = 0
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
        val notes = store.notes()
        section("BITÁCORA", "CUADERNO DE CAMPO · Tus observaciones, escritas a mano en cada página.")
        if (notes.isEmpty()) {
            val cover = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(26), dp(34), dp(26), dp(34))
                background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.rgb(75, 48, 31), Color.rgb(112, 75, 43), Color.rgb(63, 42, 30))
                ).apply { cornerRadius = dp(12).toFloat(); setStroke(dp(2), Color.rgb(151, 112, 70)) }
            }
            cover.addView(label("V I G Í A", 14, Color.rgb(231, 207, 158), true).apply { gravity = Gravity.CENTER })
            cover.addView(label("CUADERNO DE CAMPO", 23, Color.rgb(245, 226, 188), true).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(16), 0, dp(10))
            })
            cover.addView(label("OBSERVACIONES · DESCUBRIMIENTOS · NATURALEZA", 9, Color.rgb(221, 195, 150)).apply { gravity = Gravity.CENTER })
            cover.addView(label("Un cuaderno nuevo espera tus primeras anotaciones.", 14, Color.rgb(239, 222, 190)).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(30), 0, dp(18))
            })
            content.addView(cover, LinearLayout.LayoutParams(-1, dp(390)).apply { bottomMargin = dp(12) })
            action("＋  ABRIR Y ESCRIBIR LA PRIMERA PÁGINA") { noteDialog() }
            return
        }

        currentNoteIndex = currentNoteIndex.coerceIn(0, notes.lastIndex)
        val note = notes[currentNoteIndex]
        val leather = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(12), dp(10), dp(12))
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.rgb(55, 37, 27), Color.rgb(91, 61, 39), Color.rgb(48, 34, 27))
            ).apply { cornerRadius = dp(13).toFloat(); setStroke(dp(2), Color.rgb(135, 98, 62)) }
            elevation = dp(7).toFloat()
        }
        leather.addView(label("V I G Í A     ·     DIARIO DE EXPLORACIÓN", 9, Color.rgb(228, 202, 159), true).apply {
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(9))
        })
        val openBook = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = shape(Color.rgb(221, 208, 177), 5)
            setPadding(dp(5), dp(6), dp(8), dp(6))
            cameraDistance = 12000f
        }
        val spine = View(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.rgb(160, 143, 111))
                cornerRadius = dp(2).toFloat()
            }
        }
        openBook.addView(spine, LinearLayout.LayoutParams(dp(5), -1))
        val paper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(17), dp(18), dp(14), dp(15))
            background = GradientDrawable().apply {
                setColor(Color.rgb(244, 237, 215))
                cornerRadius = dp(3).toFloat()
                setStroke(dp(1), Color.rgb(204, 190, 157))
            }
            elevation = dp(2).toFloat()
        }
        paper.addView(label("BITÁCORA  /  REGISTRO ${notes.size - currentNoteIndex}", 9, Color.rgb(112, 111, 86), true))
        paper.addView(label(note.title, 24, Color.rgb(56, 58, 45), true).apply {
            typeface = Typeface.create("cursive", Typeface.NORMAL)
            setPadding(0, dp(15), 0, dp(7))
        })
        val stamp = runCatching {
            SimpleDateFormat("dd 'de' MMMM 'de' yyyy · HH:mm", Locale("es", "AR")).format(Date(note.stamp.toLong()))
        }.getOrDefault("Fecha de registro")
        paper.addView(label(stamp, 10, Color.rgb(126, 117, 91)).apply {
            setPadding(0, 0, 0, dp(15))
        })
        paper.addView(label(note.body, 21, Color.rgb(54, 62, 48)).apply {
            typeface = Typeface.create("cursive", Typeface.NORMAL)
            setLineSpacing(dp(5).toFloat(), 1.02f)
            setPadding(0, dp(5), 0, dp(14))
        })
        paper.addView(View(this).apply { setBackgroundColor(Color.rgb(196, 184, 153)) },
            LinearLayout.LayoutParams(-1, dp(1)))
        paper.addView(label("VIGÍA  ·  NOTAS DE CAMPO", 8, Color.rgb(133, 124, 99)).apply {
            gravity = Gravity.END
            setPadding(0, dp(10), 0, 0)
        })
        openBook.addView(paper, LinearLayout.LayoutParams(0, -2, 1f))
        leather.addView(openBook, LinearLayout.LayoutParams(-1, -2))
        leather.addView(label("DESLIZÁ LA PÁGINA O USÁ LAS FLECHAS PARA RECORRER EL CUADERNO", 8, Color.rgb(225, 201, 164)).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, 0)
        })
        var downX = 0f
        openBook.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> { downX = event.x; true }
                MotionEvent.ACTION_UP -> {
                    val delta = event.x - downX
                    if (kotlin.math.abs(delta) > dp(45)) {
                        turnNotebookPage(if (delta < 0) 1 else -1, openBook, notes.size)
                    }
                    true
                }
                else -> true
            }
        }
        content.addView(leather, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val previous = Button(this).apply {
            text = "‹  ANTERIOR"
            isAllCaps = false
            textSize = 11f
            isEnabled = currentNoteIndex < notes.lastIndex
            setTextColor(if (isEnabled) Color.rgb(35, 47, 39) else muted)
            background = shape(if (isEnabled) accent else panel, 10)
            setOnClickListener { turnNotebookPage(-1, openBook, notes.size) }
        }
        val counter = label("PÁGINA ${currentNoteIndex + 1} / ${notes.size}", 10, muted, true).apply { gravity = Gravity.CENTER }
        val next = Button(this).apply {
            text = "SIGUIENTE  ›"
            isAllCaps = false
            textSize = 11f
            isEnabled = currentNoteIndex > 0
            setTextColor(if (isEnabled) Color.rgb(35, 47, 39) else muted)
            background = shape(if (isEnabled) accent else panel, 10)
            setOnClickListener { turnNotebookPage(1, openBook, notes.size) }
        }
        controls.addView(previous, LinearLayout.LayoutParams(0, dp(46), 1f).apply { marginEnd = dp(5) })
        controls.addView(counter, LinearLayout.LayoutParams(dp(92), dp(46)))
        controls.addView(next, LinearLayout.LayoutParams(0, dp(46), 1f).apply { marginStart = dp(5) })
        content.addView(controls, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
        action("＋  NUEVA ANOTACIÓN") { noteDialog() }
        action("ELIMINAR ESTA PÁGINA") {
            confirmDelete("¿Eliminar esta anotación del cuaderno?") {
                store.deleteNote(note.id)
                currentNoteIndex = 0
                render()
            }
        }
    }

    private fun turnNotebookPage(direction: Int, sheet: View, total: Int) {
        val target = (currentNoteIndex + direction).coerceIn(0, total - 1)
        if (target == currentNoteIndex) return
        sheet.pivotX = if (direction > 0) 0f else sheet.width.toFloat()
        sheet.pivotY = sheet.height / 2f
        sheet.animate().rotationY(if (direction > 0) -72f else 72f).setDuration(170)
            .withEndAction {
                currentNoteIndex = target
                render()
            }.start()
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
                currentNoteIndex = 0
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
            }
        } catch (e: Exception) {
            Toast.makeText(this, e.message ?: "No se pudo completar la operación.", Toast.LENGTH_LONG).show()
        }
    }
}
