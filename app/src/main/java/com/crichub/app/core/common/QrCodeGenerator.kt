package com.crichub.app.core.common

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import java.nio.charset.StandardCharsets
import kotlin.math.abs

/**
 * Pure-Kotlin ISO/IEC 18004 QR Code encoder (Versions 1–5, ECC Level L, Byte mode).
 * Zero runtime permissions or external scanner libraries required.
 */
object QrCodeGenerator {

    private data class VersionSpec(
        val version: Int,
        val size: Int,
        val totalCodewords: Int,
        val dataCodewords: Int,
        val ecCodewords: Int,
        val alignmentCenters: IntArray,
    )

    private val VERSIONS = listOf(
        VersionSpec(1, 21, 26, 19, 7, intArrayOf()),
        VersionSpec(2, 25, 44, 34, 10, intArrayOf(6, 18)),
        VersionSpec(3, 29, 70, 55, 15, intArrayOf(6, 22)),
        VersionSpec(4, 33, 100, 80, 20, intArrayOf(6, 26)),
        VersionSpec(5, 37, 134, 108, 26, intArrayOf(6, 30)),
    )

    private val GF_EXP = IntArray(512)
    private val GF_LOG = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            GF_EXP[i] = x
            GF_LOG[x] = i
            x = x shl 1
            if (x and 0x100 != 0) {
                x = x xor 0x11D
            }
        }
        for (i in 255 until 512) {
            GF_EXP[i] = GF_EXP[i - 255]
        }
    }

    private fun gfMul(a: Int, b: Int): Int {
        if (a == 0 || b == 0) return 0
        return GF_EXP[GF_LOG[a] + GF_LOG[b]]
    }

    private fun reedSolomonRemainder(data: IntArray, ecLen: Int): IntArray {
        var gen = intArrayOf(1)
        for (i in 0 until ecLen) {
            val next = IntArray(gen.size + 1)
            val root = GF_EXP[i]
            for (j in gen.indices) {
                next[j] = next[j] xor gen[j]
                next[j + 1] = next[j + 1] xor gfMul(gen[j], root)
            }
            gen = next
        }
        val rem = IntArray(ecLen)
        for (b in data) {
            val factor = b xor rem[0]
            System.arraycopy(rem, 1, rem, 0, ecLen - 1)
            rem[ecLen - 1] = 0
            for (i in 0 until ecLen) {
                rem[i] = rem[i] xor gfMul(gen[i + 1], factor)
            }
        }
        return rem
    }

    fun encode(text: String): Array<BooleanArray> {
        val rawBytes = text.toByteArray(StandardCharsets.UTF_8)
        val neededDataBytes = 2 + rawBytes.size // 4-bit mode + 8-bit length + 4-bit terminator = 16 bits
        val spec = VERSIONS.firstOrNull { rawBytes.size <= it.dataCodewords - 2 } ?: VERSIONS.last()
        val payload = if (rawBytes.size > spec.dataCodewords - 2) {
            rawBytes.copyOf(spec.dataCodewords - 2)
        } else {
            rawBytes
        }

        val bitBuffer = ArrayList<Int>(spec.dataCodewords * 8)
        fun appendBits(value: Int, count: Int) {
            for (i in count - 1 downTo 0) {
                bitBuffer.add((value ushr i) and 1)
            }
        }

        // Byte mode = 0100, 8-bit character count for versions 1-9
        appendBits(0b0100, 4)
        appendBits(payload.size, 8)
        for (b in payload) {
            appendBits(b.toInt() and 0xFF, 8)
        }
        val maxDataBits = spec.dataCodewords * 8
        val terminatorBits = minOf(4, maxDataBits - bitBuffer.size)
        appendBits(0, terminatorBits)
        while (bitBuffer.size % 8 != 0) {
            bitBuffer.add(0)
        }
        var padByteIdx = 0
        while (bitBuffer.size < maxDataBits) {
            appendBits(if (padByteIdx % 2 == 0) 0xEC else 0x11, 8)
            padByteIdx++
        }

        val dataCodewords = IntArray(spec.dataCodewords) { i ->
            var v = 0
            for (bit in 0 until 8) {
                v = (v shl 1) or bitBuffer[i * 8 + bit]
            }
            v
        }
        val ecCodewords = reedSolomonRemainder(dataCodewords, spec.ecCodewords)
        val allCodewords = IntArray(spec.totalCodewords)
        dataCodewords.copyInto(allCodewords, 0)
        ecCodewords.copyInto(allCodewords, spec.dataCodewords)

        val size = spec.size
        val baseModules = Array(size) { BooleanArray(size) }
        val isFunction = Array(size) { BooleanArray(size) }

        fun setFunctionModule(row: Int, col: Int, dark: Boolean) {
            if (row in 0 until size && col in 0 until size) {
                baseModules[row][col] = dark
                isFunction[row][col] = true
            }
        }

        fun drawFinder(top: Int, left: Int) {
            for (dy in -1..7) {
                for (dx in -1..7) {
                    val r = top + dy
                    val c = left + dx
                    if (r !in 0 until size || c !in 0 until size) continue
                    val dist = maxOf(abs(dy - 3), abs(dx - 3))
                    val dark = (dy in 0..6 && dx in 0..6) && (dist != 2)
                    setFunctionModule(r, c, dark)
                }
            }
        }

        drawFinder(0, 0)
        drawFinder(0, size - 7)
        drawFinder(size - 7, 0)

        // Alignment patterns
        val centers = spec.alignmentCenters
        for (cy in centers) {
            for (cx in centers) {
                if ((cy == 6 && cx == 6) || (cy == 6 && cx == size - 7) || (cy == size - 7 && cx == 6)) continue
                for (dy in -2..2) {
                    for (dx in -2..2) {
                        val dark = maxOf(abs(dy), abs(dx)) != 1
                        setFunctionModule(cy + dy, cx + dx, dark)
                    }
                }
            }
        }

        // Timing patterns
        for (i in 8 until size - 8) {
            setFunctionModule(6, i, i % 2 == 0)
            setFunctionModule(i, 6, i % 2 == 0)
        }

        // Dark module
        setFunctionModule(size - 8, 8, true)

        // Reserve format info bits
        for (i in 0..8) {
            if (i != 6) {
                isFunction[8][i] = true
                isFunction[i][8] = true
            }
        }
        for (i in 0..7) {
            isFunction[8][size - 1 - i] = true
        }
        for (i in 0..6) {
            isFunction[size - 1 - i][8] = true
        }

        // Place data bits in zig-zag order
        val totalBits = allCodewords.size * 8
        var bitIdx = 0
        var right = size - 1
        var upward = true
        while (right >= 1) {
            if (right == 6) right-- // skip vertical timing column
            val rowRange = if (upward) (size - 1 downTo 0) else (0 until size)
            for (row in rowRange) {
                for (dx in 0..1) {
                    val col = right - dx
                    if (!isFunction[row][col]) {
                        val dark = if (bitIdx < totalBits) {
                            val byteVal = allCodewords[bitIdx ushr 3]
                            ((byteVal ushr (7 - (bitIdx and 7))) and 1) == 1
                        } else {
                            false
                        }
                        baseModules[row][col] = dark
                        bitIdx++
                    }
                }
            }
            upward = !upward
            right -= 2
        }

        // Select mask pattern 0..7 with lowest penalty
        var bestMatrix: Array<BooleanArray>? = null
        var bestPenalty = Int.MAX_VALUE
        for (mask in 0..7) {
            val candidate = Array(size) { r ->
                BooleanArray(size) { c ->
                    val bit = baseModules[r][c]
                    if (isFunction[r][c]) bit else (bit xor isMasked(mask, r, c))
                }
            }
            applyFormatBits(candidate, mask)
            val penalty = computePenalty(candidate)
            if (penalty < bestPenalty) {
                bestPenalty = penalty
                bestMatrix = candidate
            }
        }
        return bestMatrix ?: baseModules
    }

    private fun isMasked(mask: Int, row: Int, col: Int): Boolean = when (mask) {
        0 -> (row + col) % 2 == 0
        1 -> row % 2 == 0
        2 -> col % 3 == 0
        3 -> (row + col) % 3 == 0
        4 -> ((row / 2) + (col / 3)) % 2 == 0
        5 -> ((row * col) % 2 + (row * col) % 3) == 0
        6 -> (((row * col) % 2 + (row * col) % 3) % 2) == 0
        else -> (((row + col) % 2 + (row * col) % 3) % 2) == 0
    }

    private fun applyFormatBits(matrix: Array<BooleanArray>, mask: Int) {
        val size = matrix.size
        // ECC Level L = 01, combined 5-bit data = (0b01 shl 3) or mask
        val data = (0b01 shl 3) or mask
        var rem = data
        repeat(10) {
            rem = (rem shl 1) xor (((rem ushr 9) and 1) * 0x537)
        }
        val bits = ((data shl 10) or rem) xor 0x5412

        // First copy around top-left finder
        for (i in 0..5) matrix[8][i] = ((bits ushr i) and 1) == 1
        matrix[8][7] = ((bits ushr 6) and 1) == 1
        matrix[8][8] = ((bits ushr 7) and 1) == 1
        matrix[7][8] = ((bits ushr 8) and 1) == 1
        for (i in 9..14) matrix[14 - i][8] = ((bits ushr i) and 1) == 1

        // Second copy along bottom-left & top-right
        for (i in 0..7) matrix[size - 1 - i][8] = ((bits ushr i) and 1) == 1
        for (i in 8..14) matrix[8][size - 15 + i] = ((bits ushr i) and 1) == 1
        matrix[size - 8][8] = true
    }

    private fun computePenalty(matrix: Array<BooleanArray>): Int {
        val n = matrix.size
        var penalty = 0

        // N1: 5+ same-color modules in a row/col
        for (r in 0 until n) {
            var runColor = matrix[r][0]
            var runLen = 1
            for (c in 1 until n) {
                if (matrix[r][c] == runColor) {
                    runLen++
                } else {
                    if (runLen >= 5) penalty += 3 + (runLen - 5)
                    runColor = matrix[r][c]
                    runLen = 1
                }
            }
            if (runLen >= 5) penalty += 3 + (runLen - 5)
        }
        for (c in 0 until n) {
            var runColor = matrix[0][c]
            var runLen = 1
            for (r in 1 until n) {
                if (matrix[r][c] == runColor) {
                    runLen++
                } else {
                    if (runLen >= 5) penalty += 3 + (runLen - 5)
                    runColor = matrix[r][c]
                    runLen = 1
                }
            }
            if (runLen >= 5) penalty += 3 + (runLen - 5)
        }

        // N2: 2x2 blocks
        for (r in 0 until n - 1) {
            for (c in 0 until n - 1) {
                val color = matrix[r][c]
                if (color == matrix[r][c + 1] && color == matrix[r + 1][c] && color == matrix[r + 1][c + 1]) {
                    penalty += 3
                }
            }
        }

        // N4: dark module balance around 50%
        var darkCount = 0
        for (r in 0 until n) {
            for (c in 0 until n) {
                if (matrix[r][c]) darkCount++
            }
        }
        val total = n * n
        val percent = (darkCount * 100) / total
        val k = abs(percent - 50) / 5
        penalty += k * 10
        return penalty
    }

    fun toBitmap(
        text: String,
        pixelSize: Int = 512,
        quietZoneModules: Int = 3,
        darkColor: Int = AndroidColor.parseColor("#103325"),
        lightColor: Int = AndroidColor.WHITE,
    ): Bitmap {
        val matrix = encode(text)
        val modules = matrix.size
        val totalModules = modules + quietZoneModules * 2
        val bitmap = Bitmap.createBitmap(pixelSize, pixelSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(lightColor)
        val paint = Paint().apply {
            color = darkColor
            style = Paint.Style.FILL
            isAntiAlias = false
        }
        val cell = pixelSize.toFloat() / totalModules.toFloat()
        for (r in 0 until modules) {
            for (c in 0 until modules) {
                if (matrix[r][c]) {
                    val left = (c + quietZoneModules) * cell
                    val top = (r + quietZoneModules) * cell
                    canvas.drawRect(left, top, left + cell + 0.5f, top + cell + 0.5f, paint)
                }
            }
        }
        return bitmap
    }
}

@Composable
fun QrCodeCanvas(
    data: String,
    modifier: Modifier = Modifier,
    darkColor: Color = Color(0xFF103325),
    lightColor: Color = Color.White,
) {
    val matrix = remember(data) { QrCodeGenerator.encode(data) }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(lightColor)
            .padding(10.dp),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val n = matrix.size
            if (n <= 0) return@Canvas
            val cellSize = minOf(size.width, size.height) / n.toFloat()
            val offsetX = (size.width - cellSize * n) / 2f
            val offsetY = (size.height - cellSize * n) / 2f
            for (r in 0 until n) {
                for (c in 0 until n) {
                    if (matrix[r][c]) {
                        drawRect(
                            color = darkColor,
                            topLeft = Offset(offsetX + c * cellSize, offsetY + r * cellSize),
                            size = Size(cellSize + 0.6f, cellSize + 0.6f),
                        )
                    }
                }
            }
        }
    }
}
