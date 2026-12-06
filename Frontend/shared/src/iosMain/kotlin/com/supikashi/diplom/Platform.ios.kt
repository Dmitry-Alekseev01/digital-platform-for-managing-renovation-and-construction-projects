package com.supikashi.diplom

import platform.UIKit.UIDevice

internal actual val platformName: String
    get() = UIDevice.currentDevice.systemName() + " " + UIDevice.currentDevice.systemVersion
