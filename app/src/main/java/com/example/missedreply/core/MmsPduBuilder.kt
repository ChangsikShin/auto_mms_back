package com.example.missedreply.core

import java.io.ByteArrayOutputStream

/**
 * 외부 라이브러리 없이 MMS 전송 요청(M-Send.req) PDU 를 만듭니다.
 * (OMA MMS 1.2 인코딩: 헤더 + application/vnd.wap.multipart.related 본문)
 *
 * 구성: [SMIL] + [이미지(선택)] + [텍스트]
 * 순수 java.io 만 사용하므로 단위 테스트가 가능합니다.
 */
object MmsPduBuilder {

    private const val SMIL_ID = "<0000>"

    fun buildSendReq(
        to: String,
        text: String,
        image: ByteArray?,
        transactionId: String = "T" + java.lang.Long.toHexString(System.currentTimeMillis())
    ): ByteArray {
        val out = ByteArrayOutputStream()

        out.write(0x8C); out.write(0x80)                       // X-Mms-Message-Type: m-send-req
        out.write(0x98); writeText(out, transactionId)         // X-Mms-Transaction-ID
        out.write(0x8D); out.write(0x92)                       // X-Mms-MMS-Version: 1.2
        out.write(0x89); out.write(0x01); out.write(0x81)      // From: insert-address-token
        out.write(0x97); writeText(out, "$to/TYPE=PLMN")       // To
        out.write(0x8A); out.write(0x80)                       // Message-Class: personal
        out.write(0x8F); out.write(0x81)                       // Priority: normal
        out.write(0x86); out.write(0x81)                       // Delivery-Report: no
        out.write(0x90); out.write(0x81)                       // Read-Report: no

        // Content-Type: multipart/related; start="<0000>"; type="application/smil"
        val ct = ByteArrayOutputStream()
        ct.write(0xB3)
        ct.write(0x8A); writeText(ct, SMIL_ID)
        ct.write(0x89); writeText(ct, "application/smil")
        val ctBytes = ct.toByteArray()
        out.write(0x84)
        writeValueLength(out, ctBytes.size)
        out.write(ctBytes)

        out.write(buildBody(text, image))
        return out.toByteArray()
    }

    private fun buildBody(text: String, image: ByteArray?): ByteArray {
        val parts = ArrayList<ByteArray>()
        parts.add(
            buildPart(
                contentTypeBytes = textBytes("application/smil"),
                location = "smil.xml",
                contentId = SMIL_ID,
                data = smil(image != null).toByteArray(Charsets.UTF_8)
            )
        )
        if (image != null) {
            parts.add(
                buildPart(
                    contentTypeBytes = byteArrayOf(0x9E.toByte()), // image/jpeg
                    location = "image.jpg",
                    contentId = "<image>",
                    data = image
                )
            )
        }
        parts.add(
            buildPart(
                // text/plain; charset=utf-8  (value-length 3, text/plain, charset, UTF-8)
                contentTypeBytes = byteArrayOf(0x03, 0x83.toByte(), 0x81.toByte(), 0xEA.toByte()),
                location = "text_0.txt",
                contentId = "<text_0>",
                data = text.toByteArray(Charsets.UTF_8)
            )
        )

        val out = ByteArrayOutputStream()
        out.write(uintvar(parts.size))
        parts.forEach { out.write(it) }
        return out.toByteArray()
    }

    private fun buildPart(
        contentTypeBytes: ByteArray,
        location: String,
        contentId: String,
        data: ByteArray
    ): ByteArray {
        val headers = ByteArrayOutputStream()
        headers.write(contentTypeBytes)
        headers.write(0x8E); writeText(headers, location)      // Content-Location
        headers.write(0xC0); headers.write(0x22)               // Content-ID (quoted-string)
        headers.write(contentId.toByteArray(Charsets.UTF_8)); headers.write(0)
        val h = headers.toByteArray()

        val out = ByteArrayOutputStream()
        out.write(uintvar(h.size))
        out.write(uintvar(data.size))
        out.write(h)
        out.write(data)
        return out.toByteArray()
    }

    private fun smil(hasImage: Boolean): String =
        if (hasImage) {
            "<smil><head><layout><root-layout width=\"320px\" height=\"480px\"/>" +
                "<region id=\"Image\" left=\"0\" top=\"0\" width=\"100%\" height=\"80%\" fit=\"meet\"/>" +
                "<region id=\"Text\" left=\"0\" top=\"80%\" width=\"100%\" height=\"20%\" fit=\"meet\"/>" +
                "</layout></head><body><par dur=\"5000ms\">" +
                "<img src=\"image.jpg\" region=\"Image\"/>" +
                "<text src=\"text_0.txt\" region=\"Text\"/>" +
                "</par></body></smil>"
        } else {
            "<smil><head><layout><root-layout width=\"320px\" height=\"480px\"/>" +
                "<region id=\"Text\" left=\"0\" top=\"0\" width=\"100%\" height=\"100%\" fit=\"meet\"/>" +
                "</layout></head><body><par dur=\"5000ms\">" +
                "<text src=\"text_0.txt\" region=\"Text\"/>" +
                "</par></body></smil>"
        }

    private fun textBytes(s: String): ByteArray = s.toByteArray(Charsets.UTF_8) + byteArrayOf(0)

    private fun writeText(out: ByteArrayOutputStream, s: String) {
        out.write(s.toByteArray(Charsets.UTF_8))
        out.write(0)
    }

    private fun writeValueLength(out: ByteArrayOutputStream, len: Int) {
        if (len <= 30) {
            out.write(len)
        } else {
            out.write(0x1F)
            out.write(uintvar(len))
        }
    }

    /** WSP uintvar: 7비트씩 끊어 상위부터 기록, 마지막 바이트만 최상위 비트 0 */
    fun uintvar(value: Int): ByteArray {
        var v = value
        val tmp = ArrayList<Int>()
        tmp.add(v and 0x7F)
        v = v ushr 7
        while (v > 0) {
            tmp.add((v and 0x7F) or 0x80)
            v = v ushr 7
        }
        tmp.reverse()
        return ByteArray(tmp.size) { tmp[it].toByte() }
    }
}
