package org.telegram.divo.common.utils

import android.content.Context
import androidx.annotation.StringRes
import org.telegram.messenger.R

/**
 * Роли и подроли блока «Кто может участвовать» при создании события.
 *
 * «Талант» (`new_face`) — роль-зонтик: при её выборе отмечаются все подроли.
 * Значения подролей совпадают с `subrole` бэкенда (`UserSubrole`).
 */
object EventWhoCanApplyRole {
    const val ALL_ID = "all"
    const val MODEL_ID = "model"
    const val TALENT_ID = "new_face"

    data class Option(val id: String, @StringRes val labelRes: Int)

    val options: List<Option> = listOf(
        Option(ALL_ID, R.string.EventWhoCanApplyAll),
        Option(MODEL_ID, R.string.SubRoleModel),
        Option(TALENT_ID, R.string.NewTalent),
        Option("ai_creator", R.string.SubRoleDancer),
        Option("new_talent", R.string.SubRoleNewTalent),
        Option("actor", R.string.SubRoleActor),
        Option("singer", R.string.SubRoleSingerOrPerformer),
        Option("photographer", R.string.SubRolePhotographer),
        Option("stylist", R.string.SubRoleStylist),
        Option("mua", R.string.SubRoleMakeupArtist),
        Option("hair_stylist", R.string.SubRoleHairStylist),
        Option("fashion_designer", R.string.SubRoleFashionDesigner),
        Option("videographer", R.string.SubRoleVideographer),
        Option("creative_director", R.string.SubRoleCreativeDirector),
        Option("studio", R.string.SubRoleStudio),
    )

    val subroleIds: List<String> = options
        .filter { it.id != ALL_ID && it.id != MODEL_ID && it.id != TALENT_ID }
        .map { it.id }

    /** Строка иерархического списка: роль (level 0) или её подроль (level 1). */
    data class DisplayRow(val option: Option, val level: Int)

    val displayRows: List<DisplayRow> = options
        .filter { it.id !in subroleIds }
        .map { DisplayRow(it, 0) } +
        options.filter { it.id in subroleIds }.map { DisplayRow(it, 1) }

    /** Уровень отступа для пункта списка ролей: подроли показываем под «Талантом». */
    fun indentForLabel(context: Context, label: String): Int =
        displayRows.firstOrNull {
            context.getString(it.option.labelRes).equals(label, ignoreCase = true)
        }?.level ?: 0

    fun labels(context: Context): List<String> = options.map { context.getString(it.labelRes) }

    fun labelFor(context: Context, id: String): String? =
        options.firstOrNull { it.id == id }?.let { context.getString(it.labelRes) }

    fun idFor(context: Context, label: String): String? =
        options.firstOrNull {
            context.getString(it.labelRes).equals(label, ignoreCase = true)
        }?.id

    /** Для показа в мультиселекте: «Талант» раскрываем во все подроли. */
    fun expandForDisplay(context: Context, value: String): String {
        if (value.isBlank()) return value

        val labels = splitLabels(value)
        if (labels.none { idFor(context, it) == TALENT_ID }) return value

        val childLabels = subroleIds.mapNotNull { labelFor(context, it) }
        return (labels + childLabels).distinct().joinToString(", ")
    }

    /** Правило мультиселекта: выбор «Таланта» отмечает все подроли. */
    fun transformSelection(
        context: Context,
        clickedLabel: String,
        selection: Set<String>,
    ): Set<String> {
        val clickedId = idFor(context, clickedLabel)
        val talentLabel = labelFor(context, TALENT_ID)
        val childLabels = subroleIds.mapNotNull { labelFor(context, it) }.toSet()
        var result = selection

        if (clickedId == TALENT_ID && talentLabel != null) {
            result = if (result.contains(talentLabel)) result + childLabels else result - childLabels
        } else if (clickedLabel in childLabels && !result.containsAll(childLabels) && talentLabel != null) {
            result = result - talentLabel
        }

        return result
    }

    /** id для API из сохранённого значения формы (локализованные подписи). */
    fun idsForValue(context: Context, value: String): List<String> {
        if (value.isBlank()) return emptyList()
        return splitLabels(value).mapNotNull { idFor(context, it) }
    }

    /** Значение формы из id API. Неизвестные id показываем как есть, чтобы не терять данные. */
    fun valueForIds(context: Context, ids: List<String>): String {
        val selected = ids.toSet()
        // «Все роли» на бэке хранится как model + fan + new_face.
        if (selected.containsAll(setOf(MODEL_ID, "fan", TALENT_ID))) {
            return context.getString(R.string.EventWhoCanApplyAll)
        }
        return displayValue(context, ids)
    }

    /** Компактное значение для поля формы: полный набор подролей → «Талант». */
    fun normalizedValue(context: Context, value: String): String {
        val ids = idsForValue(context, value)
        if (ids.isEmpty() || ids.contains(ALL_ID)) return value
        return valueForIds(context, normalizeIds(ids))
    }

    /** Подписи ролей для показа в параметрах/чек-листе; полный набор — одним словом «Все». */
    fun displayValue(context: Context, ids: List<String>): String {
        val selected = ids.toSet()
        val androidAll = setOf(MODEL_ID, "fan", TALENT_ID)
        val iosAll = androidAll + subroleIds
        val isAll = ALL_ID in selected ||
                (selected.isNotEmpty() && (selected.containsAll(androidAll) || selected.containsAll(iosAll)))
        if (isAll) {
            return context.getString(R.string.EventAllLabel)
        }
        return ids.mapNotNull { labelFor(context, it) ?: it }.distinct().joinToString(", ")
    }

    /**
     * Совпадение требований события с ролью/подролью пользователя.
     * «Талант» покрывает всех обладателей роли new_face независимо от подроли.
     */
    fun matches(
        requiredIds: List<String>,
        userRoleId: String?,
        userSubrole: String?,
    ): Boolean {
        val role = userRoleId?.lowercase()
        val subrole = userSubrole?.lowercase()
        val talentRoles = setOf(TALENT_ID, "new_talent")

        return requiredIds.any { rawId ->
            val id = rawId.lowercase()
            id == role || id == subrole || (id == TALENT_ID && role != null && role in talentRoles)
        }
    }

    /** Перед отправкой: полный набор подролей сворачиваем в роль «Талант». */
    fun normalizeIds(ids: List<String>): List<String> {
        val selected = ids.toSet()
        val subroles = subroleIds.toSet()
        if (!selected.contains(TALENT_ID) && !selected.containsAll(subroles)) {
            return ids
        }

        val result = ids.filter { it !in subroles }.toMutableList()
        if (TALENT_ID !in result) {
            result.add(TALENT_ID)
        }
        return result
    }

    private fun splitLabels(value: String): List<String> =
        value.split(", ").map { it.trim() }.filter { it.isNotEmpty() }
}