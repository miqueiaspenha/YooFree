package br.yoofree.app.net

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class SoapNumberTest {
    @Test
    fun `usa ponto mesmo com o celular em portugues`() {
        val before = Locale.getDefault()
        Locale.setDefault(Locale("pt", "BR"))
        try {
            assertEquals("0.50", soapNumber(0.5))
            assertEquals("-0.50", soapNumber(-0.5))
            assertEquals("0.00", soapNumber(0.0))
        } finally {
            Locale.setDefault(before)
        }
    }
}
