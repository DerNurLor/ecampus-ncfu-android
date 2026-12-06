# The first core has no reflection-based serialization or networking libraries.

# PDFBox-Android checks for this optional JPEG 2000 decoder before using it.
# The APK does not include JP2Android; preserve the library's existing fallback.
-dontwarn com.gemalto.jp2.JP2Decoder
