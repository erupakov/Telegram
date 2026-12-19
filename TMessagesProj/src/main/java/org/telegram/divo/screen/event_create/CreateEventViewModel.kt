package org.telegram.divo.screen.event_create

import android.net.Uri
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.telegram.divo.analytics.AnalyticsEvent
import org.telegram.divo.analytics.DivoAnalytics
import org.telegram.divo.common.arch.BaseViewModel
import org.telegram.divo.common.utils.DivoCurrencies
import org.telegram.divo.common.utils.EventWhoCanApplyRole
import org.telegram.divo.common.utils.MeasuringUnits
import org.telegram.divo.common.utils.uriToFile
import org.telegram.divo.components.items.ParametersType
import org.telegram.divo.components.items.ProfileParameter
import org.telegram.divo.dal.dto.event.toCreateEventRequest
import org.telegram.divo.dal.dto.payment.PaymentFrequencyDto
import org.telegram.divo.dal.network.DivoApi
import org.telegram.divo.dal.network.DivoResult
import org.telegram.divo.dal.network.getErrorMessage
import org.telegram.divo.entity.City
import org.telegram.divo.entity.EventAddress
import org.telegram.divo.entity.EventDetails
import org.telegram.divo.entity.LocalCountry
import org.telegram.divo.entity.TargetGender
import org.telegram.divo.entity.UploadedFile
import org.telegram.divo.screen.search.LocalCity
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.R

class CreateEventViewModel : BaseViewModel<State, Intent, Effect>() {

    // Dictionaries the edited event is matched against; edit data must wait for them
    private val countriesJob: Job
    private val eventTypesJob: Job

    init {
        countriesJob = loadCountries()
        loadCities()
        eventTypesJob = getEventTypes()
        loadAppearances()
        loadPaymentTypes()
        loadCurrentUser()
    }

    override fun createInitialState(): State = State()

    private fun loadAppearances() {
        viewModelScope.launch {
            val result = DivoApi.userRepository.getAppearances()
            if (result is DivoResult.Success) {
                val dict = result.value
                setState {
                    copy(
                        hairLengthOptions = dict.hairLength.orEmpty(),
                        hairColorOptions  = dict.hairColor.orEmpty(),
                        eyeColorOptions   = dict.eyeColor.orEmpty(),
                        skinColorOptions  = dict.skinColor.orEmpty()
                    )
                }
            }
        }
    }

    private fun getEventTypes(): Job {
        return viewModelScope.launch {
            val res = DivoApi.eventRepository.getEventTypes()
            if (res is DivoResult.Success) {
                setState { copy(eventTypes = res.value) }
            } else {
                sendEffect(Effect.ShowError(res.getErrorMessage()))
            }
        }
    }

    override fun handleIntent(intent: Intent) {
        when (intent) {
            Intent.Load -> {}
            is Intent.OnInitEdit -> initEditMode(intent.eventId)
            Intent.OnBackClicked -> sendEffect(Effect.NavigateBack)
            Intent.OnPreviewClicked -> {
                DivoAnalytics.logEvent(AnalyticsEvent.EventCreatePreviewOpened())
                sendEffect(Effect.NavigateToPreview)
            }
            Intent.OnEditFromPreviewClicked -> setState { copy(resetPagerToFirstPage = true) }
            Intent.OnFirstPageReached -> setState { copy(resetPagerToFirstPage = false) }
            Intent.OnPublishClicked -> publishEvent()

            is Intent.OnEventTypeSelected -> setState { copy(selectedEventType = intent.eventType) }
            is Intent.OnEventNameChanged -> setState { copy(eventName = intent.value) }
            is Intent.OnEventDescriptionChanged -> setState { copy(eventDescription = intent.value) }
            is Intent.OnAvatarSelected -> setState {
                val rest = galleryUris.drop(1)
                copy(galleryUris = listOf(intent.uri) + rest)
            }
            is Intent.OnEventDateChanged -> setState { copy(eventDate = intent.value, eventDateTo = eventDateTo.ifBlank { intent.value }).clampEndToStart() }
            is Intent.OnEventTimeChanged -> setState { copy(eventTime = intent.value, eventTimeTo = eventTimeTo.ifBlank { intent.value }).clampEndToStart() }
            is Intent.OnEventDateToChanged -> setState { copy(eventDateTo = intent.value).clampEndToStart() }
            is Intent.OnEventTimeToChanged -> setState { copy(eventTimeTo = intent.value).clampEndToStart() }
            is Intent.OnEventAddressChanged -> setState { copy(eventAddress = intent.value) }
            is Intent.OnCountriesChanged -> setState { copy(selectedCountries = intent.countries, selectedCity = null) }
            is Intent.OnCitySelected -> setState {
                val country = allCountries.find { it.shortName.equals(intent.city.countryCode, ignoreCase = true) }
                copy(
                    selectedCity = intent.city,
                    selectedCountries = if (country != null) listOf(country) else selectedCountries
                )
            }

            // Second page
            is Intent.OnRoleChanged -> setState { copy(role = intent.param) }
            is Intent.OnHairLengthChanged -> setState { copy(hairLength = intent.param) }
            is Intent.OnHairColorChanged -> setState { copy(hairColor = intent.param) }
            is Intent.OnEyeColorChanged -> setState { copy(eyeColor = intent.param) }
            is Intent.OnSkinColorChanged -> setState { copy(skinColor = intent.param) }
            is Intent.OnBlockParamChanged -> setState {
                val base = blockParams.ifEmpty { getDefaultBlockParams() }
                copy(blockParams = base.map {
                    if (it.type == intent.param.type) intent.param else it
                })
            }
            is Intent.OnRequirementsChanged -> setState { copy(eventRequirements = intent.value) }
            is Intent.OnNdaToggled -> setState { copy(isNdaRequired = intent.value) }
            is Intent.OnMaxParticipantsChanged -> setState { copy(maxParticipants = intent.value) }
            is Intent.OnSelectionFormatChanged -> setState { copy(selectionFormat = intent.value) }
            is Intent.OnTargetGenderChanged -> setState { copy(targetGender = intent.value) }

            // Third page
            is Intent.OnDeadlineDateChanged -> setState { copy(deadlineDate = intent.value) }
            is Intent.OnDeadlineTimeChanged -> setState { copy(deadlineTime = intent.value) }
            is Intent.OnIsPaidToggled -> setState { copy(isPaid = intent.value) }
            is Intent.OnEventRateChanged -> setState { copy(eventRate = intent.value) }
            is Intent.OnCurrencySelected -> setState { copy(currency = intent.currency) }
            is Intent.OnPaymentTypeSelected -> setState { copy(selectedPaymentType = intent.paymentType) }
            is Intent.OnPaymentFrequencySelected -> setState { copy(selectedPaymentFrequency = intent.paymentFrequency) }
            is Intent.OnIsPublicToggled -> setState { copy(isPublicEvent = intent.value) }
            is Intent.OnGalleryPhotosAdded -> setState { copy(galleryUris = galleryUris + intent.uris) }
            is Intent.OnGalleryPhotoRemoved -> setState {
                copy(
                    galleryUris = galleryUris - intent.uri,
                    existingGalleryFiles = existingGalleryFiles.filterNot { it.fullUrl == intent.uri.toString() }
                )
            }
        }
    }

    private fun initEditMode(eventId: Int?) {
        if (eventId == null) return
        if (state.value.isEditDataLoaded && state.value.editingEventId == eventId) return
        loadEventForEdit(eventId)
    }

    private fun loadEventForEdit(eventId: Int) {
        viewModelScope.launch {
            when (val result = DivoApi.eventRepository.getEvent(eventId)) {
                is DivoResult.Success -> {
                    // The event may arrive before countries / event types are loaded; matching it
                    // against empty lists left the country unset, so "Continue" stayed disabled
                    countriesJob.join()
                    eventTypesJob.join()
                    setState { copyFromEvent(eventId, result.value) }
                }
                else -> sendEffect(Effect.ShowError(result.getErrorMessage()))
            }
        }
    }

    private fun State.copyFromEvent(eventId: Int, event: EventDetails): State {
        val eventDate = event.date.orEmpty()
        val deadlineDate = event.applicationDeadline.orEmpty()
        fun formatDateFromApi(apiDateStr: String): Pair<String, String> {
            if (apiDateStr.isBlank()) return "" to ""
            try {
                val sdfIn = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US)
                val date = sdfIn.parse(apiDateStr) ?: return "" to ""
                val sdfOutDate = java.text.SimpleDateFormat("dd.MM.yyyy", java.util.Locale.US)
                val sdfOutTime = java.text.SimpleDateFormat("hh:mm a", java.util.Locale.US)
                return sdfOutDate.format(date) to sdfOutTime.format(date).uppercase(java.util.Locale.US)
            } catch (e: Exception) {
                return apiDateStr.substringBefore(" ", "") to apiDateStr.substringAfter(" ", "")
            }
        }

        val (datePart, timePart) = formatDateFromApi(eventDate)
        val (dateToPart, timeToPart) = formatDateFromApi(event.dateTo.orEmpty())
        val (deadlineDatePart, deadlineTimePart) = formatDateFromApi(deadlineDate)

        val sortedFiles = event.files.sortedBy { it.order }
        val gallery = sortedFiles.map { Uri.parse(it.fullUrl) }

        val attrs = event.modelAttributes
        val storedSystem = MeasuringUnits.resolveStoredSystem(attrs?.measuringSystem)
        fun rangeToStr(type: ParametersType, from: Int?, to: Int?): String {
            if (from == null && to == null) return ""
            return MeasuringUnits.formatStoredRange(type, from, to, storedSystem)
        }

        val roleValue = EventWhoCanApplyRole.valueForIds(
            org.telegram.messenger.ApplicationLoader.applicationContext,
            attrs?.roles.orEmpty()
        )
        val genderValue = attrs?.genders?.mapNotNull { org.telegram.divo.entity.mapGenderToLocalized(it) }?.joinToString(", ") ?: ""
        val hairLengthValue = attrs?.hairLengths?.joinToString(", ") ?: ""
        val hairColorValue = attrs?.hairColors?.joinToString(", ") ?: ""
        val eyeColorValue = attrs?.eyeColors?.joinToString(", ") ?: ""
        val skinColorValue = attrs?.skinColors?.joinToString(", ") ?: ""

        val address = event.address
        val cityObj = allCities.find {
            it.name.equals(address?.cityName, ignoreCase = true)
        } ?: if (!address?.cityName.isNullOrBlank()) {
            LocalCity(
                id = 0L,
                name = address?.cityName.orEmpty(),
                asciiName = address?.cityName.orEmpty(),
                alternateNames = "",
                countryCode = address?.countryCode.orEmpty(),
                population = 0
            )
        } else {
            selectedCity
        }

        // Country names are localized on the device, so prefer matching by code (also the city's one)
        val countryObj = allCountries.find {
            !address?.countryCode.isNullOrBlank() && it.shortName.equals(address?.countryCode, ignoreCase = true)
        } ?: allCountries.find {
            !cityObj?.countryCode.isNullOrBlank() && it.shortName.equals(cityObj?.countryCode, ignoreCase = true)
        } ?: allCountries.find {
            !address?.countryName.isNullOrBlank() && it.name.equals(address?.countryName, ignoreCase = true)
        }
        val countries = if (countryObj != null) listOf(countryObj) else selectedCountries

        return copy(
            editingEventId = eventId,
            isEditDataLoaded = true,
            eventName = event.title.orEmpty(),
            eventDescription = event.description.orEmpty(),
            selectedEventType = eventTypes.find { it.title == event.type } ?: selectedEventType,
            eventDate = datePart,
            eventTime = timePart,
            eventDateTo = dateToPart,
            eventTimeTo = timeToPart,
            eventAddress = buildAddressText(address),
            selectedCountries = countries,
            selectedCity = cityObj,
            deadlineDate = deadlineDatePart,
            deadlineTime = deadlineTimePart,
            isPaid = event.paymentTypeId == 1,
            eventRate = event.cost.orEmpty(),
            currency = event.currency ?: DivoCurrencies.DEFAULT_CODE,
            role = role.copy(value = roleValue),
            gender = gender.copy(value = genderValue),
            hairLength = hairLength.copy(value = hairLengthValue),
            hairColor = hairColor.copy(value = hairColorValue),
            eyeColor = eyeColor.copy(value = eyeColorValue),
            skinColor = skinColor.copy(value = skinColorValue),
            blockParams = listOf(
                ProfileParameter(ParametersType.AGE, rangeToStr(ParametersType.AGE, attrs?.ageFrom, attrs?.ageTo)),
                ProfileParameter(ParametersType.HEIGHT, rangeToStr(ParametersType.HEIGHT, attrs?.heightFrom, attrs?.heightTo)),
                ProfileParameter(ParametersType.BREAST_SIZE, rangeToStr(ParametersType.BREAST_SIZE, attrs?.breastSizeFrom, attrs?.breastSizeTo)),
                ProfileParameter(ParametersType.WAIST, rangeToStr(ParametersType.WAIST, attrs?.waistFrom, attrs?.waistTo)),
                ProfileParameter(ParametersType.HIPS, rangeToStr(ParametersType.HIPS, attrs?.hipsFrom, attrs?.hipsTo)),
                ProfileParameter(ParametersType.SHOE_SIZE, rangeToStr(ParametersType.SHOE_SIZE, attrs?.shoesSizeFrom, attrs?.shoesSizeTo)),
                ProfileParameter(ParametersType.CLOTHING_SIZE, rangeToStr(ParametersType.CLOTHING_SIZE, attrs?.clothingSizeFrom, attrs?.clothingSizeTo)),
            ),
            galleryUris = gallery,
            existingGalleryFiles = sortedFiles,
            maxParticipants = event.maxAttendees ?: maxParticipants,
            eventRequirements = event.requirements ?: event.description.orEmpty(),
            selectionFormat = attrs?.selectionFormat.orEmpty(),
            targetGender = attrs?.targetGender?.takeIf { it.isNotBlank() } ?: TargetGender.ALL_ID
        )
    }

    private fun publishEvent() {
        viewModelScope.launch {
            setState { copy(isUploading = true) }
            try {
                val uploadedFiles = mutableListOf<UploadedFile>()
                val uris = state.value.galleryUris
                val existingByUrl = state.value.existingGalleryFiles.associateBy { it.fullUrl }
                
                if (uris.isNotEmpty()) {
                    for (uri in uris) {
                        val existing = existingByUrl[uri.toString()]
                        if (existing != null) {
                            uploadedFiles.add(UploadedFile(existing.fileUuid, existing.fullUrl))
                            continue
                        }
                        val fileResult = ApplicationLoader.applicationContext.uriToFile(uri)
                        fileResult.getOrNull()?.let { file ->
                            val uploadResult = DivoApi.userRepository.uploadPhoto(file)
                            if (uploadResult is DivoResult.Success) {
                                uploadedFiles.add(uploadResult.value)
                            }
                        }
                    }
                }
                
                val selectedCity = state.value.selectedCity
                // A city from the bundled list is sent by its GeoNames id; the name lookup through the geocoder
                // is left for a city not matched to the list (id 0, e.g. an old event's city)
                val geonamesCityId = selectedCity?.id?.takeIf { it > 0 }
                var resolvedCityId: Int? = null
                if (selectedCity != null && geonamesCityId == null) {
                    try {
                        val geoResponse = DivoApi.geoService.searchByAddressName(selectedCity.name)
                        resolvedCityId = geoResponse.data?.firstOrNull()?.city?.id
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
                
                if (resolvedCityId == null && geonamesCityId == null) {
                    sendEffect(Effect.ShowError(org.telegram.messenger.LocaleController.getString(org.telegram.messenger.R.string.EventCityNotSupported)))
                    setState { copy(isUploading = false) }
                    return@launch
                }
                
                val request = state.value.toCreateEventRequest(uploadedFiles, resolvedCityId, geonamesCityId)
                val result = state.value.editingEventId?.let { eventId ->
                    DivoApi.eventRepository.updateEvent(eventId, request)
                } ?: DivoApi.eventRepository.createEvent(request)
                if (result is DivoResult.Success) {
                    if (state.value.editingEventId != null) {
                        DivoAnalytics.logEvent(AnalyticsEvent.EventEdited(state.value.editingEventId!!.toLong()))
                    } else {
                        DivoAnalytics.logEvent(AnalyticsEvent.EventCreateSuccess(result.value.id.toLong()))
                    }
                    sendEffect(Effect.EventPublished)
                    setState { copy(isUploading = false) }
                } else {
                    sendEffect(Effect.ShowError(result.getErrorMessage()))
                    setState { copy(isUploading = false) }
                }
            } catch (e: Exception) {
                sendEffect(Effect.ShowError(e.message ?: "Unknown error"))
                setState { copy(isUploading = false) }
            }
        }
    }

    private fun loadPaymentTypes() {
        viewModelScope.launch {
            val result = DivoApi.paymentRepository.getPayments()
            if (result is DivoResult.Success) {
                val payments = result.value.data
                val context = ApplicationLoader.applicationContext
                // Фиксированная шкала из схемы: в час / в смену / за съёмочный день /
                // за проект / по договоренности. Локальные подписи гарантируют одинаковый
                // список независимо от того, задеплоена ли новая версия словаря на бэке.
                val frequencies = listOf(
                    PaymentFrequencyDto(1, context.getString(R.string.EventPaymentPerHour)),
                    PaymentFrequencyDto(5, context.getString(R.string.EventPaymentPerShift)),
                    PaymentFrequencyDto(2, context.getString(R.string.EventPaymentPerShootingDay)),
                    PaymentFrequencyDto(4, context.getString(R.string.EventPaymentPerProject)),
                    PaymentFrequencyDto(6, context.getString(R.string.EventPaymentNegotiable)),
                )
                setState {
                    copy(
                        paymentTypes = payments.paymentType,
                        paymentFrequencies = frequencies,
                        selectedPaymentType = payments.paymentType.find { it.title == "Free" },
                        selectedPaymentFrequency = frequencies.firstOrNull()
                    )
                }
            } else {
                sendEffect(Effect.ShowError(result.getErrorMessage()))
            }
        }
    }

    private fun loadCities() {
        viewModelScope.launch {
            val list = DivoApi.locationRepository.getCities()
            setState { copy(allCities = list) }
        }
    }

    /**
     * The event can't end before it starts. The end picker is bounded by the start date,
     * this keeps the end in sync when the start itself moves past the end (or data is odd).
     */
    private fun State.clampEndToStart(): State {
        if (eventDate.isBlank() || eventTime.isBlank() || eventDateTo.isBlank() || eventTimeTo.isBlank()) return this
        val from = dateTimeToMillis(eventDate, eventTime) ?: return this
        val to = dateTimeToMillis(eventDateTo, eventTimeTo) ?: return this
        if (to >= from) return this
        return copy(eventDateTo = eventDate, eventTimeTo = eventTime)
    }

    /** Rebuilds the flat address text (street/house/apt + city) from the stored address of an edited event. */
    private fun buildAddressText(address: EventAddress?): String {
        if (address == null) return ""
        val street = listOfNotNull(address.street, address.house, address.apartment)
            .filter { it.isNotBlank() }
            .joinToString(" ")
        val lines = listOfNotNull(
            street.takeIf { it.isNotBlank() },
            address.cityName.takeIf { it.isNotBlank() }
        )
        return if (lines.isNotEmpty()) lines.joinToString(", ") else (address.formatted ?: "")
    }

    private fun dateTimeToMillis(date: String, time: String): Long? {
        val dateFormats = listOf("dd.MM.yyyy")
        var parsedDate: java.util.Date? = null
        for (format in dateFormats) {
            try {
                val sdf = java.text.SimpleDateFormat(format, java.util.Locale.US)
                parsedDate = sdf.parse(date)
                if (parsedDate != null) break
            } catch (_: Exception) {}
        }
        if (parsedDate == null) return null

        val timeFormats = listOf("hh:mm a", "HH:mm a", "HH:mm")
        var parsedTime: java.util.Date? = null
        for (format in timeFormats) {
            try {
                val sdf = java.text.SimpleDateFormat(format, java.util.Locale.US)
                parsedTime = sdf.parse(time)
                if (parsedTime != null) break
            } catch (_: Exception) {}
        }
        if (parsedTime == null) return null

        val calendar = java.util.Calendar.getInstance()
        calendar.time = parsedDate
        val timeCal = java.util.Calendar.getInstance()
        timeCal.time = parsedTime
        calendar.set(java.util.Calendar.HOUR_OF_DAY, timeCal.get(java.util.Calendar.HOUR_OF_DAY))
        calendar.set(java.util.Calendar.MINUTE, timeCal.get(java.util.Calendar.MINUTE))
        calendar.set(java.util.Calendar.SECOND, 0)
        calendar.set(java.util.Calendar.MILLISECOND, 0)
        return calendar.timeInMillis
    }

    private fun loadCountries(): Job {
        return viewModelScope.launch {
            val list = DivoApi.locationRepository.getCountries()
            setState { copy(allCountries = list) }
        }
    }

    private fun loadCurrentUser() {
        viewModelScope.launch {
            when (val result = DivoApi.userRepository.getCurrentUserInfo()) {
                is DivoResult.Success -> setState { copy(currentUser = result.value) }
                else -> sendEffect(Effect.ShowError(result.getErrorMessage()))
            }
        }
    }
}
