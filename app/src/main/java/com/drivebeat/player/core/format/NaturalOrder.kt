package com.drivebeat.player.core.format

/**
 * File-explorer order: digit runs compare by value ("2 - A" before "10 - B"), letters ignore case
 * and accents. Falls back to the raw text so that different names never compare equal.
 */
val NaturalOrder: Comparator<String> = Comparator { a, b ->
    val x = searchKey(a)
    val y = searchKey(b)
    var i = 0
    var j = 0
    while (i < x.length && j < y.length) {
        if (x[i].isDigit() && y[j].isDigit()) {
            val endI = digitEnd(x, i)
            val endJ = digitEnd(y, j)
            val numI = x.substring(i, endI).trimStart('0')
            val numJ = y.substring(j, endJ).trimStart('0')
            val byValue = if (numI.length != numJ.length) numI.length - numJ.length else numI.compareTo(numJ)
            if (byValue != 0) return@Comparator byValue
            i = endI
            j = endJ
        } else {
            if (x[i] != y[j]) return@Comparator x[i] - y[j]
            i++
            j++
        }
    }
    val byLength = (x.length - i) - (y.length - j)
    if (byLength != 0) byLength else a.compareTo(b)
}

private fun digitEnd(s: String, start: Int): Int {
    var end = start
    while (end < s.length && s[end].isDigit()) end++
    return end
}
