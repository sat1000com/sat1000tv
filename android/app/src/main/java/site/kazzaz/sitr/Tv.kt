package site.kazzaz.sitr

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLConnection
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

/** Finds televisions on the home network (DLNA/UPnP) and tells them to play an address. No Google Cast. */
class Tv(private val bind: (DatagramSocket) -> Unit = {}, private val open: (URL) -> URLConnection = { it.openConnection() }) {
    class Device(val name: String, val control: String)

    fun find(ms: Int = 4500, group: String = "239.255.255.250", port: Int = 1900): List<Device> {
        val places = LinkedHashSet<String>()
        DatagramSocket().use { s ->
            bind(s); s.soTimeout = 500
            for (st in listOf("urn:schemas-upnp-org:service:AVTransport:1", "urn:schemas-upnp-org:device:MediaRenderer:1", "ssdp:all")) {
                val m = "M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\nMAN: \"ssdp:discover\"\r\nMX: 2\r\nST: $st\r\n\r\n".toByteArray()
                repeat(2) { s.send(DatagramPacket(m, m.size, InetAddress.getByName(group), port)) }
            }
            val end = System.currentTimeMillis() + ms; val buf = ByteArray(4096)
            while (System.currentTimeMillis() < end) {
                val p = DatagramPacket(buf, buf.size)
                try { s.receive(p) } catch (e: SocketTimeoutException) { continue }
                val loc = Regex("(?im)^location:\\s*(\\S+)").find(String(p.data, 0, p.length))?.groupValues?.get(1) ?: continue
                // Only believe a device that describes itself at its own address.
                if (runCatching { URL(loc).host }.getOrNull() == p.address.hostAddress) places.add(loc)
            }
        }
        return places.mapNotNull { runCatching { describe(it) }.getOrNull() }.distinctBy { it.control }
    }

    private fun describe(loc: String): Device? {
        val c = conn(loc); val f = DocumentBuilderFactory.newInstance().apply { isExpandEntityReferences = false }
        val doc = c.inputStream.use { f.newDocumentBuilder().parse(it) }
        fun Element.sub(n: String) = getElementsByTagName(n).item(0)?.textContent?.trim()
        val list = doc.getElementsByTagName("service")
        for (i in 0 until list.length) {
            val s = list.item(i) as Element
            if (s.sub("serviceType")?.contains(":AVTransport:") == true) {
                val at = URL(URL(doc.documentElement.sub("URLBase")?.ifEmpty { null } ?: loc), s.sub("controlURL") ?: continue)
                return Device(doc.documentElement.sub("friendlyName") ?: at.host, at.toString())
            }
        }
        return null
    }

    private fun conn(u: String) = (open(URL(u)) as HttpURLConnection).apply { connectTimeout = 4000; readTimeout = 9000 }
    private fun x(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun act(d: Device, name: String, args: String) {
        val body = """<?xml version="1.0" encoding="utf-8"?><s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/"><s:Body><u:$name xmlns:u="urn:schemas-upnp-org:service:AVTransport:1"><InstanceID>0</InstanceID>$args</u:$name></s:Body></s:Envelope>""".toByteArray()
        val c = conn(d.control)
        c.requestMethod = "POST"; c.doOutput = true
        c.setRequestProperty("Content-Type", "text/xml; charset=\"utf-8\"")
        c.setRequestProperty("SOAPAction", "\"urn:schemas-upnp-org:service:AVTransport:1#$name\"")
        c.outputStream.use { it.write(body) }
        val code = c.responseCode; c.disconnect()
        if (code != 200) throw java.io.IOException("$name: HTTP $code")
    }

    fun play(d: Device, url: String, title: String) {
        val mime = when { url.contains(".m3u8") -> "application/vnd.apple.mpegurl"; url.contains(".webm") -> "video/webm"; else -> "video/mp4" }
        val meta = """<DIDL-Lite xmlns="urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:upnp="urn:schemas-upnp-org:metadata-1-0/upnp/"><item id="0" parentID="-1" restricted="1"><dc:title>${x(title)}</dc:title><upnp:class>object.item.videoItem</upnp:class><res protocolInfo="http-get:*:$mime:*">${x(url)}</res></item></DIDL-Lite>"""
        runCatching { act(d, "Stop", "") }
        act(d, "SetAVTransportURI", "<CurrentURI>${x(url)}</CurrentURI><CurrentURIMetaData>${x(meta)}</CurrentURIMetaData>")
        resume(d)
    }
    fun resume(d: Device) = act(d, "Play", "<Speed>1</Speed>")
    fun pause(d: Device) = act(d, "Pause", "")
    fun stop(d: Device) = act(d, "Stop", "")
}
