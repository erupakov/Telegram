package org.telegram.divo.dal.dto.event

import com.google.gson.annotations.SerializedName
import org.telegram.divo.common.DivoSettings
import org.telegram.divo.common.utils.numericFilterRange
import org.telegram.divo.common.utils.resolveNumericBlockParamBounds
import org.telegram.divo.components.items.ParametersType
import org.telegram.divo.dal.utils.DivoLanguageManager
import org.telegram.divo.screen.event_create.State
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.collections.firstOrNull

fun State.toCreateEventRequest(
    uploadedFiles: List<org.telegram.divo.entity.UploadedFile>,
    resolvedCityId: Int?,
    geonamesCityId: Long? = null,
): CreateEventRequest {
    fun getAppearanceIds(options: List<org.telegram.divo.entity.AppearanceItem>, paramValue: String): List<Int> {
        if (paramValue.isEmpty() || paramValue.contains("All", ignoreCase = true)) {
            return options.mapNotNull { it.id }
        }

        return options.filter { it.title?.lowercase()?.contains(paramValue.lowercase()) == true }
            .mapNotNull { it.id }
    }

    fun blockNumericRangeToDto(type: ParametersType, raw: String): EventRangeDto {
        val measuringSystem = DivoSettings.measuringSystem
        val bounds = checkNotNull(type.numericFilterRange(measuringSystem))
        val (from, to) = resolveNumericBlockParamBounds(raw, bounds, type, measuringSystem)
        return EventRangeDto(from = from?.toDouble(), to = to?.toDouble())
    }

    fun mapRoleLabelToApiType(roleValue: String): List<String> {
        val allRoles = listOf(
            org.telegram.divo.entity.RoleType.MODEL.value,
            org.telegram.divo.entity.RoleType.FAN.value,
            org.telegram.divo.entity.RoleType.NEW_FACE.value
        )
        if (roleValue.isBlank()) {
            return allRoles
        }

        val context = org.telegram.messenger.ApplicationLoader.applicationContext
        val ids = org.telegram.divo.common.utils.EventWhoCanApplyRole.idsForValue(context, roleValue)
        if (ids.isEmpty() || ids.contains(org.telegram.divo.common.utils.EventWhoCanApplyRole.ALL_ID)) {
            return allRoles
        }

        // Роль «Талант» / полный набор подролей сворачиваем в new_face.
        return org.telegram.divo.common.utils.EventWhoCanApplyRole.normalizeIds(ids)
    }

    fun mapGenderLabelToApiType(genderValue: String): List<String> {
        if (genderValue.isEmpty()) {
            return listOf("male", "female")
        }
        // Check if "All genders" is selected (first item in GenderItems array)
        val context = org.telegram.messenger.ApplicationLoader.applicationContext
        val allGendersLabel = context.resources.getStringArray(org.telegram.messenger.R.array.GenderItems).firstOrNull()
        if (genderValue.equals(allGendersLabel, ignoreCase = true) || genderValue.contains("All", ignoreCase = true)) {
            return listOf("male", "female")
        }
        val mapped = org.telegram.divo.entity.mapGenderToEnglish(genderValue)
        return mapped?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() } ?: listOf("male", "female")
    }

    fun formatDateForApi(dateStr: String, timeStr: String, hoursOffset: Int = 0): String {
        val dateFormats = listOf(
            "d MMM yyyy",
            "dd MMM yyyy",
            "d MMMM yyyy",
            "dd MMMM yyyy",
            "yyyy-MM-dd",
            "dd.MM.yyyy",
            "dd/MM/yyyy"
        )
        
        val timeFormats = listOf(
            "h:mm a",
            "HH:mm",
            "HH:mm:ss"
        )
        
        var parsedDate: java.util.Date? = null
        var parsedTime: java.util.Date? = null

        for (format in dateFormats) {
            try {
                val sdf = SimpleDateFormat(format, DivoLanguageManager.getSystemLocale())
                parsedDate = sdf.parse(dateStr)
                if (parsedDate != null) break
            } catch (_: Exception) {}
        }

        for (format in timeFormats) {
            try {
                val sdf = SimpleDateFormat(format, DivoLanguageManager.getSystemLocale())
                parsedTime = sdf.parse(timeStr)
                if (parsedTime != null) break
            } catch (_: Exception) {}
        }

        if (parsedDate == null || parsedTime == null) {
            val calendar = java.util.Calendar.getInstance()
            if (parsedDate != null) {
                val dateCal = java.util.Calendar.getInstance()
                dateCal.time = parsedDate
                calendar.set(java.util.Calendar.YEAR, dateCal.get(java.util.Calendar.YEAR))
                calendar.set(java.util.Calendar.MONTH, dateCal.get(java.util.Calendar.MONTH))
                calendar.set(java.util.Calendar.DAY_OF_MONTH, dateCal.get(java.util.Calendar.DAY_OF_MONTH))
            }
            if (parsedTime != null) {
                val timeCal = java.util.Calendar.getInstance()
                timeCal.time = parsedTime
                calendar.set(java.util.Calendar.HOUR_OF_DAY, timeCal.get(java.util.Calendar.HOUR_OF_DAY))
                calendar.set(java.util.Calendar.MINUTE, timeCal.get(java.util.Calendar.MINUTE))
                calendar.set(java.util.Calendar.SECOND, 0)
            }
            calendar.add(java.util.Calendar.HOUR_OF_DAY, hoursOffset)
            val outputFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
            return outputFormat.format(calendar.time)
        }

        val dateCal = java.util.Calendar.getInstance()
        dateCal.time = parsedDate
        
        val timeCal = java.util.Calendar.getInstance()
        timeCal.time = parsedTime
        
        dateCal.set(java.util.Calendar.HOUR_OF_DAY, timeCal.get(java.util.Calendar.HOUR_OF_DAY))
        dateCal.set(java.util.Calendar.MINUTE, timeCal.get(java.util.Calendar.MINUTE))
        dateCal.set(java.util.Calendar.SECOND, 0)
        dateCal.add(java.util.Calendar.HOUR_OF_DAY, hoursOffset)
        
        val outputFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        return outputFormat.format(dateCal.time)
    }

    val formattedDate = formatDateForApi(eventDate, eventTime)
    // The event end date is picked in the UI; fall back to start + 4h only if it is missing
    val formattedDateTo = if (eventDateTo.isNotBlank() && eventTimeTo.isNotBlank()) {
        formatDateForApi(eventDateTo, eventTimeTo)
    } else {
        formatDateForApi(eventDate, eventTime, hoursOffset = 4)
    }
    val formattedDeadline = if (deadlineDate.isNotEmpty()) {
        formatDateForApi(deadlineDate, deadlineTime)
    } else {
        null
    }

    return CreateEventRequest(
        title = eventName,
        description = eventDescription,
        // id 1 is a retired legacy type; fall back to the first active type from the classifier
        typeId = selectedEventType?.id ?: eventTypes.firstOrNull()?.id ?: 1,
        date = formattedDate,
        dateTo = formattedDateTo,
        // Тоггл «Публичное мероприятие» убран с шага 3 — событие всегда публичное.
        isPublic = true,
        ndaRequired = isNdaRequired,
        applicationDeadline = formattedDeadline,
        maxAttendees = maxParticipants,
        requirements = eventRequirements,
        // Место проведения необязательно: если не выбраны ни город, ни адрес — address не отправляем.
        address = if (eventAddress.isNotBlank() || selectedCity != null) {
            CreateEventAddressRequest(
                street = eventAddress.trim(), // Free-form address entered by the user
                house = "",
                apartment = "",
                formatted = eventAddress.trim().ifBlank { selectedCity?.name.orEmpty() },
                latitude = null,
                longitude = null,
                cityId = resolvedCityId,
                geonamesCityId = geonamesCityId,
            )
        } else null,
        files = uploadedFiles.mapIndexed { index, file ->
            CreateEventFileRequest(
                order = index + 1,
                fileUuid = file.uuid
            )
        },
        // Тумблер «Оплата за работу» — единственный источник paymentType в этой форме:
        // раньше всегда уходил selectedPaymentType (дефолт «Free»), и платные события сохранялись бесплатными.
        paymentType = if (isPaid) 1 else 2,
        paymentFrequency = selectedPaymentFrequency?.id ?: 1,
        cost = if (isPaid) eventRate.toIntOrNull() else null,
        currency = if (isPaid) currency else null,
        role = mapRoleLabelToApiType(role.value),
        gender = mapGenderLabelToApiType(gender.value),
        age = blockNumericRangeToDto(ParametersType.AGE, blockParams.find { it.type == ParametersType.AGE }?.value.orEmpty()),
        height = blockNumericRangeToDto(ParametersType.HEIGHT, blockParams.find { it.type == ParametersType.HEIGHT }?.value.orEmpty()),
        // Вес убран из UI, но бэк пока требует weight (EventAttributesSaveApiValidator):
        // шлём валидный диапазон по умолчанию, чтобы создание/обновление не падало.
        weight = blockNumericRangeToDto(ParametersType.WEIGHT, ""),
        breastSize = blockNumericRangeToDto(ParametersType.BREAST_SIZE, blockParams.find { it.type == ParametersType.BREAST_SIZE }?.value.orEmpty()),
        waist = blockNumericRangeToDto(ParametersType.WAIST, blockParams.find { it.type == ParametersType.WAIST }?.value.orEmpty()),
        hips = blockNumericRangeToDto(ParametersType.HIPS, blockParams.find { it.type == ParametersType.HIPS }?.value.orEmpty()),
        shoesSize = blockNumericRangeToDto(ParametersType.SHOE_SIZE, blockParams.find { it.type == ParametersType.SHOE_SIZE }?.value.orEmpty()),
        clothingSize = blockNumericRangeToDto(ParametersType.CLOTHING_SIZE, blockParams.find { it.type == ParametersType.CLOTHING_SIZE }?.value.orEmpty()),
        measuringSystem = DivoSettings.measuringSystem, // Default to user setting
        hairColor = getAppearanceIds(hairColorOptions, hairColor.value),
        hairLength = getAppearanceIds(hairLengthOptions, hairLength.value),
        eyeColor = getAppearanceIds(eyeColorOptions, eyeColor.value),
        selectionFormat = selectionFormat.takeIf { it.isNotBlank() },
        targetGender = targetGender.takeIf { it.isNotBlank() && it != org.telegram.divo.entity.TargetGender.ALL_ID }
    )
}

class CreateEventRequest(
    @SerializedName("title") val title: String,
    @SerializedName("description") val description: String,
    @SerializedName("typeId") val typeId: Int,
    @SerializedName("date") val date: String,
    @SerializedName("dateTo") val dateTo: String,
    @SerializedName("isPublic") val isPublic: Boolean,
    @SerializedName("ndaRequired") val ndaRequired: Boolean,
    @SerializedName("applicationDeadline") val applicationDeadline: String?,
    @SerializedName("maxAttendees") val maxAttendees: Int,
    @SerializedName("requirements") val requirements: String,
    @SerializedName("address") val address: CreateEventAddressRequest?,
    @SerializedName("files") val files: List<CreateEventFileRequest>?,
    @SerializedName("paymentType") val paymentType: Int,
    @SerializedName("paymentFrequency") val paymentFrequency: Int,
    @SerializedName("cost") val cost: Int?,
    // Валюта ставки: код ISO 4217; null — событие бесплатное/старое (клиент покажет $).
    @SerializedName("currency") val currency: String? = null,
    @SerializedName("role") val role: List<String>,
    @SerializedName("gender") val gender: List<String>,
    @SerializedName("age") val age: EventRangeDto?,
    @SerializedName("height") val height: EventRangeDto?,
    @SerializedName("weight") val weight: EventRangeDto?,
    @SerializedName("breastSize") val breastSize: EventRangeDto?,
    @SerializedName("waist") val waist: EventRangeDto?,
    @SerializedName("hips") val hips: EventRangeDto?,
    @SerializedName("shoesSize") val shoesSize: EventRangeDto?,
    @SerializedName("clothingSize") val clothingSize: EventRangeDto?,
    @SerializedName("measuringSystem") val measuringSystem: String,
    @SerializedName("hairColor") val hairColor: List<Int>?,
    @SerializedName("hairLength") val hairLength: List<Int>?,
    @SerializedName("eyeColor") val eyeColor: List<Int>?,
    // How the casting takes place; one of the server's selection format ids
    @SerializedName("selectionFormat") val selectionFormat: String? = null,
    // Target gender of the casting; one of the server's target gender ids
    @SerializedName("targetGender") val targetGender: String? = null
)

class CreateEventAddressRequest(
    @SerializedName("street") val street: String,
    @SerializedName("house") val house: String,
    @SerializedName("apartment") val apartment: String,
    @SerializedName("formatted") val formatted: String,
    @SerializedName("latitude") val latitude: Double?,
    @SerializedName("longitude") val longitude: Double?,
    @SerializedName("cityId") val cityId: Int?,
    // GeoNames id of the city from cities.txt; the backend prefers it over cityId
    @SerializedName("geonamesCityId") val geonamesCityId: Long? = null,
)

class CreateEventFileRequest(
    @SerializedName("order") val order: Int,
    @SerializedName("fileUuid") val fileUuid: String
)
