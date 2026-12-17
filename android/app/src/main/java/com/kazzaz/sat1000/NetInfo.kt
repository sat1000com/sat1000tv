package com.kazzaz.sat1000

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import android.telephony.TelephonyManager

/**
 * Connection details for technical support: type (Wi-Fi / 4G / 5G / cable), Wi-Fi name, local IP, link speed.
 * The Wi-Fi name needs the location permission: asked once, with a clear explanation, and only used if the user agrees.
 */
object NetInfo {
    fun askOnce(a: Activity) {
        val sp = Repo.sp(a); if (sp.getBoolean("netAsked", false)) return
        sp.edit().putBoolean("netAsked", true).apply()
        AlertDialog.Builder(a).setTitle("📶 الدعم الفني")
            .setMessage("لمساعدتك عند تقطيع البث، يرسل التطبيق إلى إدارة SAT 1000 نوع اتصالك واسم شبكة الواي فاي وسرعتها.\n\nأندرويد يطلب لذلك إذن «الموقع» — التطبيق لا يستخدم موقعك أبداً.\n\nهل توافق؟")
            .setPositiveButton("موافق") { _, _ -> sp.edit().putBoolean("netOk", true).apply()
                if (Build.VERSION.SDK_INT >= 23) a.requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), 88) }
            .setNegativeButton("لا", null).show()
    }

    private fun canWifiName(c: Context) = Repo.sp(c).getBoolean("netOk", false) &&
        (Build.VERSION.SDK_INT < 23 || c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED)

    /** Map of: net (نوع الاتصال), wifi (اسم الشبكة), lip (IP الداخلي), spd (سرعة الرابط) */
    @Suppress("DEPRECATION")
    fun info(c: Context): Map<String, String> {
        val out = HashMap<String, String>()
        try {
            val cm = c.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val caps = if (Build.VERSION.SDK_INT >= 23) cm.getNetworkCapabilities(cm.activeNetwork) else null
            val type = when {
                caps == null -> cm.activeNetworkInfo?.typeName ?: "—"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "واي فاي"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "كابل"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "بيانات " + gen(c)
                caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
                else -> "أخرى" }
            out["net"] = type
            if (caps != null) out["spd"] = "${caps.linkDownstreamBandwidthKbps / 1000} Mb/s"
            if (type == "واي فاي") {
                val wi = (c.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager).connectionInfo
                out["spd"] = "${wi.linkSpeed} Mb/s"
                val ip = wi.ipAddress; if (ip != 0) out["lip"] = "${ip and 255}.${ip shr 8 and 255}.${ip shr 16 and 255}.${ip shr 24 and 255}"
                if (canWifiName(c)) wi.ssid?.trim('"')?.takeIf { it.isNotBlank() && it != "<unknown ssid>" }?.let { out["wifi"] = it }
            }
        } catch (_: Throwable) {}
        return out
    }

    @Suppress("DEPRECATION", "MissingPermission")
    private fun gen(c: Context): String = try {
        when ((c.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager).dataNetworkType) {
            TelephonyManager.NETWORK_TYPE_NR -> "5G"; TelephonyManager.NETWORK_TYPE_LTE -> "4G"
            TelephonyManager.NETWORK_TYPE_HSPAP, TelephonyManager.NETWORK_TYPE_HSPA, TelephonyManager.NETWORK_TYPE_UMTS -> "3G"
            else -> "" }
    } catch (_: Throwable) { "" }
}
