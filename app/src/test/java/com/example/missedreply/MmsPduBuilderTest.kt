package com.example.missedreply

import com.example.missedreply.core.MmsPduBuilder
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MmsPduBuilderTest {

    @Test
    fun uintvarEncoding() {
        assertArrayEquals(byteArrayOf(0x00), MmsPduBuilder.uintvar(0))
        assertArrayEquals(byteArrayOf(0x7F), MmsPduBuilder.uintvar(127))
        assertArrayEquals(byteArrayOf(0x81.toByte(), 0x00), MmsPduBuilder.uintvar(128))
        assertArrayEquals(byteArrayOf(0x82.toByte(), 0x2C), MmsPduBuilder.uintvar(300))
    }

    @Test
    fun headersStartCorrectly() {
        val pdu = MmsPduBuilder.buildSendReq("01012345678", "안녕하세요", null, "T123")
        // X-Mms-Message-Type = m-send-req
        assertEquals(0x8C.toByte(), pdu[0])
        assertEquals(0x80.toByte(), pdu[1])
        // X-Mms-Transaction-ID
        assertEquals(0x98.toByte(), pdu[2])
        assertEquals('T'.code.toByte(), pdu[3])
        val text = String(pdu, Charsets.ISO_8859_1)
        assertTrue(text.contains("01012345678/TYPE=PLMN"))
        assertTrue(text.contains("application/smil"))
        assertTrue(text.contains("text_0.txt"))
    }

    @Test
    fun bodyContainsUtf8TextAndImage() {
        val image = ByteArray(2000) { (it % 251).toByte() }
        val pdu = MmsPduBuilder.buildSendReq("+821012345678", "안녕하세요", image, "T1")
        val body = "안녕하세요".toByteArray(Charsets.UTF_8)
        assertTrue(indexOf(pdu, body) > 0)
        assertTrue(indexOf(pdu, image) > 0)
        assertTrue(String(pdu, Charsets.ISO_8859_1).contains("image.jpg"))
    }

    private fun indexOf(haystack: ByteArray, needle: ByteArray): Int {
        outer@ for (i in 0..haystack.size - needle.size) {
            for (j in needle.indices) if (haystack[i + j] != needle[j]) continue@outer
            return i
        }
        return -1
    }
}
