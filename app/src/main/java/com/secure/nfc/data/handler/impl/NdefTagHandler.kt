package com.secure.nfc.data.handler.impl

import android.content.Intent
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.os.Build
import android.os.Parcelable
import com.secure.nfc.data.handler.api.NfcTagHandler
import com.secure.nfc.domain.model.NfcResult

// NDEF = NFC Data Exchange Format
/**
 * Concrete Strategy: handles NDEF-formatted tags.
 * NDEF (NFC Data Exchange Format) is the standard structured format;
 * most off-the-shelf NFC stickers are pre-formatted as NDEF.
 */
class NdefTagHandler : NfcTagHandler {

    /**
     * This handler claims both NDEF_DISCOVERED (tag has NDEF data that
     * matched our intent-filter) and TECH_DISCOVERED (tag tech matched
     * our tech-filter XML). Both can carry NDEF messages.
     */
    override fun canHandle(intent: Intent) =
        intent.action == NfcAdapter.ACTION_NDEF_DISCOVERED ||
                intent.action == NfcAdapter.ACTION_TECH_DISCOVERED




    /**
     * Extracts all NDEF records from the intent.
     * EXTRA_NDEF_MESSAGES is a Parcelable array of NdefMessage objects.
     * Each NdefMessage contains one or more NdefRecords.
     * Type Name Format (TNF) and Type fields in each record determine how to parse the payload.
     *
     * NDEF Record
     * │
     * ├── tnf
     * │   └── TNF_WELL_KNOWN  ✅
     * │       يعني: نوع قياسي معروف
     * │
     * ├── type
     * │   ├── RTD_TEXT  → Text
     * │   └── RTD_URI   → URI / Link
     * │
     * └── payload
     *     └── البيانات الفعلية
     */
    override fun handle(intent: Intent): List<NfcResult> {
        val rawMessages: Array<out Parcelable?> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // getParcelableArrayExtra is a method in the Android Intent class used to retrieve an [array of Parcelable objects ] from an Intent's extras.
            intent.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES, NdefMessage::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES)
        } ?: return listOf(NfcResult.Error("No NDEF messages found"))

        // Flatten: messages → records → parsed results
        return rawMessages
            .filterIsInstance<NdefMessage>()  // safe cast from Parcelable[] or NdefMessage[]
            .flatMap {
                it.records.toList()
            }   // each message has 1..N records
            .map { parseRecord(it) }           // Strategy: delegate to type-specific parsers
    }

    /**
     * Dispatches an NdefRecord to the correct sub-parser based on:
     * - TNF (Type Name Format): 3-bit field that describes how to interpret the type field
     * - Type field: byte array identifying the record type (e.g. RTD_TEXT, RTD_URI)
     */
    private fun parseRecord(record: NdefRecord): NfcResult {
        return when {
            // TNF_WELL_KNOWN + RTD_TEXT = plain text record
            record.tnf == NdefRecord.TNF_WELL_KNOWN &&
                    record.type.contentEquals(NdefRecord.RTD_TEXT) -> parseText(record)

            // TNF_WELL_KNOWN + RTD_URI = URL or URI scheme record
            record.tnf == NdefRecord.TNF_WELL_KNOWN &&
                    record.type.contentEquals(NdefRecord.RTD_URI) -> parseUri(record)

            // TNF_MIME_MEDIA = binary payload with MIME type (custom app data)
            record.tnf == NdefRecord.TNF_MIME_MEDIA ->
                NfcResult.MimeRecord(String(record.type), record.payload)

            else -> NfcResult.Error("Unknown record TNF: ${record.tnf}")
        }
    }

    /**
     * Parses a Well-Known Text (RTD_TEXT) record.
     *
     * Binary layout of the payload:
     *   Byte 0   : status byte
     *              bit 7   → encoding: 0 = UTF-8, 1 = UTF-16
     *              bits 5-0 → language code length (N)
     *   Bytes 1..N        : ISO 639-1 language code (ASCII)
     *   Bytes N+1..end    : actual text in the declared encoding
     *
     *   payload
     * │
     * ├── byte[0]        → status byte
     * ├── language bytes → مثل en أو ar
     * └── text bytes     → النص الحقيقي
     * payload = [status][e][n][H][e][l][l][o]
     *
     */
    private fun parseText(record: NdefRecord): NfcResult.TextRecord {
        val payload = record.payload

        payload[0].toInt()

        /** 0x3F --> معناها نأخذ آخر 6 bits فقط، لأن آخر 6 bits فيها طول اللغة.
         *  مثال لو اللغة "en"، طولها 2
         *  langLen = 2
         *
         *
         *  statusByte = 8 bits
         * bit 7      bit 6      bits 5..0
         * ┌──────┬──────────┬────────────────┐
         * │ enc  │ reserved │ language length│
         * └──────┴──────────┴────────────────┘
         *  1 bit    1 bit        6 bits
         *
         *  آخر 6 bits لا تعني أن langLen = 6.
         *
         * هي فقط مكان تخزين الرقم.
         *
         * 0 | 0 | 000010
         * 000010 = 2
         * langLen = 2
         *
         * */
        val langLen = payload[0].toInt() and 0x3F           // mask off top 2 bits
        /**
         * حدد هل النص مكتوب بـ UTF-8 أو UTF-16.
         * لو أعلى bit في status byte تساوي 0، الترميز يكون:
         * Charsets.UTF_8
         * ولو تساوي 1، الترميز يكون:
         * Charsets.UTF_16
         *
         * 0x80 هو رقم مكتوب بالنظام Hexadecimal.
         * 0x80 = 128
         * 1000 0000
         * */
        val encoding = if (payload[0].toInt() and 0x80 == 0) Charsets.UTF_8 else Charsets.UTF_16



        /**
         * payload  -> ByteArray القادم من NDEF record ويحتوي على:
         *             [status byte] + [language code] + [text]
         *
         * offset   -> رقم البداية داخل payload.
         *             نستخدم 1 لأن payload[0] هو status byte،
         *             واللغة تبدأ من payload[1].
         *
         * langLen  -> عدد الـ bytes الخاصة بكود اللغة.
         *             مثال: "en" طولها 2، و "en-US" طولها 5.
         *
         * Charsets -> نوع الترميز المستخدم لتحويل bytes إلى String.
         *             كود اللغة في NDEF Text Record يكون غالبًا US_ASCII.
         */
        val language = String(
            payload,             // البيانات الخام القادمة من NFC record
            1,                   // ابدأ القراءة من index 1 لأن index 0 هو status byte
            langLen,             // اقرأ عدد bytes يساوي طول كود اللغة
            Charsets.US_ASCII    // حوّل bytes اللغة إلى String باستخدام ASCII
        )



        /**
         * payload              -> ByteArray القادم من NDEF record ويحتوي على:
         *                         [status byte] + [language code] + [text]
         *
         * 1 + langLen          -> offset / بداية قراءة النص الحقيقي.
         *                         نضيف 1 لتخطي status byte،
         *                         ونضيف langLen لتخطي كود اللغة.
         *
         * payload.size - 1 - langLen
         *                      -> عدد الـ bytes الخاصة بالنص.
         *                         حجم payload كله ناقص:
         *                         1 للـ status byte
         *                         و langLen لكود اللغة.
         *
         * encoding             -> نوع ترميز النص.
         *                         يكون UTF-8 أو UTF-16 حسب status byte.
         */
        val text = String(
            payload,                         // البيانات الخام القادمة من NFC record
            1 + langLen,                     // بداية النص بعد status byte وكود اللغة
            payload.size - 1 - langLen,      // طول النص بالـ bytes
            encoding                         // الترميز المستخدم لتحويل bytes إلى String
        )

        return NfcResult.TextRecord(language, text)
    }

    /**
     * Parses a Well-Known URI record.
     * The Android SDK handles the URI prefix table (0x01 = "http://www.", etc.)
     * so we just call toUri() and convert to string.
     */
    private fun parseUri(record: NdefRecord): NfcResult.UriRecord {
        val uri = record.toUri()?.toString() ?: "Unknown URI"
        return NfcResult.UriRecord(uri)
    }
}