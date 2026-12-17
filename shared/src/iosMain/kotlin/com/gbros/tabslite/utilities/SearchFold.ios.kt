package com.gbros.tabslite.utilities

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSString
import platform.Foundation.decomposedStringWithCanonicalMapping

@OptIn(ExperimentalForeignApi::class)
internal actual fun canonicalBase(c: Char): Char {
    val text: Any = c.toString()
    return (text as NSString).decomposedStringWithCanonicalMapping[0]
}
