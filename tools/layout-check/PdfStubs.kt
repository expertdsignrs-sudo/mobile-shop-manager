package android.graphics.pdf

import android.graphics.Canvas
import java.io.OutputStream

class PdfDocument {
    class PageInfo private constructor(val w: Int, val h: Int, val n: Int) {
        class Builder(private val w: Int, private val h: Int, private val n: Int) { fun create() = PageInfo(w, h, n) }
    }
    class Page(val info: PageInfo) { val canvas = Canvas() }
    private val pages = mutableListOf<Page>()
    fun startPage(i: PageInfo) = Page(i)
    fun finishPage(p: Page) { pages += p }
    fun writeTo(out: OutputStream) {
        val s = pages.joinToString(",", "[", "]") { "{\"w\":${it.info.w},\"h\":${it.info.h},\"ops\":[" + it.canvas.ops.joinToString(",") + "]}" }
        out.write(s.toByteArray())
    }
    fun close() {}
}
