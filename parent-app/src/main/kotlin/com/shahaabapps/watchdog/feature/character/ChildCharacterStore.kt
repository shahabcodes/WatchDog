package com.shahaabapps.watchdog.feature.character

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.firebase.child.ChildRepository
import com.shahaabapps.core.ui.components.ChildCharacter
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.ChildColor
import com.shahaabapps.watchdog.R
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The character a parent picked for each child on this phone. It is what shows for
 * a child whose character is not stored with the child yet (see [childCharactersOf]):
 * a stored one wins, a child with neither gets one by their place in the family, and
 * a photo, when set, is shown instead of any of them.
 */
@Singleton
class ChildCharacterStore @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.getSharedPreferences("child_characters", Context.MODE_PRIVATE)
    private val _picked = MutableStateFlow(read())

    /** The picks, by the child's key. */
    val picked: StateFlow<Map<String, ChildCharacter>> = _picked

    fun pick(childKey: String, character: ChildCharacter) {
        prefs.edit().putString(childKey, character.name).apply()
        _picked.value = _picked.value + (childKey to character)
    }

    private fun read(): Map<String, ChildCharacter> =
        prefs.all.mapNotNull { (key, value) ->
            ChildCharacter.entries.firstOrNull { it.name == value }?.let { key to it }
        }.toMap()
}

@HiltViewModel
class ChildCharacterViewModel @Inject constructor(
    private val store: ChildCharacterStore,
    private val childRepository: ChildRepository,
) : ViewModel() {
    val picked: StateFlow<Map<String, ChildCharacter>> = store.picked

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 1)

    /** What to tell the parent when a choice could not be stored. */
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    /**
     * The parent's choice for the child with [childKey]: kept on this phone as before, and stored
     * on each of the child's devices in [phoneIds] so Okiddo Kids and the other parents draw the
     * same. [colour] is stored with it when the parent chose one.
     */
    fun pick(childKey: String, character: ChildCharacter, phoneIds: List<String>, colour: ChildColor? = null) {
        store.pick(childKey, character)
        viewModelScope.launch {
            val saved = saveChildLook(childRepository, phoneIds, character, colour)
            _messages.tryEmit(str(if (saved) R.string.p_picture_saved else R.string.pf2_couldnt_save_the_picture_check_your))
        }
    }
}
