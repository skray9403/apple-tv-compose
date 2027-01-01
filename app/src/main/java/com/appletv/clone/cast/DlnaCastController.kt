package com.appletv.clone.cast

import android.content.Context
import android.net.wifi.WifiManager
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.URL
import java.util.regex.Pattern

@Immutable
data class DlnaDevice(
    val id: String,
    val friendlyName: String,
    val manufacturer: String,
    val modelName: String,
    val locationUrl: String,
    val avTransportControlUrl: String,
    val renderingControlUrl: String?
)

@Immutable
data class CastSessionState(
    val device: DlnaDevice,
    val mediaTitle: String,
    val mediaSubtitle: String? = null,
    val isPlaying: Boolean = true,
    val positionSec: Long = 0L,
    val durationSec: Long = 0L,
    val volumePercent: Int = 50,
    val transportState: String = "PLAYING",
    val statusMessage: String? = null
)

data class CastPositionInfo(
    val positionSec: Long,
    val durationSec: Long
)

/**
 * Zero-dependency pure-Kotlin DLNA/UPnP MediaRenderer discovery & SOAP AVTransport/RenderingControl client.
 */
object DlnaCastController {

    private const val SSDP_ADDR = "239.255.255.250"
    private const val SSDP_PORT = 1900
    private const val AV_TRANSPORT_NS = "urn:schemas-upnp-org:service:AVTransport:1"
    private const val RENDERING_CONTROL_NS = "urn:schemas-upnp-org:service:RenderingControl:1"

    suspend fun discoverDevices(context: Context, timeoutMs: Long = 2600L): List<DlnaDevice> = withContext(Dispatchers.IO) {
        val wifiMgr = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val multicastLock = runCatching {
            wifiMgr?.createMulticastLock("appletv_dlna_ssdp")?.apply {
                setReferenceCounted(true)
                acquire()
            }
        }.getOrNull()

        val locations = linkedSetOf<String>()
        var socket: DatagramSocket? = null
        try {
            socket = DatagramSocket().apply {
                reuseAddress = true
                soTimeout = 500
            }
            val group = InetAddress.getByName(SSDP_ADDR)
            val targets = listOf(
                "urn:schemas-upnp-org:service:AVTransport:1",
                "urn:schemas-upnp-org:device:MediaRenderer:1"
            )
            targets.forEach { st ->
                val msg = buildString {
                    append("M-SEARCH * HTTP/1.1\r\n")
                    append("HOST: $SSDP_ADDR:$SSDP_PORT\r\n")
                    append("MAN: \"ssdp:discover\"\r\n")
                    append("MX: 2\r\n")
                    append("ST: $st\r\n\r\n")
                }.toByteArray(Charsets.UTF_8)
                socket.send(DatagramPacket(msg, msg.size, group, SSDP_PORT))
            }

            val deadline = System.currentTimeMillis() + timeoutMs
            val buf = ByteArray(4096)
            while (System.currentTimeMillis() < deadline) {
                try {
                    val pkt = DatagramPacket(buf, buf.size)
                    socket.receive(pkt)
                    val response = String(pkt.data, 0, pkt.length, Charsets.UTF_8)
                    val loc = extractHttpHeader(response, "LOCATION")
                    if (!loc.isNullOrBlank()) {
                        locations.add(loc.trim())
                    }
                } catch (_: SocketTimeoutException) {
                    // Continue until deadline
                }
            }
        } catch (_: Throwable) {
            // Network unavailable or multicast restricted
        } finally {
            runCatching { socket?.close() }
            runCatching { if (multicastLock?.isHeld == true) multicastLock.release() }
        }

        val devices = mutableListOf<DlnaDevice>()
        for (loc in locations) {
            parseDeviceDescription(loc)?.let { dev ->
                if (devices.none { it.avTransportControlUrl == dev.avTransportControlUrl }) {
                    devices.add(dev)
                }
            }
        }
        devices.sortedBy { it.friendlyName.lowercase() }
    }

    private fun extractHttpHeader(raw: String, name: String): String? {
        return raw.lineSequence()
            .firstOrNull { it.startsWith("$name:", ignoreCase = true) }
            ?.substringAfter(":")
            ?.trim()
    }

    private fun parseDeviceDescription(locationUrl: String): DlnaDevice? = runCatching {
        val conn = (URL(locationUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 3000
            readTimeout = 4000
        }
        val xml = try {
            if (conn.responseCode !in 200..299) return null
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }

        val friendlyName = extractXmlTag(xml, "friendlyName").orEmpty().ifBlank { "Smart TV" }
        val manufacturer = extractXmlTag(xml, "manufacturer").orEmpty()
        val modelName = extractXmlTag(xml, "modelName").orEmpty()
        val udn = extractXmlTag(xml, "UDN").orEmpty().ifBlank { locationUrl }

        val serviceBlocks = extractServiceBlocks(xml)
        val base = URL(locationUrl)
        var avControl: String? = null
        var rcControl: String? = null
        for (block in serviceBlocks) {
            val sType = extractXmlTag(block, "serviceType").orEmpty()
            val cUrl = extractXmlTag(block, "controlURL").orEmpty()
            if (cUrl.isBlank()) continue
            val resolved = runCatching { URL(base, cUrl).toString() }.getOrNull() ?: continue
            if (sType.contains("AVTransport", ignoreCase = true) && avControl == null) {
                avControl = resolved
            } else if (sType.contains("RenderingControl", ignoreCase = true) && rcControl == null) {
                rcControl = resolved
            }
        }

        if (avControl.isNullOrBlank()) return null
        DlnaDevice(
            id = udn,
            friendlyName = friendlyName,
            manufacturer = manufacturer,
            modelName = modelName,
            locationUrl = locationUrl,
            avTransportControlUrl = avControl,
            renderingControlUrl = rcControl
        )
    }.getOrNull()

    private fun extractXmlTag(xml: String, tag: String): String? {
        val p = Pattern.compile("<(?:[a-zA-Z0-9_-]+:)?$tag[^>]*>([^<]*)</(?:[a-zA-Z0-9_-]+:)?$tag>", Pattern.CASE_INSENSITIVE or Pattern.DOTALL)
        val m = p.matcher(xml)
        return if (m.find()) m.group(1)?.trim() else null
    }

    private fun extractServiceBlocks(xml: String): List<String> {
        val p = Pattern.compile("<(?:[a-zA-Z0-9_-]+:)?service>(.*?)</(?:[a-zA-Z0-9_-]+:)?service>", Pattern.CASE_INSENSITIVE or Pattern.DOTALL)
        val m = p.matcher(xml)
        val out = mutableListOf<String>()
        while (m.find()) {
            m.group(1)?.let { out.add(it) }
        }
        return out
    }

    suspend fun castMedia(
        context: Context,
        device: DlnaDevice,
        source: CastMediaSource,
        startPositionSec: Long = 0L
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val lanStreamUrl = LocalMediaHttpServer.startAndRegister(context, source)
                ?: throw IllegalStateException("Connect to the same Wi-Fi network as your TV to cast")

            val didl = buildDidlLite(
                title = source.title,
                streamUrl = lanStreamUrl,
                mimeType = source.mimeType
            )
            val setUriBody = """
                <u:SetAVTransportURI xmlns:u="$AV_TRANSPORT_NS">
                    <InstanceID>0</InstanceID>
                    <CurrentURI>${xmlEscape(lanStreamUrl)}</CurrentURI>
                    <CurrentURIMetaData>${xmlEscape(didl)}</CurrentURIMetaData>
                </u:SetAVTransportURI>
            """.trimIndent()
            sendSoap(device.avTransportControlUrl, AV_TRANSPORT_NS, "SetAVTransportURI", setUriBody)

            val playBody = """
                <u:Play xmlns:u="$AV_TRANSPORT_NS">
                    <InstanceID>0</InstanceID>
                    <Speed>1</Speed>
                </u:Play>
            """.trimIndent()
            sendSoap(device.avTransportControlUrl, AV_TRANSPORT_NS, "Play", playBody)

            if (startPositionSec > 5L) {
                runCatching { seekInternal(device, startPositionSec) }
            }
            lanStreamUrl
        }
    }

    suspend fun play(device: DlnaDevice): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val body = """<u:Play xmlns:u="$AV_TRANSPORT_NS"><InstanceID>0</InstanceID><Speed>1</Speed></u:Play>"""
            sendSoap(device.avTransportControlUrl, AV_TRANSPORT_NS, "Play", body)
            Unit
        }
    }

    suspend fun pause(device: DlnaDevice): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val body = """<u:Pause xmlns:u="$AV_TRANSPORT_NS"><InstanceID>0</InstanceID></u:Pause>"""
            sendSoap(device.avTransportControlUrl, AV_TRANSPORT_NS, "Pause", body)
            Unit
        }
    }

    suspend fun stop(device: DlnaDevice): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val body = """<u:Stop xmlns:u="$AV_TRANSPORT_NS"><InstanceID>0</InstanceID></u:Stop>"""
            sendSoap(device.avTransportControlUrl, AV_TRANSPORT_NS, "Stop", body)
            Unit
        }
    }

    suspend fun seek(device: DlnaDevice, positionSec: Long): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            seekInternal(device, positionSec)
            Unit
        }
    }

    private fun seekInternal(device: DlnaDevice, positionSec: Long) {
        val target = formatDlnaTime(positionSec.coerceAtLeast(0L))
        val body = """
            <u:Seek xmlns:u="$AV_TRANSPORT_NS">
                <InstanceID>0</InstanceID>
                <Unit>REL_TIME</Unit>
                <Target>$target</Target>
            </u:Seek>
        """.trimIndent()
        sendSoap(device.avTransportControlUrl, AV_TRANSPORT_NS, "Seek", body)
    }

    suspend fun getPositionInfo(device: DlnaDevice): CastPositionInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val body = """<u:GetPositionInfo xmlns:u="$AV_TRANSPORT_NS"><InstanceID>0</InstanceID></u:GetPositionInfo>"""
            val resp = sendSoap(device.avTransportControlUrl, AV_TRANSPORT_NS, "GetPositionInfo", body)
            val rel = extractXmlTag(resp, "RelTime").orEmpty()
            val dur = extractXmlTag(resp, "TrackDuration").orEmpty()
            CastPositionInfo(
                positionSec = parseDlnaTime(rel),
                durationSec = parseDlnaTime(dur)
            )
        }.getOrNull()
    }

    suspend fun getTransportState(device: DlnaDevice): String? = withContext(Dispatchers.IO) {
        runCatching {
            val body = """<u:GetTransportInfo xmlns:u="$AV_TRANSPORT_NS"><InstanceID>0</InstanceID></u:GetTransportInfo>"""
            val resp = sendSoap(device.avTransportControlUrl, AV_TRANSPORT_NS, "GetTransportInfo", body)
            extractXmlTag(resp, "CurrentTransportState")
        }.getOrNull()
    }

    suspend fun getVolume(device: DlnaDevice): Int? = withContext(Dispatchers.IO) {
        val rcUrl = device.renderingControlUrl ?: return@withContext null
        runCatching {
            val body = """<u:GetVolume xmlns:u="$RENDERING_CONTROL_NS"><InstanceID>0</InstanceID><Channel>Master</Channel></u:GetVolume>"""
            val resp = sendSoap(rcUrl, RENDERING_CONTROL_NS, "GetVolume", body)
            extractXmlTag(resp, "CurrentVolume")?.toIntOrNull()?.coerceIn(0, 100)
        }.getOrNull()
    }

    suspend fun setVolume(device: DlnaDevice, percent: Int): Result<Unit> = withContext(Dispatchers.IO) {
        val rcUrl = device.renderingControlUrl ?: return@withContext Result.failure(IllegalStateException("Volume not supported"))
        runCatching {
            val clamped = percent.coerceIn(0, 100)
            val body = """
                <u:SetVolume xmlns:u="$RENDERING_CONTROL_NS">
                    <InstanceID>0</InstanceID>
                    <Channel>Master</Channel>
                    <DesiredVolume>$clamped</DesiredVolume>
                </u:SetVolume>
            """.trimIndent()
            sendSoap(rcUrl, RENDERING_CONTROL_NS, "SetVolume", body)
            Unit
        }
    }

    private fun sendSoap(controlUrl: String, serviceType: String, action: String, innerXml: String): String {
        val envelope = """<?xml version="1.0" encoding="utf-8"?>
<s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
  <s:Body>
    $innerXml
  </s:Body>
</s:Envelope>"""
        val conn = (URL(controlUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 5000
            readTimeout = 8000
            doOutput = true
            setRequestProperty("Content-Type", "text/xml; charset=\"utf-8\"")
            setRequestProperty("SOAPACTION", "\"$serviceType#$action\"")
        }
        return try {
            conn.outputStream.use { it.write(envelope.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("TV returned HTTP $code for $action")
            }
            text
        } finally {
            conn.disconnect()
        }
    }

    private fun buildDidlLite(title: String, streamUrl: String, mimeType: String): String {
        val safeTitle = xmlEscape(title.ifBlank { "Apple TV" })
        val safeUrl = xmlEscape(streamUrl)
        return """<DIDL-Lite xmlns="urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:upnp="urn:schemas-upnp-org:metadata-1-0/upnp/">
<item id="1" parentID="0" restricted="1">
<dc:title>$safeTitle</dc:title>
<upnp:class>object.item.videoItem.movie</upnp:class>
<res protocolInfo="http-get:*:$mimeType:DLNA.ORG_OP=01;DLNA.ORG_FLAGS=01700000000000000000000000000000">$safeUrl</res>
</item>
</DIDL-Lite>"""
    }

    private fun xmlEscape(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    fun formatDlnaTime(totalSec: Long): String {
        val clamped = totalSec.coerceAtLeast(0L)
        val h = clamped / 3600
        val m = (clamped % 3600) / 60
        val s = clamped % 60
        return String.format("%02d:%02d:%02d", h, m, s)
    }

    fun parseDlnaTime(raw: String): Long {
        val cleaned = raw.trim().substringBefore(".")
        val parts = cleaned.split(":")
        if (parts.size != 3) return 0L
        val h = parts[0].toLongOrNull() ?: 0L
        val m = parts[1].toLongOrNull() ?: 0L
        val s = parts[2].toLongOrNull() ?: 0L
        return (h * 3600L) + (m * 60L) + s
    }
}
