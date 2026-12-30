package com.shahaabapps.shield.feature.kid

import com.shahaabapps.core.ui.components.grownUpCharacterOf
import com.shahaabapps.core.ui.components.grownUpCharactersOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SupervisedByTest {

    private val mum = LinkedParent("uid-mum", "mum@example.com")
    private val dad = LinkedParent("uid-dad", "dad@example.com")

    @Test
    fun `the kept list reads back as it was written`() {
        val parents = listOf(mum, dad, LinkedParent("uid-none", ""))
        assertEquals(parents, keptParents(keepParents(parents), oldEmails = null))
    }

    @Test
    fun `an empty kept list is nobody, and nothing kept is not known`() {
        assertEquals(emptyList<LinkedParent>(), keptParents(keepParents(emptyList()), oldEmails = null))
        assertNull(keptParents(kept = null, oldEmails = null))
    }

    @Test
    fun `what an older version kept still shows every email, without an id`() {
        val read = keptParents(kept = null, oldEmails = "mum@example.com\n-\ndad@example.com")
        assertEquals(listOf(LinkedParent("", "mum@example.com"), LinkedParent("", ""), LinkedParent("", "dad@example.com")), read)
    }

    @Test
    fun `the new list wins over what an older version kept`() {
        assertEquals(listOf(mum), keptParents(keepParents(listOf(mum)), oldEmails = "old@example.com"))
    }

    @Test
    fun `a parent alone is drawn as Okiddo draws that account`() {
        assertEquals(listOf(grownUpCharacterOf(mum.uid)), parentFaces(listOf(mum)))
    }

    @Test
    fun `several parents are drawn as Okiddo draws them together, each their own`() {
        val faces = parentFaces(listOf(mum, dad))
        assertEquals(grownUpCharactersOf(listOf(mum.uid, dad.uid)), faces)
        assertNotEquals(faces[0], faces[1])
    }

    @Test
    fun `a parent whose id is not known gets no face, and takes none from the others`() {
        val faces = parentFaces(listOf(LinkedParent("", "old@example.com"), mum))
        assertEquals(listOf(null, grownUpCharacterOf(mum.uid)), faces)
    }
}
