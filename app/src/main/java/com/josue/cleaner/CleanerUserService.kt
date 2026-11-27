package com.josue.cleaner

import android.os.Process

/** Runs a small allowlist of maintenance operations in Shizuku's user-service process. */
class CleanerUserService : ICleanerUserService.Stub() {

    override fun execute(operation: String, argument: String): String {
        val command = when (operation) {
            "list_user_apps" -> arrayOf("pm", "list", "packages", "-3")
            "compile_app" -> {
                if (!PACKAGE_NAME.matches(argument)) {
                    return "❌ Nombre de paquete no válido."
                }
                arrayOf("pm", "compile", "-m", "speed", "-f", argument)
            }
            else -> return "❌ Operación no permitida."
        }

        return try {
            val process = ProcessBuilder(*command)
                .redirectErrorStream(true)
                .start()
            val output = process.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val exitCode = process.waitFor()
            "UID del servicio: ${Process.myUid()}\nCódigo de salida: $exitCode\n$output".trimEnd()
        } catch (e: Exception) {
            "❌ Falló el comando permitido: ${e.message ?: e.javaClass.simpleName}"
        }
    }

    private companion object {
        val PACKAGE_NAME = Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+")
    }
}
