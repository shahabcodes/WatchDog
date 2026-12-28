package com.shahaabapps.watchdog.widget

import com.shahaabapps.core.ui.components.ChildCharacter
import com.shahaabapps.core.ui.theme.ChildColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WidgetFacesTest {

    @Test
    fun aColourAndCharacterSurviveBeingStored() {
        val stored = WidgetFaces.encode(ChildColor.CORAL, ChildCharacter.EMMA)
        assertEquals(ChildColor.CORAL to ChildCharacter.EMMA, WidgetFaces.decode(stored))
    }

    @Test
    fun aColourAloneIsKeptWhenThereIsNoCharacter() {
        assertEquals(ChildColor.GREEN to null, WidgetFaces.decode(WidgetFaces.encode(ChildColor.GREEN, null)))
    }

    @Test
    fun nothingStoredOrAnUnknownColourGivesNoFace() {
        assertNull(WidgetFaces.decode(null))
        assertNull(WidgetFaces.decode("PURPLE-ISH|EMMA"))
    }

    @Test
    fun anUnknownCharacterFallsBackToTheColourOnly() {
        assertEquals(ChildColor.BLUE to null, WidgetFaces.decode("BLUE|SOMEONE"))
    }
}
