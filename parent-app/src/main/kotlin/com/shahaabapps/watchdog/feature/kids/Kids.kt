package com.shahaabapps.watchdog.feature.kids

import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R

/** One child as Watch Dog shows it: a name over one or more phones. */
data class KidView(
    /** The kid id, or the phone's id for a child with one phone. */
    val key: String,
    val name: String,
    val phones: List<ChildAccount>,
) {
    val merged: Boolean get() = phones.size > 1
    val phoneIds: List<String> get() = phones.map { it.childId }
    val photoUrl: String? get() = phones.firstNotNullOfOrNull { it.profile.photoUrl }
}

/** Groups phones of the same child (in list order); a phone on its own is its own child. */
fun groupKids(children: List<ChildAccount>): List<KidView> =
    children.groupBy { it.kidKey }.map { (key, phones) ->
        val name = phones.first().kid?.name?.ifBlank { null }
            ?: phones.first().profile.name.ifBlank { str(R.string.p_child) }
        KidView(key = key, name = name, phones = phones)
    }

/** A short name for one of a child's phones: what people call it ([deviceNameOf]), else "Phone 2". */
fun phoneLabel(phone: ChildAccount, siblings: List<ChildAccount>): String {
    val name = deviceNameOf(phone.device.model)
    if (name.isNotEmpty()) {
        // Two of the same name: number them.
        val same = siblings.filter { deviceNameOf(it.device.model) == name }
        return if (same.size > 1) "$name ${same.indexOf(phone) + 1}" else name
    }
    return str(R.string.p_phone_x, siblings.indexOf(phone) + 1)
}
