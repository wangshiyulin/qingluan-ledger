# 原子 API 索引

每个文件是一个独立原子。调用者从分子层或协调层传入数据和回调。以下链接直接打开实现。完整的币种表和图标表单独保留，避免为了行数拆散映射。

| 源码 | 入口 | 输入、输出与边界 |
| --- | --- | --- |
| [AiProviders](../14-atoms/ai/AiProviders.kt) | `AiProfile、providers` | 模型厂商、接口地址及凭证格式校验。 |
| [AmountInput](../14-atoms/ledger/AmountInput.kt) | `amountAfterKey` | 金额文本、按键、替换状态和币种小数位 → 新文本。非法按键返回 null，保留原编辑状态。 |
| [BillModels](../14-atoms/ledger/BillModels.kt) | `Entry、Category、Entry.date、DateSpan` | 账单、分类及本地日期范围。日期范围左闭右开。金额为最小货币单位。 |
| [Currencies](../14-atoms/ledger/Currencies.kt) | `Currencies.get、contains、all、currencyFlag、currencyLabel` | 币种代码 → 名称及精度。本地 ISO 表，查找前校验代码。 |
| [EntryTime](../14-atoms/ledger/EntryTime.kt) | `resolveEntryTime` | 原时间、日期、时间与编辑标记 → 时间戳。未改日期的编辑保留原时间。 |
| [Experience](../14-atoms/ledger/Experience.kt) | `Experience.decode、json、LocalExperience` | 个人显示偏好与 JSON 互转。缺失字段回退默认值。 |
| [LocalProfile](../14-atoms/ledger/LocalProfile.kt) | `LocalProfile` | 昵称和头像修订号，供界面观察。 |
| [Movement](../14-atoms/ledger/Movement.kt) | `Movement.read、json` | 账户及关联流水记录与 JSON 互转。跨币转账保留双边金额。 |
| [SyncId](../14-atoms/ledger/SyncId.kt) | `readSyncId、stableSyncId` | 校验 UUID，为旧记录生成可重复的标识。输入不合法抛出异常。 |
| [AppFonts](../14-atoms/platform/AppFonts.kt) | `FontFiles、normalizeFontSize、systemFontFamily` | 导入及清理私有字体文件，规范字号。文件操作在 IO 线程执行。 |
| [AppLog](../14-atoms/platform/AppLog.kt) | `AppLog.record、read、clear` | 本地保留最近 100 条操作和异常类型。仅记录白名单标签，不记录异常消息。 |
| [Authentication](../14-atoms/platform/Authentication.kt) | `rememberAuthenticate` | 请求系统身份验证，回调返回结果。取消或系统不可用时返回 false。 |
| [AvatarImage](../14-atoms/platform/AvatarImage.kt) | `decodeAvatar、avatarCrop、commitAvatar` | 图片 URI → 纠正方向和裁剪的位图，原子写入本地头像。 |
| [BackupKeys](../14-atoms/platform/BackupKeys.kt) | `sealPassword、unseal` | 使用 Android Keystore 保护定时备份密码，仅限本机。调用者负责清理明文字符数组。 |
| [ImagePicker](../14-atoms/platform/ImagePicker.kt) | `rememberImagePicker` | 系统选择器 → 图片 URI 或失败回调。 |
| [PreferenceStore](../14-atoms/platform/PreferenceStore.kt) | `Context.preferences` | 应用级 DataStore 入口，保持原来的文件名。 |
| [ReceiptImages](../14-atoms/platform/ReceiptImages.kt) | `ReceiptImages.validate、decode、encode` | 票据字符串与图像列表互转，限制数量、大小和图像格式。 |
| [WebDavConfig](../14-atoms/platform/WebDavConfig.kt) | `WebDavConfig.collection、file` | 校验地址和凭据并生成 URL。拒绝内嵌凭据、查询参数和片段。 |
| [ExactLong](../14-atoms/transfer/ExactLong.kt) | `exactLong` | JSON 数字字段 → 精确 Long，拒绝字符串、小数截断及溢出。 |
| [TransferJson](../14-atoms/transfer/TransferJson.kt) | `validateTransferJson、backupByteLimit` | 严格检查 JSON 深度、重复字段和容量。传输上限 64 MiB。 |
| [CategoryIcons](../14-atoms/ui/CategoryIcons.kt) | `CategoryIcons.labels、vector` | 分类键 → 标签和矢量图，未知键使用通用图标。 |
| [CompactNoteField](../14-atoms/ui/CompactNoteField.kt) | `CompactNoteField` | 备注输入及尾部操作。内容变化由回调上报。 |
| [ConnectedRole](../14-atoms/ui/ConnectedRole.kt) | `ConnectedRole` | 连排控件的主、次及第三种配色角色。 |
| [DialogSizing](../14-atoms/ui/DialogSizing.kt) | `dialogContentMaxHeight` | 当前可用窗口 → 弹窗内容高度上限。 |
| [Empty](../14-atoms/ui/Empty.kt) | `Empty` | 根据提示文本绘制空状态。 |
| [SearchDismiss](../14-atoms/ui/SearchDismiss.kt) | `onBlankTap`、`clearFocusOnBlankTap` | 点空白收起搜索或清除焦点。 |
| [SettingsGroup](../14-atoms/ui/SettingsGroup.kt) | `SettingsGroup、SettingsHeading、settingsItemShape` | 统一设置分组、圆角和标题。 |
| [StartupTransition](../14-atoms/ui/StartupTransition.kt) | `animateStartupExit` | 启动视图与动画开关 → 退出动画，结束或取消后清理视图。 |
| [SyncCard](../14-atoms/ui/SyncCard.kt) | `SyncCard` | 标题和内容插槽 → 统一容器，内部不执行同步。 |
| [TransientSnackbar](../14-atoms/ui/TransientSnackbar.kt) | `showTransientSnackbar` | 短时提示及操作回调，按协程生命周期取消。 |
