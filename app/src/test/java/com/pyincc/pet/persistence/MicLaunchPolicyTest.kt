package com.pyincc.pet.persistence

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MicLaunchPolicyTest {
    @Test fun freshInstallStartsReady() {
        assertTrue(MicLaunchPolicy.initialEnabled(saved = null))
    }

    @Test fun userChoiceIsKeptOnEveryLaunch() {
        assertFalse(MicLaunchPolicy.initialEnabled(saved = false))
        assertTrue(MicLaunchPolicy.initialEnabled(saved = true))
    }
}
