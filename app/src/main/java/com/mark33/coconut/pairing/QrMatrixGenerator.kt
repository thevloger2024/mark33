package com.mark33.coconut.pairing

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

data class QrMatrix(
    val size: Int,
    val bits: BooleanArray
) {
    fun isDark(x: Int, y: Int): Boolean = bits[y * size + x]

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is QrMatrix) return false
        return size == other.size && bits.contentEquals(other.bits)
    }

    override fun hashCode(): Int {
        return 31 * size + bits.contentHashCode()
    }
}

object QrMatrixGenerator {
    fun encode(payload: String, margin: Int = 1): QrMatrix {
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to margin,
            EncodeHintType.CHARACTER_SET to "UTF-8"
        )
        val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 0, 0, hints)
        val size = matrix.width
        val bits = BooleanArray(size * size)
        for (y in 0 until size) {
            for (x in 0 until size) {
                bits[y * size + x] = matrix.get(x, y)
            }
        }
        return QrMatrix(size = size, bits = bits)
    }
}
