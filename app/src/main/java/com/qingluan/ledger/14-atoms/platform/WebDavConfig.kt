package com.qingluan.ledger

import java.net.URI
import java.net.URL

/** User-selected existing WebDAV collection. HTTP or HTTPS; redirects are never followed. */
data class WebDavConfig(val address: String, val username: String, val password: String) {
    fun collection(): URL {
        val uri =
            try {
                URI(address.trim())
            } catch (_: Exception) {
                error("服务器地址无效")
            }
        require(
            uri.scheme in setOf("http", "https") &&
                !uri.host.isNullOrBlank() &&
                uri.rawUserInfo == null &&
                uri.rawQuery == null &&
                uri.rawFragment == null &&
                uri.port in -1..65535 &&
                uri.port != 0 &&
                address.length <= 2048
        ) {
            "请填写不含账号、查询参数的 HTTP 或 HTTPS 服务器地址"
        }
        require(
            username.isNotBlank() &&
                ':' !in username &&
                username.length <= 512 &&
                password.length in 1..2048 &&
                (username + password).none { it == '\r' || it == '\n' }
        ) {
            "用户名或密码无效"
        }
        return URL(uri.toASCIIString().trimEnd('/') + "/")
    }

    fun file(): URL = URL(collection(), "ledger-backup.qlb")
}
