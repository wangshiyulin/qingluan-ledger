package com.qingluan.ledger

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.datastore.preferences.core.*
import androidx.work.*
import javax.crypto.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.*

internal suspend fun runScheduledBackup(
    context: Context,
    runAttemptCount: Int,
): ListenableWorker.Result =
    withContext(Dispatchers.IO) {
        val p = context.autoPrefs()
        if (p.getInt("days", 0) == 0) return@withContext ListenableWorker.Result.success()
        val dest = p.getString("destination", "本地")!!
        val keep = p.getInt("keep", 0)
        fun status(s: String) {
            p.edit()
                .putString(
                    "status",
                    java.time.LocalDateTime.now().withNano(0).toString().replace("T", " ") +
                        " · " +
                        s,
                )
                .apply()
        }
        try {
            val password = unseal(p.getString("secret", "")!!)
            val data =
                try {
                    ledgerMutex.withLock {
                        val repo = Repository(context)
                        try {
                            val raw = LocalDataManager(context, repo).export()
                            BackupCipher.encrypt(raw, password).also {
                                check(BackupCipher.decrypt(it, password) == raw)
                            }
                        } finally {
                            repo.db.close()
                        }
                    }
                } finally {
                    password.fill(0.toChar())
                }
            ensureActive()
            val historyKey = "files:" + dest + if (dest == "本地") p.getString("folder", "") else ""
            val previous = p.getString(historyKey, "")!!.lines().filter { it.isNotBlank() }
            val stale = if (keep > 0) previous.drop(keep - 1) else emptyList()
            val saved =
                when (dest) {
                    "WebDAV" -> {
                        val config = requireNotNull(WebDavStore(context).load())
                        require(config.collection().protocol == "https")
                        val client = WebDavClient(config)
                        val name = client.uploadHistory(data)
                        val list = client.history()
                        check(client.download(list.first { it.filename == name }).encrypted == data)
                        list
                            .filter { it.filename in stale && it.deletable }
                            .forEach { client.delete(it) }
                        name
                    }
                    "S3" -> {
                        val client = S3Client(requireNotNull(S3Store(context).load()))
                        val name = client.upload(data)
                        val list = client.history()
                        check(client.download(list.first { it.filename == name }) == data)
                        list
                            .filter { it.filename in stale && it.deletable }
                            .forEach { client.deleteAutomatic(it) }
                        name
                    }
                    else -> {
                        val tree = Uri.parse(p.getString("folder", ""))
                        val dir =
                            DocumentsContract.buildDocumentUriUsingTree(
                                tree,
                                DocumentsContract.getTreeDocumentId(tree),
                            )
                        val resolver = context.contentResolver
                        val doc =
                            requireNotNull(
                                DocumentsContract.createDocument(
                                    resolver,
                                    dir,
                                    "application/octet-stream",
                                    WebDavHistory.filename(),
                                )
                            )
                        requireNotNull(resolver.openOutputStream(doc)).use {
                            it.write(data.toByteArray())
                        }
                        check(
                            requireNotNull(resolver.openInputStream(doc))
                                .use { readTransferBytes(it) }
                                .decodeToString() == data
                        )
                        stale
                            .filter { it != doc.toString() }
                            .forEach {
                                runCatching {
                                    DocumentsContract.deleteDocument(resolver, Uri.parse(it))
                                }
                            }
                        doc.toString()
                    }
                }
            p.edit()
                .putString(
                    historyKey,
                    (listOf(saved) + previous.filterNot { it in stale }).joinToString("\n"),
                )
                .apply()
            context.preferences.edit {
                it[longPreferencesKey("lastBackup")] = System.currentTimeMillis()
            }
            status("$dest 备份成功")
            ListenableWorker.Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val retry =
                runAttemptCount < 3 &&
                    dest != "本地" &&
                    e !is SecurityException &&
                    e !is IllegalArgumentException
            status(if (retry) "网络或远端验证失败，稍后重试" else "备份失败，请检查目录权限、空间、连接和密码")
            if (retry) ListenableWorker.Result.retry() else ListenableWorker.Result.success()
        }
    }
