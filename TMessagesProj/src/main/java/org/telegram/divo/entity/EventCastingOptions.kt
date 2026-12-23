package org.telegram.divo.entity

import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.R

/**
 * Event casting attributes are plain string identifiers on the server
 * (see app-backend SelectionFormatType / TargetGenderType).
 *
 * The localized labels live in string arrays whose order matches [ids],
 * so index-alignment is what maps an id to a label and back.
 */
object SelectionFormat {
    private const val LEGACY_OTHER_ID = "other"

    /** All ids including the legacy "other" (needed to display old events); aligned with SelectionFormatItems. */
    val ids = listOf(
        "open_call",
        "go_see_invite_only",
        "online_self_tape",
        "client_casting",
        "agency_casting",
        LEGACY_OTHER_ID,
    )

    private fun labels(): List<String> =
        ApplicationLoader.applicationContext.resources
            .getStringArray(R.array.SelectionFormatItems)
            .toList()

    /** Localized option labels in [ids] order, for the picker sheet ("other" is no longer offered). */
    fun options(): List<String> {
        val allLabels = labels()
        return ids.indices
            .filter { ids[it] != LEGACY_OTHER_ID }
            .mapNotNull { allLabels.getOrNull(it) }
    }

    fun labelFor(id: String?): String? {
        if (id.isNullOrBlank()) return null
        return labels().getOrNull(ids.indexOf(id))
    }

    fun idFor(label: String?): String? {
        if (label.isNullOrBlank()) return null
        return ids.getOrNull(labels().indexOf(label))
    }
}

object TargetGender {
    const val ALL_ID = "all"
    private const val LEGACY_OTHER_ID = "other"

    /** All ids incl. legacy "other" (needed to display old events); aligned with TargetGenderItems. */
    val ids = listOf(
        ALL_ID,
        "female",
        "male",
        "non_binary",
        "transgender_female",
        "transgender_male",
        LEGACY_OTHER_ID,
    )

    private fun labels(): List<String> =
        ApplicationLoader.applicationContext.resources
            .getStringArray(R.array.TargetGenderItems)
            .toList()

    /** Localized option labels in [ids] order, for the picker sheet ("other" is no longer offered). */
    fun options(): List<String> {
        val allLabels = labels()
        return ids.indices
            .filter { ids[it] != LEGACY_OTHER_ID }
            .mapNotNull { allLabels.getOrNull(it) }
    }

    fun labelFor(id: String?): String? {
        if (id.isNullOrBlank()) return null
        val index = ids.indexOf(id)
        if (index >= 0) return labels().getOrNull(index)
        // Legacy id до объединения custom и other.
        if (id == "custom") return labels().getOrNull(ids.indexOf(LEGACY_OTHER_ID))
        return null
    }

    fun idFor(label: String?): String? {
        if (label.isNullOrBlank()) return null
        return ids.getOrNull(labels().indexOf(label))
    }
}