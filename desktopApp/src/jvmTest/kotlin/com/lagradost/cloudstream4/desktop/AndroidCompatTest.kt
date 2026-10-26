package com.lagradost.cloudstream4.desktop

import android.net.Uri
import android.util.Base64
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

/** Expected values are what the real Android classes return, since extensions depend on exactly that behaviour. */
class AndroidCompatTest {
    @Test
    fun base64FlagsMatchAndroid() {
        val hello = "hello world".toByteArray()
        assertEquals("aGVsbG8gd29ybGQ=\n", Base64.encodeToString(hello, Base64.DEFAULT))
        assertEquals("aGVsbG8gd29ybGQ=", Base64.encodeToString(hello, Base64.NO_WRAP))
        assertEquals("aGVsbG8gd29ybGQ", Base64.encodeToString(hello, Base64.NO_WRAP or Base64.NO_PADDING))
        assertEquals("-_8", Base64.encodeToString(byteArrayOf(-5, -1), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING))
        assertContentEquals(hello, Base64.decode("aGVsbG8gd29ybGQ=\n", Base64.DEFAULT))
        assertContentEquals(hello, Base64.decode("aGVsbG8gd29ybGQ", Base64.DEFAULT))
        assertContentEquals(byteArrayOf(-5, -1), Base64.decode("-_8", Base64.URL_SAFE))
        val long = ByteArray(100) { it.toByte() }
        assertEquals(2, Base64.encodeToString(long, Base64.DEFAULT).trimEnd('\n').count { it == '\n' } + 1)
    }

    @Test
    fun uriParsesLikeAndroid() {
        val u = Uri.parse("https://user@example.com:8080/a/b%20c/d.mp4?x=1&y=a+b&x=2#frag")
        assertEquals("https", u.getScheme()); assertEquals("example.com", u.getHost()); assertEquals(8080, u.getPort())
        assertEquals("/a/b c/d.mp4", u.getPath()); assertEquals("d.mp4", u.getLastPathSegment())
        assertEquals("a b", u.getQueryParameter("y")); assertEquals(listOf("1", "2"), u.getQueryParameters("x"))
        assertEquals(setOf("x", "y"), u.getQueryParameterNames()); assertEquals("frag", u.getFragment())
        assertEquals(listOf("a", "b c", "d.mp4"), u.getPathSegments())
        assertEquals(-1, Uri.parse("http://h/p").getPort())
    }

    @Test
    fun uriBuilderEncodes() {
        val u = Uri.parse("https://api.test/v1").buildUpon().appendPath("my show").appendQueryParameter("q", "a b&c").build()
        assertEquals("https://api.test/v1/my%20show?q=a%20b%26c", u.toString())
        assertEquals("a%20b%2Fc", Uri.encode("a b/c")); assertEquals("a b/c", Uri.decode("a%20b%2Fc"))
    }

    @Test
    fun errorsAreExplainedInPlainLanguage() {
        val missing = RuntimeException("outer", NoClassDefFoundError("android/widget/Toast"))
        assertEquals("needs an Android feature the desktop app does not have yet (Toast)", com.lagradost.cloudstream4.desktop.catalog.ErrorText.of(missing))
        assertEquals("the site took too long to answer", com.lagradost.cloudstream4.desktop.catalog.ErrorText.of(java.net.SocketTimeoutException()))
        assertEquals("boom", com.lagradost.cloudstream4.desktop.catalog.ErrorText.of(IllegalStateException("boom")))
    }

    @Test
    fun pluginContextIsAnActivityAndStubLoaderFillsGaps() {
        val ctx = com.lagradost.cloudstream4.desktop.compat.DesktopContext(java.io.File(kotlin.io.path.createTempDirectory("ctx").toFile(), "p"))
        assertEquals(true, (ctx as Any) is androidx.appcompat.app.AppCompatActivity)
        val loader = com.lagradost.cloudstream4.desktop.plugins.AndroidStubLoader(javaClass.classLoader)
        val linear = loader.loadClass("android.widget.LinearLayout")
        assertEquals("android.view.ViewGroup", linear.superclass.name)
        assertEquals(true, loader.loadClass("android.view.View\$OnClickListener").isInterface)
        assertEquals("android.view.View", loader.loadClass("android.widget.CheckBox").superclass.superclass.superclass.superclass.name)
        // Real compat classes win over stubs
        assertEquals(android.net.Uri::class.java, loader.loadClass("android.net.Uri"))
    }
}
