package org.telegram.divo.dal.dto.user

import com.google.gson.annotations.SerializedName

class CurrenciesResponse(
    @SerializedName("data") val data: List<CurrencyDto>
)

class CurrencyDto(
    @SerializedName("id") val id: String,
    @SerializedName("title") val title: String
)
