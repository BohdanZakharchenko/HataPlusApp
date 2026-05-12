package org.hataplus.project

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform