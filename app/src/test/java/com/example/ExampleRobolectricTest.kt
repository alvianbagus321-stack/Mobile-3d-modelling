package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.SceneSnapshot
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("MeshForge", appName)
  }

  @Test
  fun phase6_sceneSnapshotAnimationVfxParse() {
    val stateJson = JSONObject(
      """
      {
        "animation": {
          "fps": 60,
          "startFrame": 0,
          "endFrame": 180,
          "currentFrame": 45,
          "loop": true,
          "playing": true,
          "trackCount": 2,
          "totalKeyframes": 6,
          "keyframeFrames": [0, 45, 90],
          "activeObjectKeyframeFrames": [0, 45]
        },
        "vfx": {
          "layers": [
            {
              "id": "vfx_1",
              "name": "Sword Slash",
              "kind": "slash_arc",
              "triggerFrame": 30,
              "durationFrames": 14,
              "color": "#38BDF8",
              "detail": "Slash VFX"
            }
          ],
          "postProcess": {
            "bloomEnabled": true,
            "bloomStrength": 1.1,
            "bloomThreshold": 0.65,
            "vignette": 0.25,
            "chromaticAberration": 0.15
          }
        }
      }
      """.trimIndent()
    )
    val snap = SceneSnapshot.fromEngineStateJson(stateJson)
    assertEquals(60, snap.animation.fps)
    assertEquals(45, snap.animation.currentFrame)
    assertEquals(listOf(0, 45, 90), snap.animation.keyframeFrames)
    assertEquals(listOf(0, 45), snap.animation.activeObjectKeyframeFrames)
    assertEquals(1, snap.vfx.layers.size)
    assertEquals(listOf(30), snap.vfx.vfxTriggerFrames)
    assertTrue(snap.vfx.postProcess.bloomEnabled)
    assertEquals(0.25f, snap.vfx.postProcess.vignette, 0.001f)
  }
}
