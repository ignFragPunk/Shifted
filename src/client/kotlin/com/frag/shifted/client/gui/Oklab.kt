package com.frag.shifted.client.gui

import kotlin.math.cbrt
import kotlin.math.pow
import kotlin.math.sqrt

// color math, mixing in OKLab doesn't go gray in the middle like rgb does
object Oklab {
    fun mix(a: Int, b: Int, t: Float): Int {
        val p = lab(a)
        val q = lab(b)
        return rgb(FloatArray(3) { p[it] + (q[it] - p[it]) * t })
    }

    // darker, k = how much is left (0.7 = 70%)
    fun shade(c: Int, k: Float): Int = lab(c).let { rgb(floatArrayOf(it[0] * k, it[1] * k, it[2] * k)) }

    fun lightness(c: Int) = lab(c)[0]

    // same hue at lightness l, colorfulness capped at maxC
    fun surface(c: Int, l: Float, maxC: Float): Int {
        val p = lab(c)
        val ch = sqrt(p[1] * p[1] + p[2] * p[2])
        val k = if (ch > maxC) maxC / ch else 1f
        return rgb(floatArrayOf(l, p[1] * k, p[2] * k))
    }

    private fun lin(c: Int) = (c / 255f).let { if (it <= 0.04045f) it / 12.92f else ((it + 0.055f) / 1.055f).pow(2.4f) }
    private fun srgb(v: Float) = (if (v <= 0.0031308f) v * 12.92f else 1.055f * v.pow(1 / 2.4f) - 0.055f)
        .coerceIn(0f, 1f).let { (it * 255 + 0.5f).toInt() }

    // matrices from bottosson.github.io/posts/oklab
    private fun lab(c: Int): FloatArray {
        val r = lin(c shr 16 and 255)
        val g = lin(c shr 8 and 255)
        val b = lin(c and 255)
        val l = cbrt(0.4122214708f * r + 0.5363325363f * g + 0.0514459929f * b)
        val m = cbrt(0.2119034982f * r + 0.6806995451f * g + 0.1073969566f * b)
        val s = cbrt(0.0883024619f * r + 0.2817188376f * g + 0.6299787005f * b)
        return floatArrayOf(
            0.2104542553f * l + 0.7936177850f * m - 0.0040720468f * s,
            1.9779984951f * l - 2.4285922050f * m + 0.4505937099f * s,
            0.0259040371f * l + 0.7827717662f * m - 0.8086757660f * s,
        )
    }

    private fun rgb(o: FloatArray): Int {
        val l = (o[0] + 0.3963377774f * o[1] + 0.2158037573f * o[2]).let { it * it * it }
        val m = (o[0] - 0.1055613458f * o[1] - 0.0638541728f * o[2]).let { it * it * it }
        val s = (o[0] - 0.0894841775f * o[1] - 1.2914855480f * o[2]).let { it * it * it }
        val r = srgb(4.0767416621f * l - 3.3077115913f * m + 0.2309699292f * s)
        val g = srgb(-1.2684380046f * l + 2.6097574011f * m - 0.3413193965f * s)
        val b = srgb(-0.0041960863f * l - 0.7034186240f * m + 1.7076147010f * s)
        return (r shl 16) or (g shl 8) or b
    }
}