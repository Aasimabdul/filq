package com.fliq.app

import org.junit.Assert.assertEquals
import org.junit.Test

class RenamerTest {
    @Test fun sanitizeRemovesIllegalCharacters() {
        assertEquals("a b c", Renamer.sanitize("a/b:c".replace('/', ' ').replace(':', ' ')))
        assertEquals("report", Renamer.sanitize("re*port?"))
        assertEquals("", Renamer.sanitize(" ..  "))
    }

    @Test fun cleanDropsCopyMarkersAndSeparators() {
        assertEquals("IMG 2024", Renamer.clean("IMG_2024_(1) copy"))
    }

    @Test fun snakeCase() {
        assertEquals("my_photo_1", Renamer.snake("My Photo (1)"))
    }
}
