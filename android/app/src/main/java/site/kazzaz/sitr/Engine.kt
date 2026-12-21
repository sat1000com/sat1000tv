package site.kazzaz.sitr

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.WebExtension
import java.io.File

/** One Gecko runtime per process, plus the bridge to the built-in Shield extension. */
object Engine {
    private const val EXT_ID = "shield@sitr.kazzaz.site"
    private var rt: GeckoRuntime? = null
    private var port: WebExtension.Port? = null
    var counts = JSONObject()
    var ready = false; private set
    var onReady: (() -> Unit)? = null
    private var videos = JSONObject()
    fun videosOn(h: String): List<String> = videos.optJSONArray(h)?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList()
    var lists = 0L; private set
    var onPopup: ((String) -> Unit)? = null
    var onLists: ((Boolean) -> Unit)? = null
    var onCounts: (() -> Unit)? = null

    fun runtime(c: Context, p: Prefs): GeckoRuntime = rt ?: create(c.applicationContext, p).also { rt = it }

    private fun yaml(p: Prefs): String {
        val m = linkedMapOf<String, Any>(
            // Nothing of ours phones home, and no Google service is consulted.
            "toolkit.telemetry.enabled" to false,
            "datareporting.healthreport.uploadEnabled" to false,
            "datareporting.policy.dataSubmissionEnabled" to false,
            "network.captive-portal-service.enabled" to false,
            "network.connectivity-service.enabled" to false,
            "browser.safebrowsing.malware.enabled" to false,
            "browser.safebrowsing.phishing.enabled" to false,
            "browser.safebrowsing.downloads.remote.enabled" to false,
            // No guesses sent ahead of a tap.
            "network.prefetch-next" to false,
            "network.dns.disablePrefetch" to true,
            "network.predictor.enabled" to false,
            "network.http.speculative-parallel-limit" to 0,
            "browser.send_pings" to false,
            // Give up on a dead server after 15 seconds instead of 90.
            "network.http.connection-timeout" to 15,
            "beacon.enabled" to false,
            // Less to identify the phone by.
            "privacy.globalprivacycontrol.enabled" to true,
            "privacy.fingerprintingProtection" to true,
            "network.http.referer.XOriginTrimmingPolicy" to 2,
            "dom.security.https_first" to true,
            "media.peerconnection.ice.default_address_only" to true,
            "media.peerconnection.ice.proxy_only_if_behind_proxy" to true,
            // Passkeys on Android go through Google Play Services, which this app does not contain.
            "security.webauth.webauthn" to false,
            // Encrypted DNS through Quad9 (Switzerland).
            "network.trr.mode" to 2,
            "network.trr.uri" to "https://dns.quad9.net/dns-query",
            "network.trr.custom_uri" to "https://dns.quad9.net/dns-query")
        val px = p.proxy.split(":")
        if (px.size == 3) {
            m["network.proxy.type"] = 1
            m["network.proxy.failover_direct"] = false
            m["network.proxy.allow_bypass"] = false
            if (px[0] == "socks") {
                m["network.proxy.socks"] = px[1]; m["network.proxy.socks_port"] = px[2].toInt()
                m["network.proxy.socks_version"] = 5
                m["network.proxy.socks_remote_dns"] = true
                m["network.proxy.socks5_remote_dns"] = true
                m["network.trr.mode"] = 5
            } else {
                m["network.proxy.http"] = px[1]; m["network.proxy.http_port"] = px[2].toInt()
                m["network.proxy.ssl"] = px[1]; m["network.proxy.ssl_port"] = px[2].toInt()
                m["network.http.http3.enable"] = false
            }
        }
        return "prefs:\n" + m.entries.joinToString("\n") { (k, v) -> "  $k: " + if (v is String) JSONObject.quote(v).replace("\\/", "/") else v } + "\n"
    }

    private fun create(c: Context, p: Prefs): GeckoRuntime {
        val f = File(c.filesDir, "gecko.yaml").apply { writeText(yaml(p)) }
        val cb = ContentBlocking.Settings.Builder()
            .antiTracking(ContentBlocking.AntiTracking.STRICT)
            .safeBrowsing(ContentBlocking.SafeBrowsing.NONE)
            .cookieBehavior(ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS)
            .cookieBehaviorPrivateMode(ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS)
            .enhancedTrackingProtectionLevel(ContentBlocking.EtpLevel.STRICT)
            .queryParameterStrippingEnabled(true)
            .queryParameterStrippingPrivateBrowsingEnabled(true)
            .build()
        val s = GeckoRuntimeSettings.Builder()
            .configFilePath(f.absolutePath)
            .contentBlocking(cb)
            .locales(arrayOf("ar", "tr", "en-US"))
            .preferredColorScheme(GeckoRuntimeSettings.COLOR_SCHEME_SYSTEM)
            .aboutConfigEnabled(false)
            .remoteDebuggingEnabled(false)
            .consoleOutput(false)
            .build()
        return GeckoRuntime.create(c, s).also { installShield(it, p) }
    }

    private fun installShield(rt: GeckoRuntime, p: Prefs) {
        val ctl = rt.webExtensionController
        ctl.ensureBuiltIn("resource://android/assets/sitr/", EXT_ID).accept({ ext ->
            if (ext == null) return@accept
            ext.setMessageDelegate(object : WebExtension.MessageDelegate {
                override fun onConnect(pt: WebExtension.Port) {
                    port = pt
                    pt.setDelegate(object : WebExtension.PortDelegate {
                        override fun onPortMessage(message: Any, port: WebExtension.Port) {
                            val o = message as? JSONObject ?: return
                            o.optJSONObject("counts")?.let { counts = it; onCounts?.invoke() }
                            o.optString("popup").takeIf { it.isNotEmpty() }?.let { onPopup?.invoke(it) }
                            if (o.has("lists")) { lists = o.getLong("lists"); if (o.has("fresh") || o.has("failed")) onLists?.invoke(o.optBoolean("failed")) }
                            o.optJSONObject("videos")?.let { videos = it }
                            o.optJSONObject("report")?.let { Report.merge(it) }
                            if (o.optBoolean("ready") && !ready) { ready = true; android.util.Log.i("Sitr", "shield ready, ${o.optInt("hosts")} hosts"); onReady?.invoke() }
                        }
                        override fun onDisconnect(pt2: WebExtension.Port) { if (port === pt2) port = null }
                    })
                    push(p)
                }
            }, "sitr")
            if (!ext.metaData.allowedInPrivateBrowsing) ctl.setAllowedInPrivateBrowsing(ext, true)
        }, { e -> android.util.Log.e("Sitr", "shield failed", e) })
    }

    /** Sends current settings to the Shield. */
    fun push(p: Prefs) {
        port?.postMessage(JSONObject().put("ads", p.ads).put("google", p.google).put("proxyYt", p.ytProxy)
            .put("inst", p.instance).put("allow", JSONArray(p.allow.toList())).put("mine", JSONArray(p.mine.toList())))
    }

    fun refreshLists() { port?.postMessage(JSONObject().put("refresh", true)) }

    fun clearReport() { Report.clear(); port?.postMessage(JSONObject().put("clear", true)) }

    fun blocked(host: String) = counts.optInt(host, 0)
}
