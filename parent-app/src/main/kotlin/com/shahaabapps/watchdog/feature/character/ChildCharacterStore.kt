package com.shahaabapps.watchdog.feature.character

import android.content.Context
import androidx.lifecycle.ViewModel
import com.shahaabapps.core.ui.components.ChildCharacter
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The character a parent picked for each child, kept on this phone only (it is
 * a look, not a rule, so it is not sent anywhere). A child with no pick gets one
 * by their place in the family; a photo, when set, is shown instead of either.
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
class ChildCharacterViewModel @Inject constructor(private val store: ChildCharacterStore) : ViewModel() {
    val picked: StateFlow<Map<String, ChildCharacter>> = store.picked

    fun pick(childKey: String, character: ChildCharacter) = store.pick(childKey, character)
}
