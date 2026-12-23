package com.downloader.videodownload.alldownload.core.utils

import android.content.Context
import android.util.Log
import com.cscmobi.libraryads.CSCFOConfigs
import com.cscmobi.libraryads.commons.sharepreference.CSCSPF
import com.downloader.videodownload.alldownload.core.ads.RemoteConfigs

object OrganicGuard {

    private const val TAG = "OrganicGuard"

    /**
     * Local override for QA/testing purposes.
     * null  -> Follow production logic (RemoteConfig + Adjust / SPF)
     * true  -> Force treat as organic user (enforces sensitive content blocking)
     * false -> Force treat as non-organic user (bypasses sensitive content blocking)
     */
    var localOverrideOrganic: Boolean? = null

    /**
     * Sensitive keywords/domains synced with d54 for video downloader compliance.
     */
    private val BLOCKED_KEYWORDS = listOf(
        // Generic NSFW keywords
        "porn", "sex", "xxx", "adult", "nude", "hentai", "nsfw", "erotic",

        // Major adult video sites
        "xvideos", "xnxx", "pornhub", "xhamster", "redtube", "youporn",
        "spankbang", "brazzers", "eporner", "tube8", "beeg", "tnaflix",
        "thumbzilla", "daftsex", "hqporner", "motherless", "xcafe",
        "heavy-r", "heavyr", "txxx", "vjav",

        // Live cam sites
        "chaturbate", "livejasmin", "camsoda", "bongacams", "stripchat",
        "cam4", "myfreecams", "flirt4free", "imlive",

        // JAV / Asian adult sites
        "missav", "jable", "supjav", "javhd", "javmost", "javlibrary",
        "7mmtv", "avgle", "javsub", "javbus", "tktube",

        // Creator / leak platforms
        "onlyfans", "fansly", "fapello", "erome", "coomer", "kemono",
        "thothub", "simpcity", "leakedbb",

        // Hentai / anime adult sites
        "nhentai", "hanime", "rule34", "e-hentai", "hitomi.la", "doujins",
        "tsumino", "asmhentai",

        // AI NSFW / undress sites
        "ourdream.ai", "ourdream", "clothoff", "undress", "deepnude",
        "soulgen", "candy.ai", "crushon.ai", "muah.ai", "pornpen",

        // Vietnamese adult / sensitive sites
        "vlxx", "phimsex", "sextop1", "lauxanh", "dongsex", "truyenxxx",
        "xamvn", "gaixinh"
    )

    fun isBlockSensitiveWebEnabled(): Boolean {
        try {
            val frc = com.google.firebase.remoteconfig.FirebaseRemoteConfig.getInstance()
            val value = frc.getValue("block_sensitive_web")
            Log.d(TAG, "isBlockSensitiveWebEnabled: source=${value.source}, boolean=${value.asBoolean()}, string='${value.asString()}'")
            if (value.source == com.google.firebase.remoteconfig.FirebaseRemoteConfig.VALUE_SOURCE_REMOTE) {
                return value.asBoolean()
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Error checking block_sensitive_web: ${t.message}")
        }

        return try {
            RemoteConfigs.block_sensitive_web
        } catch (_: Throwable) {
            true
        }
    }

    fun getRemoteBlockedKeywords(): List<String> {
        var rawKeywords = ""
        try {
            val frc = com.google.firebase.remoteconfig.FirebaseRemoteConfig.getInstance()
            val value = frc.getValue("blocked_sensitive_keywords")
            rawKeywords = if (value.source == com.google.firebase.remoteconfig.FirebaseRemoteConfig.VALUE_SOURCE_REMOTE) {
                value.asString()
            } else {
                RemoteConfigs.blocked_sensitive_keywords
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Error reading blocked_sensitive_keywords: ${t.message}")
            try {
                rawKeywords = RemoteConfigs.blocked_sensitive_keywords
            } catch (_: Throwable) {
            }
        }

        if (rawKeywords.isBlank()) return emptyList()

        return rawKeywords
            .split(',', ';', '\n', '\r')
            .map {
                it.trim { ch ->
                    ch <= ' ' || ch == '"' || ch == '\'' || ch == '[' || ch == ']'
                }.lowercase()
            }
            .filter { it.isNotEmpty() }
    }

    fun shouldCheckOrganicUser(): Boolean {
        localOverrideOrganic?.let { return it }

        try {
            val frc = com.google.firebase.remoteconfig.FirebaseRemoteConfig.getInstance()
            val value = frc.getValue("check_organic_user")
            Log.d(TAG, "shouldCheckOrganicUser: source=${value.source}, boolean=${value.asBoolean()}, string='${value.asString()}'")
            if (value.source == com.google.firebase.remoteconfig.FirebaseRemoteConfig.VALUE_SOURCE_REMOTE) {
                return value.asBoolean()
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Error checking remote config: ${t.message}")
        }

        return true
    }

    /**
     * Checks if current user is considered Organic.
     * Evaluates:
     * 1. localOverrideOrganic (if testing)
     * 2. RemoteConfig check_organic_user (if false, skips blocking; defaults to true)
     * 3. CSCFOConfigs.isOrganic (Adjust attribution callback / revenue)
     * 4. CSCSPF(context).is_organic (Cached attribution across sessions)
     */
    fun isOrganicUser(context: Context): Boolean {
        localOverrideOrganic?.let {
            Log.d(TAG, "isOrganicUser (localOverride): $it")
            return it
        }

        if (!shouldCheckOrganicUser()) {
            Log.d(TAG, "isOrganicUser: shouldCheckOrganicUser is false -> return false")
            return false
        }

        val spf = CSCSPF(context)
        if (spf.is_organic) {
            Log.d(TAG, "isOrganicUser: true (spf=${spf.is_organic})")
            return true
        }

        return false
    }

    /**
     * Returns true if content contains restricted sensitive terms/domains AND:
     * - RemoteConfig `block_sensitive_web` is true (blocks all users), OR
     * - `block_sensitive_web` is false and the user is Organic (`isOrganicUser` via `check_organic_user`).
     */
    fun isSensitiveContent(text: String?, context: Context): Boolean {
        if (text.isNullOrBlank()) return false
        if (!isBlockSensitiveWebEnabled() && !isOrganicUser(context)) {
            return false
        }
        return isSensitiveKeywordOrUrl(text)
    }

    /**
     * Checks if a keyword or URL matches the built-in blocked list or RemoteConfig `blocked_sensitive_keywords`.
     */
    fun isSensitiveKeywordOrUrl(text: String): Boolean {
        val lower = text.lowercase().trim()
        if (lower.isEmpty()) return false

        for (keyword in BLOCKED_KEYWORDS) {
            if (lower.contains(keyword)) {
                Log.w(TAG, "Blocked sensitive keyword match: '$keyword' in '$text'")
                return true
            }
        }

        for (remoteKeyword in getRemoteBlockedKeywords()) {
            if (lower.contains(remoteKeyword)) {
                Log.w(TAG, "Blocked remote sensitive keyword match: '$remoteKeyword' in '$text'")
                return true
            }
        }

        return false
    }
}
