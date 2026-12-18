package pl.i40.launcher.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Binder
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Parcel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

/**
 * Radio FM w jednostkach FYT (aplikacja com.syu.radio).
 *
 * Częstotliwość i nazwę stacji (RDS) udostępnia systemowa usługa FYT „com.syu.ms”.
 * Interfejs odtworzony na podstawie otwartego projektu FYT-Launcher-Mod (com.syu.ipc.*):
 *  - IRemoteToolkit.getRemoteModule(1) → moduł radia,
 *  - IRemoteModule.register(callback, kod, 1) → powiadomienia o zmianach,
 *  - kody: 0 = pasmo, 1 = częstotliwość (np. 10650 = 106.50 MHz), 14/26 = nazwa stacji (PS).
 */
class FytRadio(private val context: Context) : ServiceConnection {

    data class State(
        val connected: Boolean = false,
        val info: RadioInfo = RadioInfo(),
        val lastCodes: String = "",
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state

    private var module: IBinder? = null
    private val worker = HandlerThread("fyt-radio").apply { start() }
    private val handler = Handler(worker.looper)
    private var bound = false

    private val callback = object : Binder() {
        override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            if (code == IBinder.INTERFACE_TRANSACTION) {
                reply?.writeString(DESC_CALLBACK)
                return true
            }
            if (code == 1) {
                return try {
                    data.enforceInterface(DESC_CALLBACK)
                    val updateCode = data.readInt()
                    val ints = data.createIntArray()
                    data.createFloatArray()
                    val strs = data.createStringArray()
                    onUpdate(updateCode, ints, strs)
                    true
                } catch (e: Exception) {
                    false
                }
            }
            return super.onTransact(code, data, reply, flags)
        }
    }

    fun connect() {
        if (bound) return
        try {
            context.packageManager.getPackageInfo(MS_PACKAGE, 0)
        } catch (e: Exception) {
            return // to nie jest radio FYT
        }
        val intent = Intent("com.syu.ms.toolkit").setPackage(MS_PACKAGE)
        bound = try {
            context.bindService(intent, this, Context.BIND_AUTO_CREATE)
        } catch (e: SecurityException) {
            false
        }
    }

    override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
        service ?: return
        handler.post {
            try {
                val m = getRemoteModule(service, MODULE_RADIO) ?: return@post
                module = m
                _state.value = _state.value.copy(connected = true)
                for (c in listOf(U_BAND, U_FREQ, U_RDS_CHANNEL_TEXT, U_PS_TEXT)) register(m, c)
            } catch (e: Exception) {
                _state.value = _state.value.copy(connected = false)
            }
        }
    }

    override fun onServiceDisconnected(name: ComponentName?) {
        module = null
        _state.value = _state.value.copy(connected = false)
        bound = false
        handler.postDelayed({ connect() }, 2000)
    }

    /** Poprzednia / następna zapisana stacja. Zwraca false, gdy radio FYT niedostępne. */
    fun prevStation(): Boolean = cmd(C_PREV_CHANNEL)
    fun nextStation(): Boolean = cmd(C_NEXT_CHANNEL)

    private fun cmd(code: Int): Boolean {
        val m = module ?: return false
        handler.post {
            val data = Parcel.obtain()
            try {
                data.writeInterfaceToken(DESC_MODULE)
                data.writeInt(code)
                data.writeIntArray(null)
                data.writeFloatArray(null)
                data.writeStringArray(null)
                m.transact(1, data, null, IBinder.FLAG_ONEWAY)
            } catch (_: Exception) {
            } finally {
                data.recycle()
            }
        }
        return true
    }

    private fun onUpdate(code: Int, ints: IntArray?, strs: Array<String?>?) {
        val cur = _state.value
        val codes = (cur.lastCodes + " $code").takeLast(60)
        when (code) {
            U_FREQ -> {
                val f = ints?.firstOrNull() ?: return
                val text = when {
                    f > 5000 -> String.format(Locale.US, "%.2f", f / 100.0)  // FM, np. 10650
                    f > 100 -> "$f"                                            // AM w kHz
                    else -> return
                }
                // Inna częstotliwość = inna stacja: czekamy na nowe RDS.
                val station = if (text == cur.info.frequency) cur.info.station else null
                _state.value = cur.copy(info = RadioInfo(text, station), lastCodes = codes)
            }
            U_RDS_CHANNEL_TEXT, U_PS_TEXT -> {
                val ps = strs?.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() } ?: return
                _state.value = cur.copy(info = cur.info.copy(station = ps), lastCodes = codes)
            }
            else -> _state.value = cur.copy(lastCodes = codes)
        }
    }

    private fun getRemoteModule(toolkit: IBinder, moduleCode: Int): IBinder? {
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            data.writeInterfaceToken(DESC_TOOLKIT)
            data.writeInt(moduleCode)
            toolkit.transact(1, data, reply, 0)
            reply.readException()
            return reply.readStrongBinder()
        } finally {
            reply.recycle()
            data.recycle()
        }
    }

    private fun register(m: IBinder, updateCode: Int) {
        val data = Parcel.obtain()
        try {
            data.writeInterfaceToken(DESC_MODULE)
            data.writeStrongBinder(callback)
            data.writeInt(updateCode)
            data.writeInt(1) // 1 = od razu wyślij aktualną wartość
            m.transact(3, data, null, IBinder.FLAG_ONEWAY)
        } finally {
            data.recycle()
        }
    }

    fun diagnostics(): String {
        val s = _state.value
        return "Usługa FYT (com.syu.ms): " + (if (s.connected) "połączono" else "brak połączenia") +
            "\nCzęstotliwość: " + (s.info.frequency ?: "—") +
            "\nStacja (RDS): " + (s.info.station ?: "—") +
            "\nOstatnie kody: " + s.lastCodes.ifBlank { "—" }
    }

    companion object {
        private const val MS_PACKAGE = "com.syu.ms"
        private const val DESC_TOOLKIT = "com.syu.ipc.IRemoteToolkit"
        private const val DESC_MODULE = "com.syu.ipc.IRemoteModule"
        private const val DESC_CALLBACK = "com.syu.ipc.IModuleCallback"
        private const val MODULE_RADIO = 1

        private const val U_BAND = 0
        private const val U_FREQ = 1
        private const val U_RDS_CHANNEL_TEXT = 14
        private const val U_PS_TEXT = 26

        private const val C_NEXT_CHANNEL = 0
        private const val C_PREV_CHANNEL = 1
    }
}
