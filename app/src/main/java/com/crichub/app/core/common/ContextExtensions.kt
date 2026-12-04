package com.crichub.app.core.common

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper

/**
 * A ContextWrapper that retains a reference to the activity context while delegating
 * resource and configuration operations to a localized Context.
 */
class LocalizedContextWrapper(
    val activityContext: Context,
    localizedContext: Context,
) : ContextWrapper(localizedContext)

/**
 * Safely traverses context wrappers to find the underlying Activity.
 */
tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is LocalizedContextWrapper -> activityContext.findActivity()
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
