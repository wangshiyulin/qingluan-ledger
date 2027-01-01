package com.qingluan.ledger

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.datastore.preferences.core.*
import kotlinx.coroutines.flow.first
import org.json.JSONObject

object CompleteBackup {
    val MAX_BYTES = backupByteLimit

    fun encode(
        categories: List<Category>,
        entries: List<Entry>,
        personal: PersonalBackup,
        trash: List<TrashRecord> = emptyList(),
        recurring: List<RecurringBill> = emptyList(),
        installments: List<InstallmentPlan> = emptyList(),
        journal: List<Movement> = emptyList(),
    ): String {
        require(
            entries.size + trash.size <= 100000 &&
                recurring.size <= 1000 &&
                installments.size <= 1000
        ) {
            "备份记录数超过限制"
        }
        require(Currencies.contains(personal.mainCurrency)) { "主币种无效" }
        BudgetRules.decode(personal.budgets)
        TagCatalog.decode(personal.managedTags)
        val a = personal.appearance
        val p =
            JSONObject()
                .put("nickname", personal.nickname)
                .put("trashRetentionDays", personal.trashRetentionDays)
                .put("searchPresets", JSONObject(personal.searchPresets))
                .put("tools", JSONObject(personal.tools))
                .put("planning", JSONObject(personal.planning))
                .put("mainCurrency", personal.mainCurrency)
                .put("budgets", org.json.JSONArray(personal.budgets))
                .put("managedTags", org.json.JSONArray(personal.managedTags))
                .put("theme", personal.theme)
                .put("palette", normalizePalette(a.palette))
                .put("fontSize", a.fontSize)
                .put("customFontPercent", a.customFontPercent)
                .put("fontFamily", a.fontFamily.takeUnless { it == "custom" } ?: "system")
                .put("motion", personal.effects.motion)
                .put("haptics", personal.effects.haptics)
                .put("experience", personal.experience.json())
                .put(
                    "avatar",
                    personal.avatar?.let { Base64.encodeToString(it, Base64.NO_WRAP) }
                        ?: JSONObject.NULL,
                )
        val raw =
            JSONObject(Backup.encode(categories, entries))
                .put("formatVersion", 15)
                .put("journal", org.json.JSONArray(journal.map { it.json() }))
                .put(
                    "trash",
                    org.json.JSONArray().apply { trash.forEach { put(ArchiveJson.trash(it)) } },
                )
                .put(
                    "recurring",
                    org.json.JSONArray().apply {
                        recurring.forEach { put(ArchiveJson.recurring(it)) }
                    },
                )
                .put(
                    "installments",
                    org.json.JSONArray().apply {
                        installments.forEach { put(Installments.encode(it)) }
                    },
                )
                .put("personal", p)
                .toString()
        require(raw.toByteArray(Charsets.UTF_8).size <= MAX_BYTES) { "完整备份超过64MB限制" }
        return raw
    }

    internal fun encodeSelection(data: CompleteSnapshot, sections: Set<BackupSection>): String {
        require(sections.isNotEmpty()) { "请选择至少一项导出内容" }
        val personal = requireNotNull(data.personal)
        val budgets = if (BackupSection.BUDGETS in sections) personal.budgets else "[]"
        val tags = if (BackupSection.TAGS in sections) personal.managedTags else "[]"
        val recurring = data.recurring.takeIf { BackupSection.RECURRING in sections }.orEmpty()
        val installments =
            data.installments.takeIf { BackupSection.INSTALLMENTS in sections }.orEmpty()
        val trash = data.trash.takeIf { BackupSection.TRASH in sections }.orEmpty()
        val includesBills = BackupSection.BILLS in sections
        val includesProfile = BackupSection.PROFILE in sections
        val referenced = buildSet {
            recurring.forEach { add(it.categoryId) }
            installments.forEach { add(it.categoryId) }
            BudgetRules.decode(budgets).forEach { add(it.categoryId) }
            TagCatalog.decode(tags).forEach { add(it.categoryId) }
            trash.forEach { item ->
                val entry = ArchiveJson.entry(JSONObject(item.entryJson))
                data.categories
                    .firstOrNull { it.type == entry.type && it.name == item.categoryName }
                    ?.let { add(it.id) }
            }
            if (includesProfile)
                searchPresets(personal.searchPresets).values.forEach { add(it.categoryId) }
        }
        val categories =
            if (includesBills) data.categories else data.categories.filter { it.id in referenced }
        val raw =
            JSONObject(
                    encode(
                        categories,
                        data.entries.takeIf { includesBills }.orEmpty(),
                        (if (includesProfile) personal else PersonalBackup()).copy(
                            budgets = budgets,
                            managedTags = tags,
                        ),
                        trash,
                        recurring,
                        installments,
                        data.selectedJournal(sections),
                    )
                )
                .put("formatVersion", 16)
                .put("includesProfile", includesProfile)
                .toString()
        require(raw.toByteArray(Charsets.UTF_8).size <= MAX_BYTES) { "备份超过64MB限制" }
        return raw
    }

    fun decode(raw: String): CompleteSnapshot {
        require(raw.toByteArray(Charsets.UTF_8).size <= MAX_BYTES) { "备份超过64MB限制" }
        validateTransferJson(raw)
        val j = JSONObject(raw)
        val version = j.get("formatVersion")
        require(
            version is Number &&
                java.math.BigDecimal(version.toString()).longValueExact() in 1L..16L
        ) {
            "不支持的备份版本"
        }
        if (
            j.getLong("formatVersion") < 3 ||
                (j.getLong("formatVersion") in 3L..4L && !j.has("personal"))
        ) {
            val (categories, entries) = Backup.decode(raw)
            return CompleteSnapshot(categories, entries, null)
        }
        val ledger = JSONObject(j.toString()).put("formatVersion", 4)
        val selectionOnly = j.getLong("formatVersion") in listOf(14L, 16L)
        val (categories, entries) =
            Backup.decodeLedger(ledger.toString(), allowPartialCategories = selectionOnly)
        val p = j.getJSONObject("personal")
        val nickname = p.getString("nickname")
        val theme = p.getString("theme")
        val palette = p.getString("palette")
        val fontSize = p.getString("fontSize")
        val customFontPercent =
            if (p.has("customFontPercent")) {
                val value = p.get("customFontPercent")
                require(value is Number) { "自定义字号无效" }
                java.math.BigDecimal(value.toString()).intValueExact().also {
                    require(it in 75..160) { "自定义字号超出范围" }
                }
            } else {
                require(j.getLong("formatVersion") < 6) { "自定义字号字段缺失" }
                100
            }
        require(
            nickname.length <= 24 &&
                theme in listOf("system", "light", "dark") &&
                (palette in paletteNames || palette in legacyPalettes) &&
                (fontSize in fontSizes || fontSize in legacyFontPercents)
        ) {
            "备份设置无效"
        }
        val family = p.optString("fontFamily", "system")
        require(family in fontFamilies) { "字形设置无效" }
        val normalizedFont = normalizeFontSize(fontSize, customFontPercent)
        require(p.has("avatar")) { "头像字段缺失" }
        val avatar =
            if (p.isNull("avatar")) null
            else {
                val text = p.getString("avatar")
                require(text.length <= 1400000) { "头像过大" }
                Base64.decode(text, Base64.NO_WRAP).also { bytes ->
                    require(bytes.size <= 1024 * 1024) { "头像过大" }
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    require(bounds.outWidth in 1..512 && bounds.outHeight in 1..512) { "头像无效" }
                    val image = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: error("头像无效")
                    image.recycle()
                }
            }
        val trash =
            if (j.getLong("formatVersion") >= 7) {
                val items = j.getJSONArray("trash")
                require(items.length() + entries.size <= 100000) { "回收站记录超过限制" }
                (0 until items.length()).map { ArchiveJson.trash(items.getJSONObject(it)) }
            } else emptyList()
        val recurring =
            if (j.getLong("formatVersion") >= 7) {
                val items = j.getJSONArray("recurring")
                require(items.length() <= 1000) { "周期规则超过限制" }
                (0 until items.length()).map {
                    ArchiveJson.recurring(items.getJSONObject(it)).also { rule ->
                        require(rule.id > 0)
                        validateRecurring(rule, categories)
                    }
                }
            } else emptyList()
        require(
            trash.map { it.id }.distinct().size == trash.size &&
                recurring.map { it.id }.distinct().size == recurring.size
        ) {
            "备份记录ID重复"
        }
        val retention =
            if (j.getLong("formatVersion") >= 7) Math.toIntExact(exactLong(p, "trashRetentionDays"))
            else 30
        require(retention in listOf(0, 7, 30, 90)) { "回收站保留期限无效" }
        val savedSearches =
            if (j.getLong("formatVersion") >= 7) p.getJSONObject("searchPresets").toString()
            else "{}"
        require(searchPresets(savedSearches).size == JSONObject(savedSearches).length()) {
            "保存的搜索条件无效"
        }
        val mainCurrency =
            if (j.getLong("formatVersion") >= 8) p.getString("mainCurrency") else "CNY"
        require(Currencies.contains(mainCurrency)) { "主币种无效" }
        val budgets =
            if (j.getLong("formatVersion") >= 8) p.getJSONArray("budgets").toString() else "[]"
        BudgetRules.decode(budgets)
        val managedTags =
            if (j.getLong("formatVersion") >= 9) p.getJSONArray("managedTags").toString() else "[]"
        TagCatalog.decode(managedTags)
        val installments =
            if (j.getLong("formatVersion") >= 10) {
                val items = j.getJSONArray("installments")
                require(items.length() <= 1000) { "分期记录过多" }
                (0 until items.length()).map {
                    Installments.decode(items.getJSONObject(it)).also { plan ->
                        require(plan.id > 0)
                        Installments.validate(plan, categories)
                    }
                }
            } else emptyList()
        require(installments.map { it.id }.distinct().size == installments.size) { "分期ID重复" }
        val journal =
            if (j.getLong("formatVersion") >= 15)
                j.getJSONArray("journal").let { a ->
                    List(a.length()) { Movement.read(a.getJSONObject(it)) }
                }
            else emptyList()
        val accounts = journal.accounts().associateBy { it.uid }
        require(
            recurring.all { r ->
                r.accountId == null || accounts[r.accountId]?.currency == r.currencyCode
            } &&
                installments.all { p ->
                    p.accountId == null || accounts[p.accountId]?.currency == p.currencyCode
                }
        ) {
            "账单计划引用的资金账户无效"
        }
        balances(journal, postings(entries, journal))
        checkJournal(journal, entries + trash.map { ArchiveJson.entry(JSONObject(it.entryJson)) })
        return CompleteSnapshot(
            categories,
            entries,
            PersonalBackup(
                nickname,
                theme,
                AppAppearance(
                    normalizePalette(palette),
                    normalizedFont.first,
                    normalizedFont.second,
                    family.takeUnless { it == "custom" } ?: "system",
                ),
                UiEffects(p.getBoolean("motion"), p.getBoolean("haptics")),
                avatar,
                Experience.decode(p.optJSONObject("experience") ?: JSONObject()),
                retention,
                savedSearches,
                mainCurrency,
                budgets,
                managedTags,
                p.optJSONObject("tools")?.toString()?.also { LedgerTools.decode(it) } ?: "{}",
                p.optJSONObject("planning")?.toString()?.also { Planning.decode(it) } ?: "{}",
            ),
            trash,
            recurring,
            installments,
            selectionOnly = selectionOnly,
            journal = journal,
            includesProfile = selectionOnly && j.getBoolean("includesProfile"),
        )
    }
}
