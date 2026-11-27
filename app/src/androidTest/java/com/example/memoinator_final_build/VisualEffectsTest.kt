package com.example.memoinator_final_build

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class VisualEffectsTest {
    @get:Rule val ui = createComposeRule()
    @Test fun launcherArtwork() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val pm = context.packageManager
        val intent = requireNotNull(pm.getLaunchIntentForPackage(context.packageName))
        val icon = pm.getActivityIcon(intent)
        val bitmap = Bitmap.createBitmap(144,144,Bitmap.Config.ARGB_8888)
        icon.setBounds(0,0,144,144)
        icon.draw(Canvas(bitmap))
        var white = 0
        var violet = 0
        for (x in 0 until 144) for (y in 0 until 144) {
            val p = bitmap.getPixel(x,y)
            if (Color.red(p)>220 && Color.green(p)>220 && Color.blue(p)>220) white++
            if (Color.blue(p)>100 && Color.blue(p)>Color.green(p)*2) violet++
        }
        assertTrue(white>80 && violet>300)
    }
    @Test fun shimmerAndSparks() {
        val instrument = InstrumentationRegistry.getInstrumentation()
        val previous = android.provider.Settings.Global.getFloat(instrument.targetContext.contentResolver, "animator_duration_scale", 1f)
        fun scale(value:Float) {
            android.os.ParcelFileDescriptor.AutoCloseInputStream(instrument.uiAutomation.executeShellCommand("settings put global animator_duration_scale $value")).use { it.readBytes() }
        }
        scale(0f)
        try {
        ui.mainClock.autoAdvance = false
        ui.setContent { GenerateMemeButton {} }
        val button = ui.onNodeWithText("ϟ    Сгенерировать мем").onParent()
        fun frame() = button.captureToImage().asAndroidBitmap()
        ui.mainClock.advanceTimeBy(150)
        val first = frame()
        ui.mainClock.advanceTimeBy(3300)
        assertTrue(first.sameAs(frame()))
        scale(1f)
        ui.mainClock.advanceTimeBy(2500)
        val frames = mutableSetOf<Int>()
        ui.mainClock.advanceTimeBy(1100)

        var green = false
        repeat(38) {
            ui.mainClock.advanceTimeBy(100)
            val bitmap = frame()
            val sample = IntArray(bitmap.width)
            bitmap.getPixels(sample,0,bitmap.width,0,minOf(35,bitmap.height-1),bitmap.width,1)
            frames.add(sample.contentHashCode())
            if (!green) {
                for (y in 0 until minOf(bitmap.height,220) step 2) for (x in 0 until bitmap.width step 2) {
                    val p = bitmap.getPixel(x,y)
                    if (Color.green(p)>170 && Color.green(p)>Color.red(p)+45 && Color.green(p)>Color.blue(p)+30) green = true
                }
            }
        }
        assertTrue(frames.size > 2)
        assertTrue(green)
        } finally { scale(previous) }
    }
}


