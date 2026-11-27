package com.josue.cleaner

import android.os.RemoteException

/** Narrow IPC interface: callers can request only the operations implemented by the service. */
interface ICleanerUserService {
    @Throws(RemoteException::class)
    fun execute(operation: String, argument: String): String
}
