package com.gbros.tabslite.utilities

import java.text.Normalizer

internal actual fun canonicalBase(c: Char): Char = Normalizer.normalize(c.toString(), Normalizer.Form.NFD)[0]
