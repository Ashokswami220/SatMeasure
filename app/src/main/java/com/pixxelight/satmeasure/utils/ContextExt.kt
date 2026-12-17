package com.pixxelight.satmeasure.utils

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper

/**
 * Unwraps any [ContextWrapper] chain (such as configuration-localized contexts)
 * to reliably retrieve the hosting [Activity].
 */
tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
