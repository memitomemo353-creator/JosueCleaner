package com.josue.cleaner

import android.app.Activity
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuRemoteProcess
import java.io.BufferedReader
import java.io.InputStreamReader

class MainActivity : Activity() {

    private lateinit var resultado: TextView
    private val REQUEST_CODE_SHIZUKU = 1001

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 40, 40, 40)
        }

        val titulo = TextView(this).apply {
            text = "⚡ JosueCleaner PRO (Shizuku Mode)"
            textSize = 22f
            setPadding(0, 0, 0, 20)
        }

        resultado = TextView(this).apply {
            text = "Estado de Shizuku: Desconocido..."
            textSize = 14f
        }

        val scroll = ScrollView(this)
        scroll.addView(resultado)

        val btnPermiso = Button(this).apply {
            text = "1. Pedir Permiso a Shizuku"
            setOnClickListener { pedirPermisoShizuku() }
        }

        val btnEscanear = Button(this).apply {
            text = "2. Escanear Apps (Bloatware)"
            setOnClickListener { escanearApps() }
        }

        val btnPotenciar = Button(this).apply {
            text = "3. Potenciar App (Ejemplo)"
            setOnClickListener { ejecutarComandoShizuku("pm compile -m speed -f com.android.chrome") }
        }

        layout.addView(titulo)
        layout.addView(btnPermiso)
        layout.addView(btnEscanear)
        layout.addView(btnPotenciar)
        layout.addView(scroll)

        setContentView(layout)
        
        verificarEstadoShizuku()
    }

    private fun verificarEstadoShizuku() {
        if (Shizuku.isPreV11() || Shizuku.getVersion() < 11) {
            resultado.text = "❌ Shizuku no está instalado o es muy viejo."
            return
        }

        if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
            resultado.text = "✅ Shizuku ACTIVO. Modo Dios habilitado."
        } else {
            resultado.text = "⚠️ Falta dar permisos a Shizuku."
        }
    }

    private fun pedirPermisoShizuku() {
        if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            Shizuku.requestPermission(REQUEST_CODE_SHIZUKU)
        } else {
            Toast.makeText(this, "Ya tienes permisos", Toast.LENGTH_SHORT).show()
        }
    }

    private fun ejecutarComandoShizuku(comando: String) {
        if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Primero da permisos a Shizuku", Toast.LENGTH_SHORT).show()
            return
        }

        resultado.append("\n\n> Ejecutando: $comando\n")
        
        try {
            val process: ShizukuRemoteProcess = Shizuku.newProcess(arrayOf("sh", "-c", comando), null, null)
            val reader = BufferedReader(InputStreamReader(process.inputStream))
            var line: String?
            
            while (reader.readLine().also { line = it } != null) {
                resultado.append("$line\n")
            }
            process.waitFor()
            resultado.append("> Comando terminado.\n")
        } catch (e: Exception) {
            resultado.append("❌ Error: ${e.message}\n")
        }
    }

    private fun escanearApps() {
        ejecutarComandoShizuku("pm list packages -3")
    }
}