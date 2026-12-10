package com.njxzu.tripin.viewmodel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CurrencyTest {
    @Test
    fun detectsCurrencyFromCity() {
        assertEquals("IDR", SearchViewModel.currencyForCity("Bali"))
        assertEquals("JPY", SearchViewModel.currencyForCity("Kyoto, Japan"))
        assertEquals("HKD", SearchViewModel.currencyForCity("Hong Kong"))
        assertNull(SearchViewModel.currencyForCity("x"))
        assertNull(SearchViewModel.currencyForCity("Atlantis"))
    }
}
