package com.example.hamgurgueseria_monchosos.ui.gastos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.hamgurgueseria_monchosos.data.gastos.BalanceGastos
import com.example.hamgurgueseria_monchosos.data.gastos.Gasto
import com.example.hamgurgueseria_monchosos.data.gastos.GastosRepository
import com.example.hamgurgueseria_monchosos.data.remoto.mensajeDeError
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class GastosUiState(
    /** Primer día del mes que se ve. */
    val mes: Calendar = primerDiaDelMes(Calendar.getInstance()),
    val balance: BalanceGastos? = null,
    val cargando: Boolean = true,
    val guardando: Boolean = false,
    val error: String? = null,
) {
    val titulo: String
        get() = SimpleDateFormat("LLLL yyyy", Locale.forLanguageTag("es-MX")).format(mes.time)
            .replaceFirstChar { it.uppercase() }

    val esMesActual: Boolean get() = mes == primerDiaDelMes(Calendar.getInstance())
}

class GastosViewModel(private val repo: GastosRepository) : ViewModel() {
    private val _estado = MutableStateFlow(GastosUiState())
    val estado: StateFlow<GastosUiState> = _estado.asStateFlow()
    private var consulta: Job? = null

    fun refrescar() {
        val mes = _estado.value.mes
        consulta?.cancel()
        consulta = viewModelScope.launch {
            _estado.update { it.copy(cargando = it.balance == null) }
            runCatching { repo.balanceDelMes(mes) }
                .onSuccess { b -> _estado.update { it.copy(balance = b, cargando = false, error = null) } }
                .onFailure { e -> _estado.update { it.copy(cargando = false, error = mensajeDeError(e)) } }
        }
    }

    /** -1 = mes anterior, +1 = siguiente (no pasa del mes actual). */
    fun moverMes(delta: Int) {
        val nuevo = (_estado.value.mes.clone() as Calendar).apply { add(Calendar.MONTH, delta) }
        if (nuevo.after(primerDiaDelMes(Calendar.getInstance()))) return
        _estado.update { it.copy(mes = nuevo, balance = null, cargando = true) }
        refrescar()
    }

    fun guardar(g: Gasto) = cambiar { repo.guardar(g) }

    fun eliminar(g: Gasto) = cambiar { repo.eliminar(g) }

    fun descartarError() = _estado.update { it.copy(error = null) }

    private fun cambiar(accion: suspend () -> Unit) {
        viewModelScope.launch {
            _estado.update { it.copy(guardando = true) }
            runCatching { accion() }
                .onSuccess { refrescar() }
                .onFailure { e -> _estado.update { it.copy(error = mensajeDeError(e)) } }
            _estado.update { it.copy(guardando = false) }
        }
    }
}

private fun primerDiaDelMes(c: Calendar): Calendar = (c.clone() as Calendar).apply {
    set(Calendar.DAY_OF_MONTH, 1)
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}
