package org.andstatus.todoagenda.util

import io.kotest.matchers.shouldBe
import org.junit.Test

class PermissionsUtilTest {
    @Test
    fun instrumentationEnablesTestMode() {
        PermissionsUtil.isTestMode shouldBe true
    }
}
