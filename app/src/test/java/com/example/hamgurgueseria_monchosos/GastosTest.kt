package com.example.hamgurgueseria_monchosos

import com.example.hamgurgueseria_monchosos.data.gastos.BalanceGastos
import com.example.hamgurgueseria_monchosos.data.gastos.CategoriaGasto
import com.example.hamgurgueseria_monchosos.data.gastos.Gasto
import com.example.hamgurgueseria_monchosos.data.pedidos.MetodoPago
import org.junit.Assert.assertEquals
import org.junit.Test

class GastosTest {
    private val cobrado = mapOf(
        MetodoPago.EFECTIVO to 1_000_00L,
        MetodoPago.TRANSFERENCIA to 300_00L,
        MetodoPago.TARJETA to 200_00L,
    )

    @Test
    fun lo_que_queda_por_caja_y_cuenta() {
        val b = BalanceGastos(
            cobrado,
            listOf(
                Gasto(id = 1, categoria = CategoriaGasto.GAS, monto = 450_00, metodo = MetodoPago.EFECTIVO),
                Gasto(id = 2, categoria = CategoriaGasto.LIMPIEZA, monto = 50_50, metodo = MetodoPago.EFECTIVO),
                Gasto(id = 3, categoria = CategoriaGasto.SERVICIOS, monto = 120_00, metodo = MetodoPago.TRANSFERENCIA),
            ),
        )
        assertEquals(1_500_00L, b.totalCobrado)
        assertEquals(620_50L, b.totalGastos)
        assertEquals(879_50L, b.disponible)
        assertEquals(499_50L, b.enCaja)       // 1000 − 450 − 50.50
        assertEquals(380_00L, b.enCuenta)     // 300 + 200 − 120
        assertEquals(499_50L, b.disponiblePara(MetodoPago.EFECTIVO))
        assertEquals(380_00L, b.disponiblePara(MetodoPago.TARJETA))
        assertEquals(CategoriaGasto.GAS, b.porCategoria.first().first)
    }

    @Test
    fun gastar_mas_de_lo_cobrado_queda_negativo() {
        val b = BalanceGastos(
            mapOf(MetodoPago.EFECTIVO to 100_00L),
            listOf(Gasto(categoria = CategoriaGasto.RENTA, monto = 2_500_00, metodo = MetodoPago.EFECTIVO)),
        )
        assertEquals(-2_400_00L, b.enCaja)
        assertEquals(-2_400_00L, b.disponible)
        assertEquals(0L, b.enCuenta)
    }

    @Test
    fun categorias_iguales_a_la_base_de_datos() {
        // Debe coincidir con el CHECK de la tabla gastos (supabase/migrations/..._esquema.sql).
        assertEquals(
            listOf("gas", "gasolina", "transporte", "sueldos", "renta", "servicios",
                "mantenimiento", "limpieza", "equipo", "publicidad", "otro"),
            CategoriaGasto.entries.map { it.db },
        )
        assertEquals(CategoriaGasto.OTRO, CategoriaGasto.deDb("desconocida"))
    }
}
