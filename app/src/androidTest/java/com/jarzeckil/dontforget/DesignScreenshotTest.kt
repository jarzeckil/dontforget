package com.jarzeckil.dontforget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.ExperimentalGlanceApi
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.compose
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.jarzeckil.dontforget.data.DontForgetDatabase
import com.jarzeckil.dontforget.data.RecurrenceType
import com.jarzeckil.dontforget.data.TaskRepository
import com.jarzeckil.dontforget.widget.DontForgetSquareWidget
import com.jarzeckil.dontforget.widget.DontForgetUpcomingWidget
import com.jarzeckil.dontforget.widget.DontForgetWidget
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Test

class DesignScreenshotTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val out = File(context.filesDir, "shots").apply { mkdirs() }

    private fun seed() = runBlocking {
        val db = DontForgetDatabase.getInstance(context)
        db.clearAllTables()
        val repo = TaskRepository(db)
        val today = LocalDate.now().toEpochDay()
        repo.createTask("Pay the electricity bill", today - 2, RecurrenceType.NONE, null)
        repo.createTask("Work/study with full focus and dedication.", today, RecurrenceType.NONE, null)
        repo.createTask("Woke up early.", today, RecurrenceType.NONE, null)
        repo.createTask("Light workout/walk.", today, RecurrenceType.NONE, null)
        repo.createTask("Call grandma", today + 1, RecurrenceType.NONE, null)
        repo.createTask("Dentist appointment", today + 4, RecurrenceType.NONE, null)
        val done = db.taskDao().getTasksForDate(today).first { it.title == "Woke up early." }
        repo.completeTask(done.id)
    }

    private fun save(bitmap: Bitmap, name: String) {
        File(out, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @OptIn(ExperimentalGlanceApi::class)
    private fun widget(widget: GlanceAppWidget, w: Int, h: Int, name: String) = runBlocking {
        val views = widget.compose(context, size = DpSize(w.dp, h.dp))
        val density = context.resources.displayMetrics.density
        val pw = (w * density).toInt(); val ph = (h * density).toInt()
        lateinit var bitmap: Bitmap
        instrumentation.runOnMainSync {
            val parent = FrameLayout(context)
            val view = views.apply(context, parent)
            parent.addView(view, FrameLayout.LayoutParams(pw, ph))
            parent.measure(View.MeasureSpec.makeMeasureSpec(pw, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(ph, View.MeasureSpec.EXACTLY))
            parent.layout(0, 0, pw, ph)
            bitmap = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888)
            Canvas(bitmap).apply { drawColor(0xFF5A7090.toInt()) }.let { parent.draw(it) }
        }
        save(bitmap, name)
    }

    @Test
    fun captureDesign() {
        seed()
        widget(DontForgetWidget(), 250, 200, "widget_today")
        widget(DontForgetSquareWidget(), 250, 250, "widget_square")
        widget(DontForgetUpcomingWidget(), 250, 330, "widget_plan")
        widget(DontForgetWidget(), 150, 150, "widget_compact")
        ActivityScenario.launch(MainActivity::class.java).use {
            Thread.sleep(6000)
            save(instrumentation.uiAutomation.takeScreenshot(), "app_list")
        }
    }
}
