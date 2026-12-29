package org.telegram.divo.screen.search.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.telegram.divo.components.inputs.DivoTextField
import org.telegram.divo.common.featureflags.DivoFeatureFlags
import org.telegram.divo.components.inputs.RoundedButton
import org.telegram.divo.style.AppTheme
import org.telegram.messenger.R

@Composable
fun SearchRow(
    value: String,
    onSearchFaceClicked: () -> Unit,
    onFilterClicked: () -> Unit,
    onValueChanged: (String) -> Unit,
    onBack: () -> Unit,
    onSearchConfirmed: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DivoTextField(
            modifier = Modifier
                .weight(1f)
                .height(40.dp),
            value = value,
            onValueChange = onValueChanged,
            onSearchConfirmed = onSearchConfirmed,
            cornerRadius = 99.dp,
            leadingIcon = R.drawable.ic_divo_search_24,
            // Кнопка поиска по лицу — Face Recognition, скрыта, если фича выключена в админке.
            trailingIcon = if (DivoFeatureFlags.isEnabled(DivoFeatureFlags.FACE_RECOGNITION)) R.drawable.ic_divo_face_rec else null,
            trailingIconColor = AppTheme.colors.onBackground,
            onTrailingIconClick = onSearchFaceClicked,
            backgroundColor = AppTheme.colors.onBackground,
            horizontalContentPadding = 12.dp,
            textStyle = TextStyle(fontSize = 14.sp),
            placeholder = stringResource(R.string.SearchByName),
        )
        Spacer(Modifier.width(10.dp))
        RoundedButton(
            resId = R.drawable.ic_divo_filter,
            iconSize = 24.dp,
            paddingEnd = 0.dp,
            iconTint = AppTheme.colors.textPrimary,
            onClick = onFilterClicked
        )
        Spacer(Modifier.width(10.dp))
        RoundedButton(
            resId = R.drawable.ic_divo_close,
            iconTint = AppTheme.colors.textPrimary,
            paddingEnd = 0.dp,
            onClick = onBack
        )
    }
}