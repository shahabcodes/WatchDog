package com.shahaabapps.watchdog.feature.kids

import com.shahaabapps.core.model.DeviceKind
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R

// Samsung devices report a factory code ("SM-S938B") where others report their name ("Pixel 7a").
// These are the names printed on the box, by the code without its last letters, which only say the country.

private val SAMSUNG_CODE = Regex("""SM-([A-Z]\d{3})[A-Z0-9/]*""", RegexOption.IGNORE_CASE)

/** Samsung's tablets by the letter their codes start with. */
private const val TABLET_LETTERS = "XTP"

private fun MutableMap<String, String>.name(name: String, vararg codes: String) = codes.forEach { put(it, "Galaxy $name") }

private val GALAXY: Map<String, String> = buildMap {
    galaxyS()
    galaxyNoteAndFolds()
    galaxyA()
    galaxyTabS()
    galaxyTabA()
}

private fun MutableMap<String, String>.galaxyS() {
    name("S10e", "G970")
    name("S10", "G973")
    name("S10+", "G975")
    name("S10 5G", "G977")
    name("S20", "G980", "G981")
    name("S20+", "G985", "G986")
    name("S20 Ultra", "G988")
    name("S20 FE", "G780", "G781")
    name("S21", "G991")
    name("S21+", "G996")
    name("S21 Ultra", "G998")
    name("S21 FE", "G990")
    name("S22", "S901")
    name("S22+", "S906")
    name("S22 Ultra", "S908")
    name("S23", "S911")
    name("S23+", "S916")
    name("S23 Ultra", "S918")
    name("S23 FE", "S711")
    name("S24", "S921")
    name("S24+", "S926")
    name("S24 Ultra", "S928")
    name("S24 FE", "S721")
    name("S25", "S931")
    name("S25+", "S936")
    name("S25 Edge", "S937")
    name("S25 Ultra", "S938")
    name("S25 FE", "S731")
}

private fun MutableMap<String, String>.galaxyNoteAndFolds() {
    name("Note 10", "N970", "N971")
    name("Note 10+", "N975", "N976")
    name("Note 20", "N980", "N981")
    name("Note 20 Ultra", "N985", "N986")
    name("Z Fold2", "F916")
    name("Z Fold3", "F926")
    name("Z Fold4", "F936")
    name("Z Fold5", "F946")
    name("Z Fold6", "F956")
    name("Z Fold7", "F966")
    name("Z Flip", "F700", "F707")
    name("Z Flip3", "F711")
    name("Z Flip4", "F721")
    name("Z Flip5", "F731")
    name("Z Flip6", "F741")
    name("Z Flip7", "F766")
    name("Z Flip7 FE", "F761")
}

private fun MutableMap<String, String>.galaxyA() {
    name("A03s", "A037")
    name("A04", "A045")
    name("A04s", "A047")
    name("A05", "A055")
    name("A05s", "A057")
    name("A06", "A065", "A066")
    name("A07", "A075")
    name("A12", "A125", "A127")
    name("A13", "A135", "A136", "A137")
    name("A14", "A145", "A146")
    name("A15", "A155", "A156")
    name("A16", "A165", "A166")
    name("A17", "A175", "A176")
    name("A21s", "A217")
    name("A22", "A225", "A226")
    name("A23", "A235", "A236")
    name("A24", "A245")
    name("A25", "A256")
    name("A26", "A266")
    name("A32", "A325", "A326")
    name("A33", "A336")
    name("A34", "A346")
    name("A35", "A356")
    name("A36", "A366")
    name("A51", "A515", "A516")
    name("A52", "A525", "A526")
    name("A52s", "A528")
    name("A53", "A536")
    name("A54", "A546")
    name("A55", "A556")
    name("A56", "A566")
    name("A71", "A715", "A716")
    name("A72", "A725")
    name("A73", "A736")
}

private fun MutableMap<String, String>.galaxyTabS() {
    name("Tab S6", "T860", "T865")
    name("Tab S6 Lite", "P610", "P613", "P615", "P619", "P620", "P625")
    name("Tab S7", "T870", "T875", "T876")
    name("Tab S7+", "T970", "T975", "T976")
    name("Tab S7 FE", "T730", "T733", "T736")
    name("Tab S8", "X700", "X706")
    name("Tab S8+", "X800", "X806")
    name("Tab S8 Ultra", "X900", "X906")
    name("Tab S9", "X710", "X716")
    name("Tab S9+", "X810", "X816")
    name("Tab S9 Ultra", "X910", "X916")
    name("Tab S9 FE", "X510", "X516")
    name("Tab S9 FE+", "X610", "X616")
    name("Tab S10+", "X820", "X826")
    name("Tab S10 Ultra", "X920", "X926")
    name("Tab S10 FE", "X520", "X526")
    name("Tab S10 FE+", "X620", "X626")
    name("Tab S11", "X730", "X736")
    name("Tab S11 Ultra", "X930", "X936")
}

private fun MutableMap<String, String>.galaxyTabA() {
    name("Tab A7", "T500", "T505")
    name("Tab A7 Lite", "T220", "T225")
    name("Tab A8", "X200", "X205")
    name("Tab A9", "X110", "X115")
    name("Tab A9+", "X210", "X216")
    name("Tab A11+", "X230", "X236")
}

private fun samsungCode(model: String): String? = SAMSUNG_CODE.matchEntire(model.trim())?.groupValues?.get(1)?.uppercase()

/**
 * What people call the device that reports [model]: "Galaxy S25 Ultra" for "SM-S938B". A Samsung code not
 * known here is "Samsung phone" or "Samsung tablet"; anything else is already a name and stays as it is.
 */
internal fun deviceNameOf(model: String): String {
    val code = samsungCode(model) ?: return model.trim()
    return GALAXY[code] ?: if (code.first() in TABLET_LETTERS) str(R.string.pn_samsung_tablet) else str(R.string.pn_samsung_phone)
}

/** What a PC gives as its model. */
private const val WINDOWS_PC = "Windows PC"

/** What a device that has not said it is a phone or a tablet must be, by its [model]; null when that doesn't tell. */
internal fun kindOfModel(model: String): DeviceKind? {
    if (model == WINDOWS_PC) return DeviceKind.COMPUTER
    return samsungCode(model)?.let { if (it.first() in TABLET_LETTERS) DeviceKind.TABLET else DeviceKind.PHONE }
}
