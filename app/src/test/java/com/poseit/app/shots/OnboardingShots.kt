package com.poseit.app.shots

import com.poseit.app.ui.onboarding.OnboardingContent
import org.junit.Test
import org.robolectric.annotation.Config

/** The first screen; it has to fit without scrolling, on a small phone and with large text too. */
class OnboardingShots : Shots() {
    @Test fun firstLaunch() = shot("onboarding", before = { systemBars() }) { OnboardingContent {} }
    @Test fun firstLaunchDark() = shot("onboarding", dark = true, before = { systemBars() }) { OnboardingContent {} }
    @Test @Config(qualifiers = SMALL) fun small() = shot("onboarding_small", before = { systemBars() }) { OnboardingContent {} }
    @Test fun largeText() = shot("onboarding_large", before = { systemBars() }) { LargeText { OnboardingContent {} } }
    @Test @Config(qualifiers = SMALL) fun smallLargeText() = shot("onboarding_small_large", before = { systemBars() }) { LargeText { OnboardingContent {} } }
}
