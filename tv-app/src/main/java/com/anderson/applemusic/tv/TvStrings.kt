package com.anderson.applemusic.tv

import android.content.Context
import com.anderson.applemusic.core.CustomAction

internal fun CustomAction.localizedTitle(context: Context): String = when (action) {
    TvViewModel.ACTION_FAVORITE -> context.getString(R.string.action_favorite)
    TvViewModel.ACTION_ADD_TO_LIBRARY -> context.getString(R.string.add_to_library)
    TvViewModel.ACTION_CREATE_STATION -> context.getString(R.string.create_station)
    else -> title.ifBlank { action }
}
