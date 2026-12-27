package com.tenli.oneview.data.network.retrofit

import com.tenli.oneview.data.local.UserSession
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Cache kết quả parse URL domain người dùng đăng nhập (cơ chế động giống PWA tenli-oneview)
 * và quy chuẩn dùng chung kiểm tra host backend, presigned URL và host mạng LAN/nội bộ.
 */
internal object HostResolver {

    /** BaseUrl placeholder cho Retrofit (sẽ được LoginAuthInterceptor thay thế bằng UserSession.domain động) */
    const val PLACEHOLDER_BASE_URL = "http://localhost/"

    /** Host placeholder mặc định của Retrofit */
    const val defaultHost: String = "localhost"

    private val PRESIGNED_QUERY_KEYS_LOWER = setOf(
        "x-amz-signature",
        "x-amz-algorithm",
        "x-amz-credential",
        "googleaccessid",
        "signature"
    )

    private data class CachedDomain(val raw: String, val url: HttpUrl?)

    @Volatile
    private var cachedDomain: CachedDomain? = null

    /** HttpUrl của domain người dùng hiện tại (null nếu chưa đăng nhập / domain không hợp lệ) */
    fun currentDomainUrl(): HttpUrl? {
        val raw = UserSession.domain
        if (raw.isEmpty()) return null
        val current = cachedDomain
        if (current != null && current.raw == raw) {
            return current.url
        }
        val parsed = raw.trim().toHttpUrlOrNull()
        cachedDomain = CachedDomain(raw, parsed)
        return parsed
    }

    fun currentDomainHost(): String? = currentDomainUrl()?.host

    /** true nếu host thuộc backend chính (domain đăng nhập hiện tại) */
    fun isMainBackendHost(host: String): Boolean {
        val current = currentDomainHost()
        return current != null && host.equals(current, ignoreCase = true)
    }

    /** Kiểm tra URL lưu trữ đã ký sẵn (S3/MinIO/GCS presigned URL) không phân biệt hoa/thường */
    fun isPresignedUrl(url: HttpUrl): Boolean =
        url.queryParameterNames.any { it.lowercase() in PRESIGNED_QUERY_KEYS_LOWER }

    fun isPresignedUrl(rawUrl: String): Boolean {
        val parsed = rawUrl.toHttpUrlOrNull() ?: return false
        return isPresignedUrl(parsed)
    }

    /**
     * Chỉ gắn `Authorization: Bearer` khi URL trỏ về đúng host backend hiện tại
     * VÀ KHÔNG phải presigned URL (tránh rò rỉ JWT ra CDN/host ngoài và tránh HTTP 400 trên object storage).
     */
    fun shouldAttachAuthHeader(url: HttpUrl): Boolean =
        isMainBackendHost(url.host) && !isPresignedUrl(url)

    fun shouldAttachAuthHeader(rawUrl: String): Boolean {
        val parsed = rawUrl.toHttpUrlOrNull() ?: return false
        return shouldAttachAuthHeader(parsed)
    }

    /**
     * true nếu host là địa chỉ loopback, IP mạng nội bộ LAN (RFC1918 / link-local / CGNAT) hoặc hostname nội bộ (.local/.internal).
     * Dùng chung cho logic fallback HTTP LAN khi đăng nhập và bỏ qua probe external monitor không tới được.
     */
    fun isPrivateOrLoopbackHost(rawHost: String): Boolean {
        val host = rawHost.trim().lowercase().removePrefix("[").removeSuffix("]")
        if (host.isEmpty()) return true
        if (host == "localhost" ||
            host == "0.0.0.0" ||
            host == "::1" ||
            host.endsWith(".local") ||
            host.endsWith(".internal") ||
            host.endsWith(".lan") ||
            host == "host.docker.internal" ||
            (host.contains(':') && (host.startsWith("fe80:") || host.startsWith("fc") || host.startsWith("fd")))
        ) {
            return true
        }
        val octets = host.split('.')
        if (octets.size == 4) {
            val a = octets[0].toIntOrNull() ?: return false
            val b = octets[1].toIntOrNull() ?: return false
            val c = octets[2].toIntOrNull() ?: return false
            val d = octets[3].toIntOrNull() ?: return false
            if (a !in 0..255 || b !in 0..255 || c !in 0..255 || d !in 0..255) return false
            return a == 10 ||
                a == 127 ||
                (a == 192 && b == 168) ||
                (a == 172 && b in 16..31) ||
                (a == 169 && b == 254) ||
                (a == 100 && b in 64..127)
        }
        return false
    }

    /** Trả về URL external monitor khả dụng trên thiết bị di động (bỏ qua host LAN nội bộ nếu app đang nối domain public). */
    fun resolveReachableExternalMonitorUrl(rawUrl: String?, currentDomain: String): String? {
        val trimmed = rawUrl?.trim()?.trimEnd('/').orEmpty()
        if (trimmed.isEmpty()) return null
        if (trimmed.startsWith("/")) {
            return if (trimmed.endsWith("/api/Monitor", ignoreCase = true)) {
                trimmed
            } else {
                "$trimmed/api/Monitor"
            }
        }
        val targetUrl = trimmed.toHttpUrlOrNull() ?: return null
        val domainHost = currentDomain.toHttpUrlOrNull()?.host.orEmpty()
        if (isPrivateOrLoopbackHost(targetUrl.host) &&
            domainHost.isNotEmpty() &&
            !isPrivateOrLoopbackHost(domainHost)
        ) {
            return null
        }
        val cleanBase = targetUrl.toString().trimEnd('/')
        return if (cleanBase.endsWith("/api/Monitor", ignoreCase = true)) {
            cleanBase
        } else {
            "$cleanBase/api/Monitor"
        }
    }
}
