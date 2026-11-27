package com.josue.cleaner

import android.app.Activity
import android.content.ComponentName
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.IBinder
import android.os.RemoteException
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import rikka.shizuku.Shizuku
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MainActivity : Activity() {

    private lateinit var resultado: TextView
    private lateinit var estado: TextView
    private val requestCodeShizuku = 1001
    private val executor: ExecutorService = Executors.newSingleThreadExecutor()

    @Volatile
    private var userService: ICleanerUserService? = null
    private var userServiceBound = false
    private var pendingOperation: Pair<String, String>? = null

    private val userServiceArgs by lazy {
        Shizuku.UserServiceArgs(ComponentName(this, CleanerUserService::class.java))
            .daemon(false)
            .processNameSuffix("cleaner")
            .version(1)
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        runOnUiThread { actualizarEstadoShizuku() }
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        runOnUiThread {
            userService = null
            userServiceBound = false
            actualizarEstadoShizuku()
        }
    }

    private val permissionResultListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == requestCodeShizuku) {
            runOnUiThread {
                actualizarEstadoShizuku()
                if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    Toast.makeText(this, "Permiso de Shizuku concedido", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "Permiso de Shizuku denegado", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private val userServiceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            val remote = ICleanerUserService.Stub.asInterface(binder)
            userService = remote
            userServiceBound = true
            val operation = pendingOperation
            pendingOperation = null
            if (operation != null) ejecutarOperacion(operation.first, operation.second)
        }

        override fun onServiceDisconnected(name: ComponentName) {
            userService = null
            userServiceBound = false
            runOnUiThread { agregarResultado("\n⚠️ Se desconectó el servicio de Shizuku.\n") }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 40, 40, 40)
        }

        val titulo = TextView(this).apply {
            text = "⚡ JosueCleaner PRO (Shizuku)"
            textSize = 22f
            setPadding(0, 0, 0, 16)
        }

        estado = TextView(this).apply {
            text = "Conectando con Shizuku…"
            textSize = 16f
            setPadding(0, 0, 0, 16)
        }

        resultado = TextView(this).apply {
            text = "Resultados aparecerán aquí."
            textSize = 14f
        }

        val scroll = ScrollView(this).apply { addView(resultado) }
        val btnPermiso = Button(this).apply {
            text = "1. Solicitar permiso de Shizuku"
            setOnClickListener { pedirPermisoShizuku() }
        }
        val btnEscanear = Button(this).apply {
            text = "2. Escanear apps de usuario"
            setOnClickListener { solicitarOperacion("list_user_apps", "") }
        }
        val btnOptimizar = Button(this).apply {
            text = "3. Optimizar Chrome (ejemplo)"
            setOnClickListener { solicitarOperacion("compile_app", "com.android.chrome") }
        }

        layout.addView(titulo)
        layout.addView(estado)
        layout.addView(btnPermiso)
        layout.addView(btnEscanear)
        layout.addView(btnOptimizar)
        layout.addView(scroll, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            0,
            1f
        ))
        setContentView(layout)

        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        Shizuku.addRequestPermissionResultListener(permissionResultListener)
        actualizarEstadoShizuku()
    }

    private fun actualizarEstadoShizuku() {
        if (!Shizuku.pingBinder()) {
            estado.text = "❌ Shizuku no está conectado. Inicia el servicio de Shizuku y vuelve a abrir la app."
            return
        }

        try {
            if (Shizuku.isPreV11() || Shizuku.getVersion() < 11) {
                estado.text = "❌ La versión del servicio Shizuku no es compatible."
            } else if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                estado.text = "✅ Shizuku conectado y permiso concedido."
            } else {
                estado.text = "⚠️ Shizuku conectado; falta conceder permiso."
            }
        } catch (e: RuntimeException) {
            estado.text = "⚠️ Esperando conexión con Shizuku: ${e.message ?: "error desconocido"}"
        }
    }

    private fun pedirPermisoShizuku() {
        if (!Shizuku.pingBinder()) {
            Toast.makeText(this, "Inicia Shizuku y vuelve a intentarlo", Toast.LENGTH_LONG).show()
            return
        }
        try {
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, "El permiso ya está concedido", Toast.LENGTH_SHORT).show()
            } else {
                Shizuku.requestPermission(requestCodeShizuku)
            }
        } catch (e: RuntimeException) {
            Toast.makeText(this, "No se pudo solicitar permiso: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun solicitarOperacion(operation: String, argument: String) {
        if (!Shizuku.pingBinder()) {
            Toast.makeText(this, "Shizuku no está conectado", Toast.LENGTH_LONG).show()
            return
        }
        try {
            if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, "Concede primero el permiso de Shizuku", Toast.LENGTH_LONG).show()
                return
            }
            if (userService != null) {
                ejecutarOperacion(operation, argument)
            } else {
                pendingOperation = operation to argument
                agregarResultado("\nConectando servicio privilegiado de forma segura…\n")
                Shizuku.bindUserService(userServiceArgs, userServiceConnection)
            }
        } catch (e: Exception) {
            pendingOperation = null
            agregarResultado("\n❌ No se pudo iniciar el servicio: ${e.message}\n")
        }
    }

    private fun ejecutarOperacion(operation: String, argument: String) {
        agregarResultado("\n> Operación: $operation\n")
        executor.execute {
            try {
                val result = userService?.execute(operation, argument)
                    ?: "El servicio remoto no está disponible."
                runOnUiThread { agregarResultado(result + "\n") }
            } catch (e: RemoteException) {
                runOnUiThread { agregarResultado("❌ Error IPC de Shizuku: ${e.message}\n") }
            } catch (e: Exception) {
                runOnUiThread { agregarResultado("❌ Error: ${e.message}\n") }
            }
        }
    }

    private fun agregarResultado(text: String) {
        if (!isFinishing && ::resultado.isInitialized) resultado.append(text)
    }

    override fun onDestroy() {
        Shizuku.removeBinderReceivedListener(binderReceivedListener)
        Shizuku.removeBinderDeadListener(binderDeadListener)
        Shizuku.removeRequestPermissionResultListener(permissionResultListener)
        if (userServiceBound) {
            try {
                Shizuku.unbindUserService(userServiceArgs, userServiceConnection, true)
            } catch (_: Exception) {
                // The Shizuku server may have stopped while this Activity was closing.
            }
        }
        executor.shutdownNow()
        super.onDestroy()
    }
}
