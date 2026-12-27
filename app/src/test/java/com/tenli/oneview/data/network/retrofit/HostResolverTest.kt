package com.tenli.oneview.data.network.retrofit

import com.tenli.oneview.data.local.UserSession
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HostResolverTest {

    @After
    fun tearDown() {
        UserSession.clear()
    }

    @Test
    fun isPresignedUrl_detectsCaseInsensitiveObjectStorageSignatures() {
        assertTrue(HostResolver.isPresignedUrl("https://s3.tenli.ai/bucket/img.jpg?X-Amz-Signature=abc123"))
        assertTrue(HostResolver.isPresignedUrl("https://s3.tenli.ai/bucket/img.jpg?x-amz-algorithm=AWS4-HMAC-SHA256"))
        assertTrue(HostResolver.isPresignedUrl("https://s3.tenli.ai/bucket/img.jpg?X-AMZ-CREDENTIAL=foo"))
        assertTrue(HostResolver.isPresignedUrl("https://storage.googleapis.com/b/o.mp4?googleaccessid=svc&signature=xyz"))
        assertFalse(HostResolver.isPresignedUrl("https://app.tenli.ai/Data/api/Data/Media/1/0/img.jpg?token=1"))
        assertFalse(HostResolver.isPresignedUrl("not-a-valid-url"))
    }

    @Test
    fun shouldAttachAuthHeader_onlyMatchesMainBackendAndNonPresigned() {
        UserSession.setSession(
            userData = null,
            domain = "https://app.tenli.ai",
            accessToken = "tok",
            refreshToken = "ref"
        )
        assertTrue(HostResolver.shouldAttachAuthHeader("https://app.tenli.ai/Data/api/Data/Media/1/0/a.jpg"))
        assertTrue(HostResolver.shouldAttachAuthHeader("https://APP.TENLI.AI/VMS/api/Video/1"))
        assertFalse(HostResolver.shouldAttachAuthHeader("https://app.tenli.ai/s3/a.jpg?x-amz-signature=abc"))
        assertFalse(HostResolver.shouldAttachAuthHeader("https://cdn.external.com/a.jpg"))
        assertFalse(HostResolver.shouldAttachAuthHeader("file:///data/cache/thumb.jpg"))
    }

    @Test
    fun isPrivateOrLoopbackHost_identifiesLanLoopbackAndPublicHosts() {
        assertTrue(HostResolver.isPrivateOrLoopbackHost("localhost"))
        assertTrue(HostResolver.isPrivateOrLoopbackHost("127.0.0.1"))
        assertTrue(HostResolver.isPrivateOrLoopbackHost("::1"))
        assertTrue(HostResolver.isPrivateOrLoopbackHost("10.0.0.5"))
        assertTrue(HostResolver.isPrivateOrLoopbackHost("192.168.1.50"))
        assertTrue(HostResolver.isPrivateOrLoopbackHost("172.16.0.1"))
        assertTrue(HostResolver.isPrivateOrLoopbackHost("172.31.255.254"))
        assertTrue(HostResolver.isPrivateOrLoopbackHost("100.64.1.2"))
        assertTrue(HostResolver.isPrivateOrLoopbackHost("camera-box.local"))
        assertTrue(HostResolver.isPrivateOrLoopbackHost("vms.internal"))
        assertTrue(HostResolver.isPrivateOrLoopbackHost("fd00::1"))

        assertFalse(HostResolver.isPrivateOrLoopbackHost("172.15.0.1"))
        assertFalse(HostResolver.isPrivateOrLoopbackHost("172.32.0.1"))
        assertFalse(HostResolver.isPrivateOrLoopbackHost("app.tenli.ai"))
        assertFalse(HostResolver.isPrivateOrLoopbackHost("fcm.googleapis.com"))
        assertFalse(HostResolver.isPrivateOrLoopbackHost("8.8.8.8"))
    }

    @Test
    fun resolveReachableExternalMonitorUrl_filtersUnreachableLanTargetsAndAppendsPath() {
        // Private AI Box URL skipped when logged in via public Internet domain
        assertNull(
            HostResolver.resolveReachableExternalMonitorUrl(
                rawUrl = "http://192.168.1.20:8080",
                currentDomain = "https://app.tenli.ai"
            )
        )
        // Private AI Box URL allowed when logged in via private LAN domain
        assertEquals(
            "http://192.168.1.20:8080/api/Monitor",
            HostResolver.resolveReachableExternalMonitorUrl(
                rawUrl = "http://192.168.1.20:8080/",
                currentDomain = "http://192.168.1.10:8000"
            )
        )
        // Public AI Box URL allowed from public domain
        assertEquals(
            "https://ai1.tenli.ai/api/Monitor",
            HostResolver.resolveReachableExternalMonitorUrl(
                rawUrl = "https://ai1.tenli.ai",
                currentDomain = "https://app.tenli.ai"
            )
        )
        // Does not double-append /api/Monitor
        assertEquals(
            "https://ai1.tenli.ai/api/Monitor",
            HostResolver.resolveReachableExternalMonitorUrl(
                rawUrl = "https://ai1.tenli.ai/api/Monitor",
                currentDomain = "https://app.tenli.ai"
            )
        )
        // Relative reverse-proxy prefix supported
        assertEquals(
            "/ai-box-1/api/Monitor",
            HostResolver.resolveReachableExternalMonitorUrl(
                rawUrl = "/ai-box-1/",
                currentDomain = "https://app.tenli.ai"
            )
        )
    }
}
