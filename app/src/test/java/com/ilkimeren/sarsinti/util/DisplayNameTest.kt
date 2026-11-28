package com.ilkimeren.sarsinti.util

import org.junit.Assert.assertEquals
import org.junit.Test

class DisplayNameTest {

    @Test
    fun `boşluklar temizlenir`() {
        assertEquals("Ayşe Yılmaz", DisplayName.normalize("  Ayşe   Yılmaz \n"))
    }

    @Test
    fun `geçerli ad normalize edilmiş haliyle döner`() {
        assertEquals(DisplayName.Result.Valid("İlkim"), DisplayName.validate(" İlkim "))
    }

    @Test
    fun `boş ve tek harfli ad kısa sayılır`() {
        assertEquals(DisplayName.Result.Invalid(DisplayName.Error.TOO_SHORT), DisplayName.validate("   "))
        assertEquals(DisplayName.Result.Invalid(DisplayName.Error.TOO_SHORT), DisplayName.validate(" A "))
    }

    @Test
    fun `sınırlar dahil`() {
        assertEquals(DisplayName.Result.Valid("Al"), DisplayName.validate("Al"))
        val max = "a".repeat(DisplayName.MAX_LENGTH)
        assertEquals(DisplayName.Result.Valid(max), DisplayName.validate(max))
        assertEquals(
            DisplayName.Result.Invalid(DisplayName.Error.TOO_LONG),
            DisplayName.validate(max + "b"),
        )
    }
}
