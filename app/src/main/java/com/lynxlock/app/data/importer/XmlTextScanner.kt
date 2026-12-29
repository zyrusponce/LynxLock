package com.lynxlock.app.data.importer

import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.InputStream

internal fun interface XmlParserFactory {
    fun newPullParser(): XmlPullParser
}

internal object AndroidXmlParserFactory : XmlParserFactory {
    override fun newPullParser(): XmlPullParser =
        XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }.newPullParser()
}

/** Reads WordprocessingML / PresentationML text runs with XmlPullParser. */
internal object XmlTextScanner {

    fun readText(stream: InputStream, parserFactory: XmlParserFactory): String {
        val parser = parserFactory.newPullParser()
        parser.setInput(stream, null)
        val out = StringBuilder()
        var inTextRun = false
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.tagName()) {
                    "t" -> inTextRun = true
                    "br", "cr" -> out.append('\n')
                    "tab" -> out.append('\t')
                }
                XmlPullParser.TEXT, XmlPullParser.CDSECT -> if (inTextRun) out.append(parser.text)
                XmlPullParser.END_TAG -> when (parser.tagName()) {
                    "t" -> inTextRun = false
                    "p" -> out.append('\n')
                }
            }
            event = parser.next()
        }
        return out.toString()
    }

    private fun XmlPullParser.tagName(): String = (name ?: "").substringAfter(':')
}
