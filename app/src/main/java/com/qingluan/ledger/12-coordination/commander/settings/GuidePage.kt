package com.qingluan.ledger

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp

private data class Topic(val section: String, val title: String, val steps: String)

private val topics =
    listOf(
        Topic(
            "快速入门",
            "记下第一笔支出",
            "点底栏中间的加号，选「支出」和分类，再输入金额。要让余额同步变化，请在「无账户」处选择一个跟踪余额的账户。点「完成」保存，或点「再记」继续记下一笔。",
        ),
        Topic(
            "资金管理",
            "核对银行对账单",
            "在钱包的净资产卡下左右滑动找到银行对账。选账户和截止日，填银行余额，勾选自初始余额以来的流水。保存后可查看差额，修改过的流水需复核。",
        ),
        Topic("资金管理", "净资产历史", "从启用后按日记录，保留最近 1826 条。折算采用本地参考汇率，缺报价时可切换原币。曲线取最近 90 条记录。"),
        Topic(
            "资金管理",
            "现金流预测和应急金",
            "在资金设置中选择起始余额账户，按币种汇总已设定的收支计划和已出账还款。应急金扣除预留及未来 30 天应付，再除以每月必要开支。",
        ),
        Topic("资金管理", "信用卡账期", "设置信用卡账户的账单日、还款日和可选的固定最低额。按信用卡欠款为负数记账，转账还款。在通知设置开启还款提醒。实际以银行账单为准。"),
        Topic("记账工具", "保存和套用账单模板", "在记账页点备注旁的书签，输入模板名，可选保存金额。新建账单时再点书签选择模板，检查日期和金额后点完成。模板不携带原票据。"),
        Topic("记账工具", "按关键词分类", "在账单管理的分类规则里添加关键词。备注命中多个关键词时优先用最长的，手动选择优先。导入表格时可勾选应用规则并预览。"),
        Topic("记账工具", "核对重复账单", "点明细右上的双页图标，核对 5 分钟内方向、金额、币种相同的记录。可以保留两笔，或移除其中一笔。误删可从回收站恢复。"),
        Topic(
            "记账工具",
            "跟踪订阅和试用期",
            "进入周期账单的服务目录，选服务并填写金额和扣费日期。已有周期支出可在编辑时加入订阅日历。日历按计划预测未来一年的费用，实际入账仍在周期账单确认。",
        ),
        Topic("记账工具", "设置储蓄目标", "点钱包的储蓄目标卡片或右上角的存钱罐，填写金额和目标日期。可手动更新已存金额，或关联专用账户，以该账户的全部余额跟踪进度。"),
        Topic("快速入门", "补记、修改和删除", "记账时点键盘上方的日期可补记。点明细中的账单可修改，左滑可删除，长按可多选。误删后到「设置 → 数据管理 → 回收站」恢复。"),
        Topic(
            "快速入门",
            "查找某一天的账单",
            "在明细页点月份选年月，滑动日期条浏览日期。到月初再向右快滑看上月，到月底再向左快滑看下月。点一天只看当天，再点同一天返回整月。日期下的圆点代表账单笔数，三个点表示至少三笔。",
        ),
        Topic(
            "快速入门",
            "查找备注和票据",
            "明细页月份右侧的三个图标分别显示全部、有票据、有备注的账单。点右上角的搜索图标，可以按分类、备注或标签查找，再打开筛选缩小范围。",
        ),
        Topic("快速入门", "一笔账单附多张票据", "记账时点备注右侧的图片图标。首次选图后点「添加票据」继续添加，最多八张。左右滑动切换，点大图查看，移除前先核对当前页码。"),
        Topic(
            "钱包与账户",
            "添加银行卡或虚拟币账户",
            "在「钱包 → 新增 → 添加账户」填写名称，选择常规币种或虚拟币，再填初始余额。账户创建后币种固定。虚拟币只记录数量，不折算市值。",
        ),
        Topic(
            "钱包与账户",
            "账户余额为什么没变？",
            "先确认账单选了正确账户。打开钱包中的账户，点「编辑」检查「跟踪余额」。关闭后，普通收支只记流水，转账、借贷和余额校准仍会改变余额。",
        ),
        Topic(
            "钱包与账户",
            "转账、手续费和跨币种到账",
            "点加号切到「转账」，选择转出与转入账户。上方填写转出金额，跨币种时按实际入账填写到账金额。手续费按转出币种填写，再点一次手续费可切回转出金额，已填费用会保留。",
        ),
        Topic(
            "钱包与账户",
            "怎样查看多币种账户？",
            "钱包总览按主币种和参考汇率估算净资产。没有汇率的币种单独列出，不计入估算。左右滑动币种栏，点币种查看原币净资产和对应账户，点总览恢复全部。",
        ),
        Topic("钱包与账户", "如何选择机构标识？", "添加或编辑账户，在账户图标下点图标，可按机构名搜索，也可从相册选择。卡面上方会实时预览。"),
        Topic("快速入门", "预算和续费在哪里看？", "统计按月显示预算进度，横滑可看不同分类，点击可管理当月预算。明细在本月显示下次续费，点击可查看订阅日历。"),
        Topic(
            "钱包与账户",
            "怎样读懂净资产圆环？",
            "每个币种单独计算。净资产等于资产减负债，圆环百分比是资产除以资产与负债绝对值之和。例如资产 800、负债 200，净资产为 600，圆环显示 80%。",
        ),
        Topic(
            "钱包与账户",
            "借入、借出与归档",
            "从钱包右上角「新增」选择借入或借出，填写金额和预计归还日期。结清后记录自动归档。点钱包右上角的归档图标查看，移出归档会让记录重新显示在钱包。",
        ),
        Topic("统计与计划", "查看月报和每日流水", "在统计页选月份、年份及支出、收入或结余。月视图点日期，流水会出现在日历下方。年视图按月查看。不同币种分别统计。"),
        Topic(
            "统计与计划",
            "标签统计为什么不能相加？",
            "进入「我的 → 账单管理 → 标签统计」，选月份、收支类型、分类和币种。一笔 30 元的午饭同时标记「工作」和「外卖」，两个标签各计 30 元，顶部汇总只计 30 元。汇总遵循分类的统计设置。",
        ),
        Topic(
            "统计与计划",
            "分类和标签怎么选？",
            "在「设置 → 分类管理」整理收支类别，在「标签管理」维护常用标签。每笔账单选一个分类，点备注旁的标签图标可加多个标签。改动标签模板不会改写旧账单。",
        ),
        Topic("统计与计划", "设置本月预算", "打开「我的 → 预算管理」，选择月份后点「新增」。可以给同一币种设置总预算和分类预算。桌面预算组件读取主币种的月度总预算。"),
        Topic(
            "统计与计划",
            "周期账单、分期与待办",
            "从「我的 → 账单管理」选择周期账单或分期账单。房租等重复开销用周期账单，分多次偿还的款项用分期账单。在「我的 → 账单待办」查看到期项目。",
        ),
        Topic("统计与计划", "管理报销", "在「我的 → 账单管理 → 报销管理」查看待报销项目。收到款项后核对对应的原账单，避免把同一笔报销再次记为普通收入。"),
        Topic(
            "备份与同步",
            "导入微信和支付宝账单",
            "打开「设置 → 数据管理 → 导入」，选择账单文件。核对日期、收支方向和金额对应的列，检查预览中的新增、重复及排除数量，再确认导入。",
        ),
        Topic(
            "备份与同步",
            "换手机前如何备份？",
            "在「设置 → 数据管理」导出完整备份，另存到新手机可读取的位置。导入时先核对预览，覆盖前再备份本机数据。仅导出所选账单不包含完整账户和计划。",
        ),
        Topic(
            "备份与同步",
            "连接 WebDAV",
            "在「设置 → 同步」选择 WebDAV，填写服务器地址和账号密码。建议使用 HTTPS。上传和恢复时会加密保存本机连接配置。历史列表需要服务器支持 PROPFIND，恢复或删除历史文件需要有效的 ETag。",
        ),
        Topic(
            "备份与同步",
            "配置 S3 兼容对象存储",
            "在「设置 → 同步」选择 S3。使用支持路径式寻址的已有存储桶，HTTPS Endpoint 不包含桶路径。填写桶名、Region 和密钥，临时密钥还需会话令牌。测试连接只检查列表，上传和下载另需读写权限。",
        ),
        Topic(
            "备份与同步",
            "加密备份与恢复",
            "云端上传会生成独立备份，单份最多 64 MiB。备份密码为 8–128 位，与登录密码独立，忘记后无法解密。下载后核对预览再确认覆盖，本机应用锁和连接配置保留。可在同步页导出恢复前副本。",
        ),
        Topic(
            "备份与同步",
            "使用共享文件夹",
            "在「设置 → 同步 → 共享文件夹」点「选择文件夹」，授权访问本机或同步盘目录，设置备份密码并点「加密写入新副本」。在另一台设备选择同一目录，刷新后选择要恢复的副本。",
        ),
        Topic(
            "备份与同步",
            "开启自动备份",
            "进入「设置 → 同步 → 自动备份」，选择本地、WebDAV 或 S3。使用云端前先保存连接，WebDAV 自动备份需要 HTTPS。定时上传不会自动把其他设备的数据合并到本机。",
        ),
        Topic(
            "偏好与提醒",
            "收支颜色和金额隐藏",
            "在「设置 → 个性化」修改收支颜色、字体或主币种。点明细右上角的眼睛临时隐藏金额。需要应用锁时，进入「设置 → 数据管理 → 数据保护」。",
        ),
        Topic("偏好与提醒", "收不到到期提醒？", "在「设置 → 通知设置」打开通知和对应提醒项目，再检查手机的系统通知权限、声音和振动。借贷提醒还需填写预计归还日期。"),
        Topic(
            "偏好与提醒",
            "桌面快捷方式和小组件",
            "在「设置 → 其他设置」开启桌面快捷记账，长按应用图标使用。添加组件时若桌面没有响应，请长按桌面空白处，进入小组件列表搜索「青鸾记账」。金额默认隐藏。",
        ),
        Topic(
            "偏好与提醒",
            "微信、支付宝付款后如何记账？",
            "在「设置 → 其他设置」开启「支付后询问记账」，授予通知使用权和发送通知权限。识别到支持的支付通知后，点青鸾的提醒核对金额和分类，确认后才会入账。没有收到支付通知时需手动记账。",
        ),
        Topic("偏好与提醒", "如何检查新版本？", "在「设置 → 关于」点「检测更新」。也可以在「其他设置」打开「自动检查更新」。发现新版本后，仍需你选择下载和安装。"),
        Topic("偏好与提醒", "如何更换头像和昵称？", "在「我的」点头像或昵称，进入个人资料。选择相册或拍照，裁剪后核对预览，再点「保存」。"),
        Topic("偏好与提醒", "关闭删除确认或开启撤销", "打开「设置 → 其他设置」。开启「删除账单免确认」会跳过删除提示。「删除后可撤销」独立控制撤销入口。"),
        Topic(
            "智能记账",
            "一句话记账与票据识别",
            "打开「我的 → AI记账 → 模型与订阅」，按厂商要求配置接口并测试连接。选择一句话记账或票据识别，发送前检查内容，保存前核对日期、币种和金额。厂商可能收取费用。",
        ),
        Topic(
            "智能记账",
            "账本问答与隐私",
            "在 AI记账里打开账本问答，确认发送范围后提问。分析使用所选月及前两个月的同币种汇总，不自动附上备注和票据。可在「设置 → 其他设置」开启「禁用 AI」。",
        ),
    )

@Composable
internal fun GuidePage(back: () -> Unit) {
    val disabled = LocalLedgerPrefs.current[disableAi] == true
    var query by rememberSaveable { mutableStateOf("") }
    var expanded by rememberSaveable { mutableStateOf("") }
    val groups =
        remember(query, disabled) {
            topics
                .filter {
                    (!disabled || it.section != "智能记账") &&
                        (it.section + it.title + it.steps).contains(query.trim(), ignoreCase = true)
                }
                .groupBy { it.section }
        }
    val state = rememberLazyListState()
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        FeatureHeader("使用说明", back)
        OutlinedTextField(
            query,
            {
                query = it
                state.requestScrollToItem(0)
            },
            Modifier.fillMaxWidth().padding(16.dp).testTag("guide-search"),
            singleLine = true,
            shape = RoundedCornerShape(22.dp),
            placeholder = { Text("搜索功能或问题") },
            leadingIcon = { Icon(Icons.Outlined.Search, null) },
            trailingIcon = {
                if (query.isNotEmpty())
                    IconButton({
                        query = ""
                        state.requestScrollToItem(0)
                    }) {
                        Icon(Icons.Outlined.Close, "清空")
                    }
            },
        )
        LazyColumn(
            Modifier.weight(1f),
            state = state,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
        ) {
            if (groups.isEmpty()) item { Empty("没有匹配的说明") }
            groups.forEach { (section, entries) ->
                item(key = section) { SettingsHeading(section) }
                itemsIndexed(entries, key = { _, it -> it.title }) { i, topic ->
                    val active = expanded == topic.title
                    val top = if (i == 0) 20.dp else 5.dp
                    val bottom = if (i == entries.lastIndex) 20.dp else 5.dp
                    Column(
                        Modifier.fillMaxWidth()
                            .padding(top = 3.dp)
                            .background(
                                if (active) colors.secondaryContainer
                                else colors.surfaceContainerLow,
                                RoundedCornerShape(top, top, bottom, bottom),
                            )
                    ) {
                        Row(
                            Modifier.fillMaxWidth()
                                .elasticClickable { expanded = if (active) "" else topic.title }
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                topic.title,
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Icon(
                                if (active) Icons.Outlined.ExpandLess
                                else Icons.Outlined.ExpandMore,
                                if (active) "收起" else "展开",
                            )
                        }
                        AnimatedVisibility(active) {
                            Text(
                                topic.steps,
                                Modifier.padding(start = 16.dp, end = 16.dp, bottom = 18.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSecondaryContainer,
                            )
                        }
                    }
                }
            }
        }
    }
}
