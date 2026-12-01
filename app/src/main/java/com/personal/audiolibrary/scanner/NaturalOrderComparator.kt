package com.personal.audiolibrary.scanner

/**
 * Compares strings naturally so "Chapter 2" comes before "Chapter 10".
 */
object NaturalOrderComparator : Comparator<String> {
    private val CHUNK_REGEX = Regex("(\\d+|\\D+)")

    override fun compare(a: String, b: String): Int {
        val chunksA = CHUNK_REGEX.findAll(a.lowercase()).map { it.value }.toList()
        val chunksB = CHUNK_REGEX.findAll(b.lowercase()).map { it.value }.toList()

        val limit = minOf(chunksA.size, chunksB.size)
        for (i in 0 until limit) {
            val partA = chunksA[i]
            val partB = chunksB[i]
            val numA = partA.toBigIntegerOrNull()
            val numB = partB.toBigIntegerOrNull()
            val cmp = if (numA != null && numB != null) {
                numA.compareTo(numB)
            } else {
                partA.compareTo(partB)
            }
            if (cmp != 0) return cmp
        }
        return chunksA.size.compareTo(chunksB.size)
    }
}
