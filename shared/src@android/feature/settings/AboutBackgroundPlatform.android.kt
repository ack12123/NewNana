package com.tutupai.newnana.feature.settings

import android.os.Build

internal actual fun isAboutFlowingBackgroundHostAllowed(): Boolean = !Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
