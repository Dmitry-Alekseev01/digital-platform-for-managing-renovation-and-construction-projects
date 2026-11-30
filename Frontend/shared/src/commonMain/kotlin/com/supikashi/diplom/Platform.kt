package com.supikashi.diplom

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform