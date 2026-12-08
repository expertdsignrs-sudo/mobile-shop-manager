// Stand-ins for android.graphics so PdfWriter can run on a plain JVM. Every drawing call is recorded
// (text, position, size) and written out as JSON, so the page layout can be inspected and drawn to a picture.
package android.graphics

object Color {
    const val BLACK = 0xFF000000.toInt(); const val WHITE = 0xFFFFFFFF.toInt(); const val GRAY = 0xFF888888.toInt()
    fun rgb(r: Int, g: Int, b: Int): Int = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
}

class Typeface { companion object { val DEFAULT = Typeface(); val DEFAULT_BOLD = Typeface() } }

class Paint() {
    constructor(flags: Int) : this()
    companion object { const val ANTI_ALIAS_FLAG = 1 }
    var textSize = 12f
    var color = Color.BLACK
    var typeface: Typeface = Typeface.DEFAULT
    var strokeWidth = 1f
    fun measureText(t: String): Float = t.length * textSize * 0.5f * (if (typeface === Typeface.DEFAULT_BOLD) 1.08f else 1f)
}

class Bitmap(val width: Int, val height: Int) {
    companion object { fun createScaledBitmap(b: Bitmap, w: Int, h: Int, f: Boolean) = Bitmap(w, h) }
}

class Canvas {
    val ops = mutableListOf<String>()
    private fun j(s: String) = "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
    fun drawText(t: String, x: Float, y: Float, p: Paint) { ops += "{\"op\":\"text\",\"t\":${j(t)},\"x\":$x,\"y\":$y,\"size\":${p.textSize},\"bold\":${p.typeface === Typeface.DEFAULT_BOLD},\"color\":${p.color}}" }
    fun drawLine(a: Float, b: Float, c: Float, d: Float, p: Paint) { ops += "{\"op\":\"line\",\"x1\":$a,\"y1\":$b,\"x2\":$c,\"y2\":$d,\"color\":${p.color},\"w\":${p.strokeWidth}}" }
    fun drawRect(a: Float, b: Float, c: Float, d: Float, p: Paint) { ops += "{\"op\":\"rect\",\"x1\":$a,\"y1\":$b,\"x2\":$c,\"y2\":$d,\"color\":${p.color}}" }
    fun drawBitmap(bm: Bitmap, x: Float, y: Float, p: Paint?) { ops += "{\"op\":\"image\",\"x\":$x,\"y\":$y,\"w\":${bm.width},\"h\":${bm.height}}" }
}
