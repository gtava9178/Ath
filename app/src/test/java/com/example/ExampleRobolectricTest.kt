package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.sandbox.VirtualStorageManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("RootBox", appName)
  }

  @Test
  fun `virtual storage manager creates system directories and su binary`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val storageManager = VirtualStorageManager(context)
    storageManager.initVirtualDirectories()

    val suPath = storageManager.getVirtualSuPath()
    assertNotNull(suPath)
    assertTrue(File(suPath).exists())
  }
}
