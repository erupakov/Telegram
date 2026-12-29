package org.telegram.divo.dal.dto.event

import com.google.gson.annotations.SerializedName

data class EventListRequest(
    @SerializedName("offset") val offset: Int,
    @SerializedName("limit") val limit: Int,
    @SerializedName("creatorId") val creatorId: Int? = null,
    /** true — только события, сохранённые (избранные) текущим пользователем. */
    @SerializedName("favourite") val favourite: Boolean? = null,
)
