package com.example.hamgurgueseria_monchosos.data.gastos

import com.example.hamgurgueseria_monchosos.data.pedidos.MetodoPago
import com.example.hamgurgueseria_monchosos.data.remoto.aCentavos
import com.example.hamgurgueseria_monchosos.data.remoto.aIso
import com.example.hamgurgueseria_monchosos.data.remoto.aPesos
import com.example.hamgurgueseria_monchosos.data.remoto.desdeIso
import com.example.hamgurgueseria_monchosos.data.resumen.ResumenRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Gastos en Supabase (tabla gastos). Quién registró cada uno lo pone la base de datos
 * (registrado_por) y la bitácora de auditoría guarda cada cambio.
 */
class GastosRepository(private val supabase: SupabaseClient, private val resumen: ResumenRepository) {

    /** [mes] = primer día del mes (hora del teléfono). Lo cobrado sale del mismo cálculo que el Resumen. */
    suspend fun balanceDelMes(mes: Calendar): BalanceGastos {
        val siguiente = (mes.clone() as Calendar).apply { add(Calendar.MONTH, 1) }
        val gastos = supabase.from("gastos").select {
            // Dos condiciones sobre la misma columna: dentro de and { } o la segunda se pierde.
            filter {
                and {
                    gte("fecha", aIso(mes.timeInMillis))
                    lt("fecha", aIso(siguiente.timeInMillis))
                }
            }
            order("fecha", Order.DESCENDING)
            order("id", Order.DESCENDING)
        }.decodeList<GastoFila>().map { it.aModelo() }
        val cobrado = resumen.delMes(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(mes.time)).cobrado
        return BalanceGastos(cobrado, gastos)
    }

    suspend fun guardar(g: Gasto) {
        val datos = GastoNuevo(
            fecha = aIso(g.fecha),
            categoria = g.categoria.db,
            descripcion = g.descripcion.trim().ifBlank { null },
            monto = aPesos(g.monto),
            metodoPago = g.metodo.db,
        )
        if (g.id == 0L) {
            supabase.from("gastos").insert(datos)
        } else {
            supabase.from("gastos").update(datos) { filter { eq("id", g.id) } }
        }
    }

    suspend fun eliminar(g: Gasto) {
        supabase.from("gastos").delete { filter { eq("id", g.id) } }
    }
}

@Serializable
private data class GastoNuevo(
    val fecha: String,
    val categoria: String,
    val descripcion: String?,
    val monto: Double,
    @SerialName("metodo_pago") val metodoPago: String,
)

@Serializable
private data class GastoFila(
    val id: Long,
    val fecha: String,
    val categoria: String,
    val descripcion: String? = null,
    val monto: Double,
    @SerialName("metodo_pago") val metodoPago: String,
) {
    fun aModelo() = Gasto(
        id = id,
        fecha = desdeIso(fecha),
        categoria = CategoriaGasto.deDb(categoria),
        descripcion = descripcion.orEmpty(),
        monto = aCentavos(monto),
        metodo = MetodoPago.entries.firstOrNull { it.db == metodoPago } ?: MetodoPago.EFECTIVO,
    )
}
