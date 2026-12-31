package com.pyincc.pet

import android.content.Context
import android.webkit.ConsoleMessage
import android.webkit.WebView
import android.webkit.JavascriptInterface
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.filters.SdkSuppress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.LinkedBlockingQueue
import java.io.File
import org.json.JSONObject

/** Runs the actual Android adapter callback, including its posted main-thread work. */
@SdkSuppress(minSdkVersion = 26)
class WebViewErrorDeviceTest {
    class EyeProbe(private val counts: LinkedBlockingQueue<Int>) {
        @JavascriptInterface fun measured(value: Int) { counts.offer(value) }
    }
    @Test fun localGlbRendersIntoAnOnscreenViewport() {
        val terminal = CountDownLatch(1)
        val failures = CopyOnWriteArrayList<String>()
        val type = Class.forName("com.pyincc.pet.render3d.LocalPetWebView")
        val constructor = type.getDeclaredConstructor(Context::class.java, Boolean::class.javaPrimitiveType).apply { isAccessible = true }
        fun call(name: String, web: WebView) = type.getDeclaredMethod(name).apply { isAccessible = true }.invoke(web)
        var web: WebView? = null
        val eyeCounts = LinkedBlockingQueue<Int>()
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            try {
                scenario.onActivity { activity ->
                    val current = constructor.newInstance(activity, true) as WebView
                    web = current
                    current.addJavascriptInterface(EyeProbe(eyeCounts), "EyeProbe")
                    type.getDeclaredMethod("setOnReady", kotlin.jvm.functions.Function0::class.java).apply { isAccessible = true }
                        .invoke(current, { terminal.countDown(); Unit })
                    type.getDeclaredMethod("setOnFailure", kotlin.jvm.functions.Function1::class.java).apply { isAccessible = true }
                        .invoke(current, { message: String -> failures.add(message); terminal.countDown(); Unit })
                    activity.setContentView(current)
                    type.getDeclaredMethod("setForeground", Boolean::class.javaPrimitiveType).apply { isAccessible = true }.invoke(current, true)
                    call("start", current)
                }
                assertTrue("No GLB readiness callback within 120s", terminal.await(120, TimeUnit.SECONDS))
                assertEquals(emptyList<String>(), failures.toList())
                val measured = CountDownLatch(1)
                var dimensions = ""
                scenario.onActivity {
                    web!!.evaluateJavascript("JSON.stringify({height:document.getElementById('pet').getBoundingClientRect().height,bottom:document.getElementById('pet').getBoundingClientRect().bottom})") { value ->
                        dimensions = org.json.JSONTokener(value).nextValue() as String
                        measured.countDown()
                    }
                }
                assertTrue(measured.await(10, TimeUnit.SECONDS))
                val rect = JSONObject(dimensions)
                assertTrue(dimensions, rect.getDouble("height") > 0 && rect.getDouble("bottom") > 0)
                val samples = mutableListOf<Int>()
                for ((index, clip) in listOf("Idle", "Sleep", "Idle").withIndex()) {
                    scenario.onActivity {
                        web!!.evaluateJavascript("""
                            window.PyinccPet.receive({clip:'$clip',version:${index + 1},speed:1,loop:true,jaw:'JawRest',jawSpeed:1,room:false,inspect:false});
                            setTimeout(async function(){
                              try {
                                var v=document.getElementById('pet');v.pause();var img=new Image();
                                await new Promise(function(ok,no){img.onload=ok;img.onerror=no;img.src=v.toDataURL('image/png');});
                                var c=document.createElement('canvas');c.width=c.height=128;var ctx=c.getContext('2d');ctx.drawImage(img,0,0,128,128);
                                var p=ctx.getImageData(0,0,128,128).data,n=0;
                                for(var j=0;j<p.length;j+=4)if(p[j+3]>32&&p[j+2]-p[j]>25&&p[j+2]-p[j+1]>15)n++;
                                EyeProbe.measured(n);
                              } catch(e) {EyeProbe.measured(-1);}
                            },250);
                        """.trimIndent(), null)
                    }
                    val count = eyeCounts.poll(45, TimeUnit.SECONDS)
                        ?: throw AssertionError("No rendered eye sample for $clip")
                    assertTrue("Eye readback failed for $clip", count >= 0)
                    samples += count
                    val instrumentation = InstrumentationRegistry.getInstrumentation()
                    instrumentation.uiAutomation.takeScreenshot()?.let { bitmap ->
                        File(instrumentation.targetContext.getExternalFilesDir(null), "morph-$index-$clip.png").outputStream().use {
                            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                        }
                        bitmap.recycle()
                    }
                }
                println("CPU cat Idle/Sleep/Idle blue eye samples: $samples")
                assertTrue("Awake CPU cat must show blue eyes: $samples", samples[0] >= 6)
                assertTrue("Sleep must close the eyes: $samples", samples[1] < samples[0] / 2.0)
                assertTrue("Idle must reopen the eyes: $samples", samples[2] >= samples[0] * 0.6)
            } finally { scenario.onActivity { web?.let { call("release", it) } } }
        }
    }

    @Test fun unrelatedConsoleResourceErrorDoesNotFailPetOrDetachItsWebView() {
        val failures = CopyOnWriteArrayList<String>()
        val type = Class.forName("com.pyincc.pet.render3d.LocalPetWebView")
        val constructor = type.getDeclaredConstructor(Context::class.java, Boolean::class.javaPrimitiveType)
            .apply { isAccessible = true }
        val setter = type.getDeclaredMethod("setOnFailure", kotlin.jvm.functions.Function1::class.java)
            .apply { isAccessible = true }
        val release = type.getDeclaredMethod("release").apply { isAccessible = true }
        var web: WebView? = null
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            try {
                scenario.onActivity { activity ->
                    val current = constructor.newInstance(activity, true) as WebView
                    web = current
                    setter.invoke(current, { message: String -> failures.add(message); Unit })
                    activity.setContentView(current)
                    current.webChromeClient!!.onConsoleMessage(ConsoleMessage(
                        "Failed to load resource: the server responded with a status of 403 (Blocked)",
                        "https://appassets.androidplatform.net/favicon.ico", 0,
                        ConsoleMessage.MessageLevel.ERROR,
                    ))
                }
                InstrumentationRegistry.getInstrumentation().waitForIdleSync()
                assertEquals("A favicon error is not a failed GLB renderer", emptyList<String>(), failures.toList())
            } finally {
                scenario.onActivity { web?.let { release.invoke(it) } }
            }
        }
    }
}
