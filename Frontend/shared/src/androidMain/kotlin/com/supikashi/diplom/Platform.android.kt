package com.supikashi.diplom

import android.os.Build

internal actual val platformName: String
    get() = "Android ${Build.VERSION.SDK_INT}"
