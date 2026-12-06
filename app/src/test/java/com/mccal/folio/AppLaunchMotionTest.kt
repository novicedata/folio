package com.mccal.folio

import org.junit.Assert.assertEquals
import org.junit.Test

class AppLaunchMotionTest {
    @Test fun `Home steps back to the recipe's 85 percent and no further`() {
        assertEquals(1f, AppLaunchMotion.homeScale(0f), 0f)
        assertEquals(.85f, AppLaunchMotion.homeScale(1f), .0001f)
        assertEquals(.85f, AppLaunchMotion.homeScale(1.2f), .0001f)
    }

    @Test fun `the kept copy grows to the recipe's 1 point 3`() {
        assertEquals(1f, AppLaunchMotion.copyScale(0f), 0f)
        assertEquals(1.3f, AppLaunchMotion.copyScale(1f), .0001f)
        assertEquals(1.3f, AppLaunchMotion.copyScale(1.2f), .0001f)
    }

    @Test fun `the return settle lands at full size and full strength`() {
        assertEquals(AppLaunchMotion.RETURN_SCALE, AppLaunchMotion.returnScale(0f), 0f)
        assertEquals(1f, AppLaunchMotion.returnScale(1f), 0f)
        assertEquals(AppLaunchMotion.RETURN_ALPHA, AppLaunchMotion.returnAlpha(0f), 0f)
        assertEquals(1f, AppLaunchMotion.returnAlpha(1f), 0f)
    }

    @Test fun `the icon copy holds its strength past halfway, then gives it up`() {
        assertEquals(1f, AppLaunchMotion.cloneAlpha(0f), 0f)
        assertEquals(1f, AppLaunchMotion.cloneAlpha(.55f), .0001f)
        assertEquals(.5f, AppLaunchMotion.cloneAlpha(.775f), .0001f)
        assertEquals(0f, AppLaunchMotion.cloneAlpha(1f), .0001f)
    }

    @Test fun `the icon copy grows toward the window by the factor it is handed`() {
        assertEquals(1f, AppLaunchMotion.cloneScale(0f, 9f), 0f)
        assertEquals(5f, AppLaunchMotion.cloneScale(.5f, 9f), .0001f)
        assertEquals(9f, AppLaunchMotion.cloneScale(1f, 9f), .0001f)
    }
}
