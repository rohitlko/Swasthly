package com.rohitlko.swasthly.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BarcodeTest {

    @Test
    fun `real barcodes are accepted, also with spaces`() {
        assertEquals("8901058851298", productBarcode("8901058851298"))
        assertEquals("8901058851298", productBarcode(" 8 901058 851298"))
        assertEquals("96385074", productBarcode("96385074"))
    }

    @Test
    fun `American codes get their leading zero`() {
        assertEquals("0036000291452", productBarcode("036000291452"))
    }

    @Test
    fun `typing mistakes and other text are refused`() {
        listOf("8901058851299", "890105885129", "banana", "", "00000000", "12345678901234", "८९०१०५८८५१२९८")
            .forEach { assertNull(it, productBarcode(it)) }
    }

    @Test
    fun `short American codes are written out`() {
        assertEquals("0042100005264", expandShortAmericanBarcode("04252614"))
        assertEquals("0012345000058", expandShortAmericanBarcode("01234558"))
        assertNull(expandShortAmericanBarcode("04252615"))
        assertNull(expandShortAmericanBarcode("0425261"))
    }
}
