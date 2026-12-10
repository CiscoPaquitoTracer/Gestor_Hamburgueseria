package com.example.hamgurgueseria_monchosos.data.gastos

import com.example.hamgurgueseria_monchosos.data.pedidos.MetodoPago

/** Mismos valores que el CHECK de la tabla gastos en Supabase. */
enum class CategoriaGasto(val etiqueta: String, val db: String) {
    GAS("Gas", "gas"),
    GASOLINA("Gasolina", "gasolina"),
    TRANSPORTE("Transporte", "transporte"),
    SUELDOS("Sueldos", "sueldos"),
    RENTA("Renta", "renta"),
    SERVICIOS("Luz, agua, internet", "servicios"),
    MANTENIMIENTO("Mantenimiento", "mantenimiento"),
    LIMPIEZA("Limpieza", "limpieza"),
    EQUIPO("Equipo", "equipo"),
    PUBLICIDAD("Publicidad", "publicidad"),
    OTRO("Otro", "otro"),
    ;

    companion object {
        fun deDb(valor: String): CategoriaGasto = entries.firstOrNull { it.db == valor } ?: OTRO
    }
}

/** Un gasto. [monto] en centavos; [fecha] en milisegundos. */
data class Gasto(
    val id: Long = 0,
    val fecha: Long = System.currentTimeMillis(),
    val categoria: CategoriaGasto = CategoriaGasto.OTRO,
    val descripcion: String = "",
    val monto: Long = 0,
    val metodo: MetodoPago = MetodoPago.EFECTIVO,
)

/**
 * Lo cobrado en el mes contra lo gastado. "En caja" es el efectivo; "en cuenta" junta
 * transferencias y tarjeta (todo llega a Mercado Pago). Importes en centavos.
 */
data class BalanceGastos(
    val cobrado: Map<MetodoPago, Long>,
    val gastos: List<Gasto>,
) {
    val totalCobrado: Long get() = cobrado.values.sum()
    val totalGastos: Long get() = gastos.sumOf { it.monto }

    /** Lo que queda de lo cobrado después de los gastos (negativo = se gastó más de lo cobrado). */
    val disponible: Long get() = totalCobrado - totalGastos

    val enCaja: Long get() = (cobrado[MetodoPago.EFECTIVO] ?: 0) - gastadoCon(MetodoPago.EFECTIVO)
    val enCuenta: Long get() = disponible - enCaja

    /** Lo que queda para pagar un gasto con [metodo]: efectivo sale de la caja, lo demás de la cuenta. */
    fun disponiblePara(metodo: MetodoPago): Long = if (metodo == MetodoPago.EFECTIVO) enCaja else enCuenta

    /** Categorías de mayor a menor gasto. */
    val porCategoria: List<Pair<CategoriaGasto, Long>>
        get() = gastos.groupBy { it.categoria }
            .map { (c, lista) -> c to lista.sumOf { it.monto } }
            .sortedByDescending { it.second }

    private fun gastadoCon(metodo: MetodoPago) = gastos.filter { it.metodo == metodo }.sumOf { it.monto }
}
