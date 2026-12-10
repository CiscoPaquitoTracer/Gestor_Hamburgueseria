package com.example.hamgurgueseria_monchosos.ui.gastos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.hamgurgueseria_monchosos.data.formatearCentavos
import com.example.hamgurgueseria_monchosos.data.formatearFechaHora
import com.example.hamgurgueseria_monchosos.data.gastos.BalanceGastos
import com.example.hamgurgueseria_monchosos.data.gastos.CategoriaGasto
import com.example.hamgurgueseria_monchosos.data.gastos.Gasto
import com.example.hamgurgueseria_monchosos.data.parsearPesos
import com.example.hamgurgueseria_monchosos.data.pedidos.MetodoPago
import com.example.hamgurgueseria_monchosos.ui.comun.DialogoConfirmar

/**
 * Registrar o corregir un gasto. Muestra cuánto queda de lo cobrado en el mes con ese método
 * de pago y avisa (sin impedirlo) si el gasto es mayor: pudo salir de la bolsa de alguien.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GastoDialog(
    inicial: Gasto?,
    balance: BalanceGastos?,
    onGuardar: (Gasto) -> Unit,
    onEliminar: (Gasto) -> Unit,
    onCerrar: () -> Unit,
) {
    val base = inicial ?: Gasto()
    // rememberSaveable: lo escrito no se pierde si el teléfono gira.
    var montoTexto by rememberSaveable { mutableStateOf(if (base.monto > 0) formatearCentavos(base.monto).removePrefix("$") else "") }
    var categoria by rememberSaveable { mutableStateOf(inicial?.categoria) }
    var descripcion by rememberSaveable { mutableStateOf(base.descripcion) }
    var metodo by rememberSaveable { mutableStateOf(base.metodo) }
    var confirmarEliminar by rememberSaveable { mutableStateOf(false) }

    val monto = parsearPesos(montoTexto)
    val montoValido = monto != null && monto > 0
    // Si se está corrigiendo, lo que ya se había gastado con ese método vuelve a contar como disponible.
    val disponible = balance?.let {
        it.disponiblePara(metodo) + if (inicial != null && inicial.metodo == metodo) inicial.monto else 0
    }
    val valido = montoValido && categoria != null &&
        (categoria != CategoriaGasto.OTRO || descripcion.isNotBlank())

    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text(if (inicial == null) "Registrar gasto" else "Editar gasto") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (inicial != null) {
                    Text(
                        formatearFechaHora(inicial.fecha),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedTextField(
                    value = montoTexto,
                    onValueChange = { montoTexto = it },
                    label = { Text("Monto") },
                    prefix = { Text("$") },
                    singleLine = true,
                    isError = montoTexto.isNotBlank() && !montoValido,
                    supportingText = if (montoTexto.isNotBlank() && !montoValido) {
                        { Text("Escribe un monto válido, ej. 150 o 89.50") }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )

                Text("¿En qué se gastó?", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CategoriaGasto.entries.forEach { c ->
                        FilterChip(categoria == c, { categoria = c }, { Text(c.etiqueta) })
                    }
                }

                OutlinedTextField(
                    value = descripcion,
                    onValueChange = { descripcion = it },
                    label = { Text(if (categoria == CategoriaGasto.OTRO) "Detalle (obligatorio)" else "Detalle (opcional)") },
                    placeholder = { Text("Ej. garrafón, cloro, bolsas") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )

                Text("¿Con qué se pagó?", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetodoPago.entries.forEach { m ->
                        FilterChip(metodo == m, { metodo = m }, { Text(m.etiqueta) })
                    }
                }

                disponible?.let { d ->
                    val lugar = if (metodo == MetodoPago.EFECTIVO) "en caja" else "en la cuenta"
                    Text(
                        "Quedan ${formatearCentavos(d)} $lugar de lo cobrado este mes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (montoValido && monto > d) {
                        Text(
                            "Este gasto es mayor a lo que queda $lugar. Se registrará de todos modos.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onGuardar(base.copy(categoria = categoria!!, descripcion = descripcion, monto = monto!!, metodo = metodo))
                },
                enabled = valido,
            ) { Text("Guardar") }
        },
        dismissButton = {
            Row {
                if (inicial != null) {
                    TextButton(onClick = { confirmarEliminar = true }) {
                        Text("Eliminar", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onCerrar) { Text("Cancelar") }
            }
        },
    )

    if (confirmarEliminar && inicial != null) {
        DialogoConfirmar(
            titulo = "¿Eliminar gasto?",
            texto = "Se quitará el gasto de ${formatearCentavos(inicial.monto)} (${inicial.categoria.etiqueta}). " +
                "Quedará registrado en la bitácora quién lo eliminó.",
            accion = "Eliminar",
            peligroso = true,
            onConfirmar = { onEliminar(inicial) },
            onCerrar = { confirmarEliminar = false },
        )
    }
}
