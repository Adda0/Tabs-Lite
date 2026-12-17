package com.gbros.tabslite.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** An identity for device-owned content, not a server account. */
object LocalAccountAuth : AccountAuth by NoAccountAuth {
    const val UID = "local"
    override val currentUser = MutableStateFlow<AccountUser?>(AccountUser(UID, email = null)).asStateFlow()
}
