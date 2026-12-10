package com.example.hamgurgueseria_monchosos.ui.gastos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.hamgurgueseria_monchosos.data.formatearCentavos
import com.example.hamgurgueseria_monchosos.data.formatearFechaLarga
import com.example.hamgurgueseria_monchosos.data.formatearHora
import com.example.hamgurgueseria_monchosos.data.gastos.BalanceGastos
import com.example.hamgurgueseria_monchosos.data.gastos.Gasto
import com.example.hamgurgueseria_monchosos.data.inicioDelDia
import com.example.hamgurgueseria_monchosos.data.pedidos.MetodoPago
import com.example.hamgurgueseria_monchosos.ui.comun.ActualizarPeriodicamente
import com.example.hamgurgueseria_monchosos.ui.comun.AvisoError
import com.example.hamgurgueseria_monchosos.ui.comun.EncabezadoSeccion
import com.example.hamgurgueseria_monchosos.ui.comun.Panel
import com.example.hamgurgueseria_monchosos.ui.comun.PanelDestacado

/** Lo cobrado en el mes, lo que se gastó y lo que queda; aquí se registran los gastos del día a día. */
@Composable
fun GastosScreen(vm: GastosViewModel) {
    val s by vm.estado.collectAsStateWithLifecycle()
    // rememberSaveable: si el teléfono gira, el formulario abierto sigue abierto.
    var editandoId by rememberSaveable { mutableStateOf<Long?>(null) }
    var creando by rememberSaveable { mutableStateOf(false) }
    val editando = editandoId?.let { id -> s.balance?.gastos?.firstOrNull { it.id == id } }
    // El otro teléfono también registra gastos y ventas.
    ActualizarPeriodicamente(cadaMs = 30_000) { vm.refrescar() }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.moverMes(-1) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Mes anterior")
                }
                Text(s.titulo, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                IconButton(onClick = { vm.moverMes(+1) }, enabled = !s.esMesActual) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Mes siguiente")
                }
            }
            AvisoError(s.error, onDescartar = vm::descartarError, onReintentar = vm::refrescar)

            val b = s.balance
            when {
                s.cargando -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                b != null -> Contenido(b, onAbrir = { editandoId = it.id })
            }
        }

        // Solo se registran gastos del mes en curso (con la fecha y hora de ahora).
        if (s.esMesActual) {
            ExtendedFloatingActionButton(
                onClick = { if (!s.guardando) creando = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Registrar gasto") },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            )
        }
    }

    if (creando || editando != null) {
        GastoDialog(
            inicial = editando,
            balance = s.balance,
            onGuardar = { vm.guardar(it); creando = false; editandoId = null },
            onEliminar = { vm.eliminar(it); editandoId = null },
            onCerrar = { creando = false; editandoId = null },
        )
    }
}

@Composable
private fun Contenido(b: BalanceGastos, onAbrir: (Gasto) -> Unit) {
    val porDia = b.gastos.groupBy { inicioDelDia(it.fecha) }
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "balance") { Balance(b) }

        if (b.porCategoria.isNotEmpty()) {
            item(key = "categorias") {
                Panel(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("En qué se fue", style = MaterialTheme.typography.titleMedium)
                        b.porCategoria.forEach { (c, total) -> Renglon(c.etiqueta, formatearCentavos(total)) }
                    }
                }
            }
        }

        if (b.gastos.isEmpty()) {
            item(key = "vacio") {
                Text(
                    "No hay gastos registrados en este mes.\nRegistra aquí el gas, la gasolina, el garrafón…",
                    Modifier.fillMaxWidth().padding(24.dp),
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        porDia.forEach { (dia, gastos) ->
            item(key = "dia-$dia") {
                EncabezadoSeccion("${formatearFechaLarga(dia)} · ${formatearCentavos(gastos.sumOf { it.monto })}")
            }
            items(gastos, key = { it.id }) { g -> GastoFila(g, onClick = { onAbrir(g) }) }
        }
    }
}

@Composable
private fun Balance(b: BalanceGastos) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PanelDestacado(Modifier.fillMaxWidth()) {
            Text("Queda de lo cobrado", style = MaterialTheme.typography.bodySmall)
            Text(formatearCentavos(b.disponible), style = MaterialTheme.typography.displaySmall)
            Text(
                "Cobrado ${formatearCentavos(b.totalCobrado)} − gastos ${formatearCentavos(b.totalGastos)}",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Panel(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Renglon("Efectivo cobrado", formatearCentavos(b.cobrado[MetodoPago.EFECTIVO] ?: 0))
                Renglon("Transferencia y tarjeta", formatearCentavos(b.totalCobrado - (b.cobrado[MetodoPago.EFECTIVO] ?: 0)))
                Renglon("− Gastos", formatearCentavos(b.totalGastos))
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                Renglon("Queda en caja", formatearCentavos(b.enCaja), colorDe(b.enCaja), negrita = true)
                Renglon("Queda en la cuenta", formatearCentavos(b.enCuenta), colorDe(b.enCuenta), negrita = true)
            }
        }
    }
}

@Composable
private fun GastoFila(g: Gasto, onClick: () -> Unit) {
    Panel(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(g.categoria.etiqueta, style = MaterialTheme.typography.titleSmall)
                val detalle = listOf(formatearHora(g.fecha), g.metodo.etiqueta, g.descripcion)
                    .filter { it.isNotBlank() }.joinToString(" · ")
                Text(
                    detalle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(formatearCentavos(g.monto), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun Renglon(etiqueta: String, valor: String, color: Color = Color.Unspecified, negrita: Boolean = false) {
    val peso = if (negrita) FontWeight.SemiBold else null
    Row {
        Text(etiqueta, Modifier.weight(1f), color = color, fontWeight = peso)
        Text(valor, color = color, fontWeight = peso)
    }
}

@Composable
private fun colorDe(monto: Long): Color = if (monto < 0) MaterialTheme.colorScheme.error else Color.Unspecified
