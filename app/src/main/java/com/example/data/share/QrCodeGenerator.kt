package com.example.data.share

/**
 * Pure-Kotlin ISO/IEC 18004 QR Code encoder (Byte mode, Error Correction Level M, Versions 1..10).
 * Produces an exact, camera-scannable boolean matrix (true = dark module) with zero external dependencies.
 */
object QrCodeGenerator {

    data class QrMatrix(
        val size: Int,
        val modules: BooleanArray
    ) {
        operator fun get(x: Int, y: Int): Boolean = modules[y * size + x]
    }

    // Error Correction Level M specifications for Versions 1..10
    // (totalCodewords, ecCodewordsPerBlock, group1Blocks, group1DataCodewords, group2Blocks, group2DataCodewords)
    private data class VersionSpec(
        val version: Int,
        val totalCodewords: Int,
        val ecPerBlock: Int,
        val g1Blocks: Int,
        val g1DataCw: Int,
        val g2Blocks: Int,
        val g2DataCw: Int
    ) {
        val totalDataCodewords: Int get() = g1Blocks * g1DataCw + g2Blocks * g2DataCw
    }

    private val VERSION_SPECS_M = listOf(
        VersionSpec(1, 26, 10, 1, 16, 0, 0),
        VersionSpec(2, 44, 16, 1, 28, 0, 0),
        VersionSpec(3, 70, 26, 1, 44, 0, 0),
        VersionSpec(4, 100, 18, 2, 32, 0, 0),
        VersionSpec(5, 134, 24, 2, 43, 0, 0),
        VersionSpec(6, 172, 16, 4, 27, 0, 0),
        VersionSpec(7, 196, 18, 4, 31, 0, 0),
        VersionSpec(8, 242, 22, 2, 38, 2, 39),
        VersionSpec(9, 292, 22, 3, 36, 2, 37),
        VersionSpec(10, 346, 26, 4, 43, 1, 44)
    )

    private val ALIGNMENT_POSITIONS = mapOf(
        1 to intArrayOf(),
        2 to intArrayOf(6, 18),
        3 to intArrayOf(6, 22),
        4 to intArrayOf(6, 26),
        5 to intArrayOf(6, 30),
        6 to intArrayOf(6, 34),
        7 to intArrayOf(6, 22, 38),
        8 to intArrayOf(6, 24, 42),
        9 to intArrayOf(6, 26, 46),
        10 to intArrayOf(6, 28, 50)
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

    fun encode(text: String): QrMatrix? {
        val payload = text.toByteArray(Charsets.UTF_8)
        if (payload.isEmpty()) return null

        val spec = VERSION_SPECS_M.firstOrNull { vs ->
            val charCountBits = if (vs.version <= 9) 8 else 16
            val neededBits = 4 + charCountBits + payload.size * 8
            neededBits <= vs.totalDataCodewords * 8
        } ?: return null

        val dataCodewords = buildDataCodewords(payload, spec)
        val finalCodewords = interleaveAndAddEc(dataCodewords, spec)

        val size = 17 + 4 * spec.version
        val isFunction = BooleanArray(size * size)
        val baseModules = BooleanArray(size * size)

        placeFunctionPatterns(spec.version, size, baseModules, isFunction)
        placeCodewords(finalCodewords, size, baseModules, isFunction)

        var bestMask = 0
        var lowestPenalty = Int.MAX_VALUE
        var bestModules = baseModules

        for (mask in 0 until 8) {
            val candidate = baseModules.copyOf()
            applyMask(mask, size, candidate, isFunction)
            placeFormatInfo(mask, size, candidate)
            if (spec.version >= 7) {
                placeVersionInfo(spec.version, size, candidate)
            }
            val penalty = calculatePenalty(size, candidate)
            if (penalty < lowestPenalty) {
                lowestPenalty = penalty
                bestMask = mask
                bestModules = candidate
            }
        }
        // Keep bestMask referenced cleanly
        if (bestMask < 0) return null

        return QrMatrix(size = size, modules = bestModules)
    }

    private fun buildDataCodewords(payload: ByteArray, spec: VersionSpec): IntArray {
        val bitBuffer = ArrayList<Int>(spec.totalDataCodewords * 8)

        fun appendBits(value: Int, length: Int) {
            for (i in (length - 1) downTo 0) {
                bitBuffer.add((value ushr i) and 1)
            }
        }

        // Byte mode indicator = 0100
        appendBits(0b0100, 4)
        val countBits = if (spec.version <= 9) 8 else 16
        appendBits(payload.size, countBits)
        for (b in payload) {
            appendBits(b.toInt() and 0xFF, 8)
        }

        val capacityBits = spec.totalDataCodewords * 8
        val terminatorLen = minOf(4, capacityBits - bitBuffer.size)
        appendBits(0, terminatorLen)

        while (bitBuffer.size % 8 != 0) {
            bitBuffer.add(0)
        }

        val result = IntArray(spec.totalDataCodewords)
        val byteCount = bitBuffer.size / 8
        for (i in 0 until byteCount) {
            var byteVal = 0
            for (b in 0 until 8) {
                byteVal = (byteVal shl 1) or bitBuffer[i * 8 + b]
            }
            result[i] = byteVal
        }

        var padIdx = 0
        val padBytes = intArrayOf(0xEC, 0x11)
        for (i in byteCount until spec.totalDataCodewords) {
            result[i] = padBytes[padIdx % 2]
            padIdx++
        }
        return result
    }

    private fun interleaveAndAddEc(data: IntArray, spec: VersionSpec): IntArray {
        val dataBlocks = ArrayList<IntArray>()
        val ecBlocks = ArrayList<IntArray>()
        val genPoly = rsGeneratorPoly(spec.ecPerBlock)

        var offset = 0
        repeat(spec.g1Blocks) {
            val block = data.copyOfRange(offset, offset + spec.g1DataCw)
            offset += spec.g1DataCw
            dataBlocks.add(block)
            ecBlocks.add(rsComputeRemainder(block, genPoly, spec.ecPerBlock))
        }
        repeat(spec.g2Blocks) {
            val block = data.copyOfRange(offset, offset + spec.g2DataCw)
            offset += spec.g2DataCw
            dataBlocks.add(block)
            ecBlocks.add(rsComputeRemainder(block, genPoly, spec.ecPerBlock))
        }

        val out = IntArray(spec.totalCodewords)
        var outIdx = 0
        val maxDataLen = maxOf(spec.g1DataCw, spec.g2DataCw)
        for (col in 0 until maxDataLen) {
            for (b in dataBlocks.indices) {
                if (col < dataBlocks[b].size) {
                    out[outIdx++] = dataBlocks[b][col]
                }
            }
        }
        for (col in 0 until spec.ecPerBlock) {
            for (b in ecBlocks.indices) {
                out[outIdx++] = ecBlocks[b][col]
            }
        }
        return out
    }

    private fun rsGeneratorPoly(degree: Int): IntArray {
        var poly = intArrayOf(1)
        for (i in 0 until degree) {
            val next = IntArray(poly.size + 1)
            val factor = GF_EXP[i]
            for (j in poly.indices) {
                next[j] = next[j] xor poly[j]
                next[j + 1] = next[j + 1] xor gfMul(poly[j], factor)
            }
            poly = next
        }
        return poly
    }

    private fun rsComputeRemainder(data: IntArray, genPoly: IntArray, ecLen: Int): IntArray {
        val rem = IntArray(ecLen)
        for (b in data) {
            val factor = b xor rem[0]
            for (i in 0 until ecLen - 1) {
                rem[i] = rem[i + 1]
            }
            rem[ecLen - 1] = 0
            for (i in 0 until ecLen) {
                rem[i] = rem[i] xor gfMul(genPoly[i + 1], factor)
            }
        }
        return rem
    }

    private fun gfMul(a: Int, b: Int): Int {
        if (a == 0 || b == 0) return 0
        return GF_EXP[GF_LOG[a] + GF_LOG[b]]
    }

    private fun placeFunctionPatterns(
        version: Int,
        size: Int,
        modules: BooleanArray,
        isFunction: BooleanArray
    ) {
        fun setFunc(x: Int, y: Int, dark: Boolean) {
            val idx = y * size + x
            modules[idx] = dark
            isFunction[idx] = true
        }

        // Finder patterns + separators (top-left, top-right, bottom-left)
        fun drawFinder(cx: Int, cy: Int) {
            for (dy in -4..4) {
                for (dx in -4..4) {
                    val x = cx + dx
                    val y = cy + dy
                    if (x !in 0 until size || y !in 0 until size) continue
                    val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                    val dark = dist != 2 && dist != 4
                    setFunc(x, y, dark)
                }
            }
        }

        drawFinder(3, 3)
        drawFinder(size - 4, 3)
        drawFinder(3, size - 4)

        // Timing patterns
        for (i in 8 until size - 8) {
            val dark = (i % 2 == 0)
            if (!isFunction[6 * size + i]) setFunc(i, 6, dark)
            if (!isFunction[i * size + 6]) setFunc(6, i, dark)
        }

        // Alignment patterns
        val pos = ALIGNMENT_POSITIONS[version] ?: intArrayOf()
        for (ay in pos) {
            for (ax in pos) {
                // Skip corners overlapping finder patterns
                if ((ax <= 8 && ay <= 8) ||
                    (ax >= size - 9 && ay <= 8) ||
                    (ax <= 8 && ay >= size - 9)
                ) {
                    continue
                }
                for (dy in -2..2) {
                    for (dx in -2..2) {
                        val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                        setFunc(ax + dx, ay + dy, dist != 1)
                    }
                }
            }
        }

        // Dark module (4 * version + 9, 8)
        setFunc(8, 4 * version + 9, true)

        // Reserve Format Info strips (will be written after masking)
        for (i in 0..8) {
            if (i != 6) {
                setFunc(8, i, false)
                setFunc(i, 8, false)
            }
        }
        for (i in 0..7) {
            setFunc(size - 1 - i, 8, false)
            setFunc(8, size - 1 - i, false)
        }
        setFunc(8, 4 * version + 9, true)

        // Reserve Version Info blocks for Version >= 7
        if (version >= 7) {
            for (i in 0 until 6) {
                for (j in 0 until 3) {
                    setFunc(size - 11 + j, i, false)
                    setFunc(i, size - 11 + j, false)
                }
            }
        }
    }

    private fun placeCodewords(
        codewords: IntArray,
        size: Int,
        modules: BooleanArray,
        isFunction: BooleanArray
    ) {
        var bitIdx = 0
        val totalBits = codewords.size * 8
        var up = true
        var right = size - 1
        while (right >= 1) {
            if (right == 6) right--
            for (step in 0 until size) {
                val y = if (up) size - 1 - step else step
                for (dx in 0..1) {
                    val x = right - dx
                    val idx = y * size + x
                    if (!isFunction[idx]) {
                        val dark = if (bitIdx < totalBits) {
                            val cw = codewords[bitIdx ushr 3]
                            ((cw ushr (7 - (bitIdx and 7))) and 1) != 0
                        } else {
                            false
                        }
                        modules[idx] = dark
                        bitIdx++
                    }
                }
            }
            right -= 2
            up = !up
        }
    }

    private fun applyMask(
        mask: Int,
        size: Int,
        modules: BooleanArray,
        isFunction: BooleanArray
    ) {
        for (y in 0 until size) {
            for (x in 0 until size) {
                val idx = y * size + x
                if (isFunction[idx]) continue
                val invert = when (mask) {
                    0 -> (x + y) % 2 == 0
                    1 -> y % 2 == 0
                    2 -> x % 3 == 0
                    3 -> (x + y) % 3 == 0
                    4 -> ((y / 2) + (x / 3)) % 2 == 0
                    5 -> ((x * y) % 2 + (x * y) % 3) == 0
                    6 -> (((x * y) % 2 + (x * y) % 3) % 2) == 0
                    else -> (((x + y) % 2 + (x * y) % 3) % 2) == 0
                }
                if (invert) {
                    modules[idx] = !modules[idx]
                }
            }
        }
    }

    private fun placeFormatInfo(mask: Int, size: Int, modules: BooleanArray) {
        // Error Correction Level M indicator = 00
        val data = (0b00 shl 3) or mask
        var rem = data
        repeat(10) {
            rem = (rem shl 1) xor (((rem ushr 9) and 1) * 0x537)
        }
        val bits = ((data shl 10) or rem) xor 0x5412

        fun bit(k: Int): Boolean = ((bits ushr k) and 1) != 0

        // Copy 1: top-left around finder (MSB b14 at (0,8) to LSB b0 at (8,0))
        for (x in 0..5) modules[8 * size + x] = bit(14 - x)
        modules[8 * size + 7] = bit(8)
        modules[8 * size + 8] = bit(7)
        modules[7 * size + 8] = bit(6)
        for (y in 0..5) modules[y * size + 8] = bit(y)

        // Copy 2: bottom-left vertical (b14..b8) and top-right horizontal (b7..b0)
        for (i in 0..6) {
            modules[(size - 1 - i) * size + 8] = bit(14 - i)
        }
        for (i in 0..7) {
            modules[8 * size + (size - 8 + i)] = bit(7 - i)
        }
    }

    private fun placeVersionInfo(version: Int, size: Int, modules: BooleanArray) {
        var rem = version
        repeat(12) {
            rem = (rem shl 1) xor (((rem ushr 11) and 1) * 0x1F25)
        }
        val bits = (version shl 12) or rem
        for (i in 0 until 18) {
            val dark = ((bits ushr i) and 1) != 0
            val a = size - 11 + (i % 3)
            val b = i / 3
            modules[b * size + a] = dark
            modules[a * size + b] = dark
        }
    }

    private fun calculatePenalty(size: Int, modules: BooleanArray): Int {
        var penalty = 0

        // Rule 1: 5+ consecutive same-color modules in row/col
        for (y in 0 until size) {
            var runColor = modules[y * size]
            var runLen = 1
            for (x in 1 until size) {
                val c = modules[y * size + x]
                if (c == runColor) {
                    runLen++
                    if (runLen == 5) penalty += 3 else if (runLen > 5) penalty += 1
                } else {
                    runColor = c
                    runLen = 1
                }
            }
        }
        for (x in 0 until size) {
            var runColor = modules[x]
            var runLen = 1
            for (y in 1 until size) {
                val c = modules[y * size + x]
                if (c == runColor) {
                    runLen++
                    if (runLen == 5) penalty += 3 else if (runLen > 5) penalty += 1
                } else {
                    runColor = c
                    runLen = 1
                }
            }
        }

        // Rule 2: 2x2 same-color blocks
        for (y in 0 until size - 1) {
            for (x in 0 until size - 1) {
                val c = modules[y * size + x]
                if (c == modules[y * size + x + 1] &&
                    c == modules[(y + 1) * size + x] &&
                    c == modules[(y + 1) * size + x + 1]
                ) {
                    penalty += 3
                }
            }
        }

        // Rule 3: Finder-like 1:1:3:1:1 patterns
        fun countPatternRow(row: BooleanArray): Int {
            var count = 0
            for (i in 0..size - 11) {
                val p1 = row[i] && !row[i + 1] && row[i + 2] && row[i + 3] && row[i + 4] && !row[i + 5] && row[i + 6] &&
                    !row[i + 7] && !row[i + 8] && !row[i + 9] && !row[i + 10]
                val p2 = !row[i] && !row[i + 1] && !row[i + 2] && !row[i + 3] && row[i + 4] && !row[i + 5] && row[i + 6] &&
                    row[i + 7] && row[i + 8] && !row[i + 9] && row[i + 10]
                if (p1 || p2) count += 40
            }
            return count
        }

        val line = BooleanArray(size)
        for (y in 0 until size) {
            for (x in 0 until size) line[x] = modules[y * size + x]
            penalty += countPatternRow(line)
        }
        for (x in 0 until size) {
            for (y in 0 until size) line[y] = modules[y * size + x]
            penalty += countPatternRow(line)
        }

        // Rule 4: Dark ratio deviation from 50%
        val darkCount = modules.count { it }
        val total = size * size
        val k = kotlin.math.abs(darkCount * 20 - total * 10) / total
        penalty += k * 10

        return penalty
    }
}
