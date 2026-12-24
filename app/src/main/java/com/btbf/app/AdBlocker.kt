package com.btbf.app

/** Sperrt Anfragen an bekannte Werbenetze anhand des Hostnamens (inklusive Subdomains). */
object AdBlocker {
    private val hosts = setOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com", "adnxs.com",
        "amazon-adsystem.com", "taboola.com", "outbrain.com", "criteo.com", "criteo.net",
        "pubmatic.com", "rubiconproject.com", "openx.net", "adform.net", "smartadserver.com",
        "popads.net", "popcash.net", "propellerads.com", "onclickads.net", "adsterra.com",
        "exoclick.com", "exosrv.com", "juicyads.com", "trafficjunky.net", "trafficstars.com",
        "tsyndicate.com", "clickadu.com", "hilltopads.net", "adcash.com", "mgid.com", "revcontent.com"
    )

    fun isAd(host: String?): Boolean {
        var h = host?.lowercase() ?: return false
        while (true) {
            if (h in hosts) return true
            val dot = h.indexOf('.')
            if (dot < 0) return false
            h = h.substring(dot + 1)
        }
    }
}
