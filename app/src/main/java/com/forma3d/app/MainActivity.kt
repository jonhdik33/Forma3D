package com.forma3d.app

import android.os.Bundle
import android.net.Uri
import android.provider.OpenableColumns
import android.graphics.Color
import android.view.Gravity
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import java.io.ByteArrayOutputStream

class MainActivity : ComponentActivity() {
    private lateinit var view3d: MeshGLView
    private lateinit var status: TextView
    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) importStl(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(17,21,29)
        window.navigationBarColor = Color.rgb(17,21,29)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(14, 12, 14, 10)
            setBackgroundColor(Color.rgb(17,21,29))
        }
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(TextView(this).apply {
            text = "Forma 3D"; textSize = 23f; setTextColor(Color.WHITE)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }, LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(Button(this).apply { text = "Импорт STL"; setOnClickListener { picker.launch(arrayOf("*/*")) } })
        root.addView(top)
        status = TextView(this).apply {
            text = "Открой STL-модель, чтобы начать"; textSize = 13f
            setTextColor(Color.rgb(146,156,175)); setPadding(2, 10, 2, 10)
        }
        root.addView(status)
        view3d = MeshGLView(this)
        root.addView(view3d, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(Button(this).apply {
            text = "Сбросить камеру"; setOnClickListener { view3d.resetCamera() }
        })
        setContentView(root)
    }

    private fun importStl(uri: Uri) {
        status.text = "Загрузка модели…"
        Thread {
            try {
                val bytes = contentResolver.openInputStream(uri)!!.use { input ->
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(65536)
                    while (true) { val n = input.read(buf); if (n < 0) break; out.write(buf, 0, n) }
                    out.toByteArray()
                }
                val mesh = StlParser.parse(bytes)
                val name = contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                    if (it.moveToFirst()) it.getString(0) else "STL"
                } ?: "STL"
                runOnUiThread { view3d.setMesh(mesh); status.text = "$name • ${mesh.triangleCount} треугольников" }
            } catch (e: Exception) {
                runOnUiThread { status.text = "Ошибка импорта: ${e.message ?: "неверный STL"}" }
            }
        }.start()
    }
}
