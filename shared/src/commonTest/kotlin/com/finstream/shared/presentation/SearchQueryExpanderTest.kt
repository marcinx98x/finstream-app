package com.finstream.shared.presentation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SearchQueryExpanderTest {

    @Test
    fun xmenIncludesHyphenAndSpaceVariants() {
        val variants = SearchQueryExpander.variants("xmen")
        assertTrue(variants.contains("xmen"))
        assertTrue(variants.contains("x-men"))
        assertTrue(variants.contains("x men"))
    }

    @Test
    fun shortQueryNotExpanded() {
        assertEquals(listOf("xm"), SearchQueryExpander.variants("xm"))
    }

    @Test
    fun punctuationQueryNotExpanded() {
        assertEquals(listOf("x-men"), SearchQueryExpander.variants("x-men"))
    }

    @Test
    fun antmanIncludesAntMan() {
        val variants = SearchQueryExpander.variants("antman")
        assertTrue(variants.contains("ant-man"))
        assertTrue(variants.contains("ant man"))
    }
}
