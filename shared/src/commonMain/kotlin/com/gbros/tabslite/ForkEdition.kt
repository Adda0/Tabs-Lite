package com.gbros.tabslite

/**
 * Whether this edition is the fork's local-first one. [Edition.FOSS] has no online accounts or
 * playlist sharing with people; on Android its Pro features are free, and notes, ratings and
 * authored tabs are kept on the device.
 */
val Edition.localFirst: Boolean get() = this == Edition.FOSS
