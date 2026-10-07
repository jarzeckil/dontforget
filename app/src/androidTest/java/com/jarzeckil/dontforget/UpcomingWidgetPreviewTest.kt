package com.jarzeckil.dontforget

import android.content.Context
import android.appwidget.AppWidgetProviderInfo
import androidx.collection.intSetOf
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.filters.SdkSuppress
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.jarzeckil.dontforget.widget.DontForgetUpcomingWidgetReceiver
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.Assert.assertTrue
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 35)
class UpcomingWidgetPreviewTest {
    @Test
    fun upcomingPreviewRendersOverdueTodayAndTomorrowWithoutThrowing() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        // Exercise the actual Glance composition and ID validation, outside the
        // Activity's optional-preview exception boundary.
        val result = GlanceAppWidgetManager(context).setWidgetPreviews(
            DontForgetUpcomingWidgetReceiver::class,
            intSetOf(AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN)
        )
        // Android can rate-limit publication, but Glance still composes first.
        assertTrue(result == GlanceAppWidgetManager.SET_WIDGET_PREVIEWS_RESULT_SUCCESS ||
            result == GlanceAppWidgetManager.SET_WIDGET_PREVIEWS_RESULT_RATE_LIMITED)
        Unit
    }
}
