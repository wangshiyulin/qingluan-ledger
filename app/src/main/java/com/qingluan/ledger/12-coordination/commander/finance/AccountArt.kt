package com.qingluan.ledger

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp

internal data class CardFinish(
    val name: String,
    val start: Color,
    val end: Color,
    val mark: Int = 0,
    val ink: Color = Color.White,
) {
    fun brush(pearl: Boolean): Brush =
        SolidColor(lerp(lerp(start, end, .5f), Color.White, if (pearl) .15f else 0f))
}

internal val cardFinishes =
    linkedMapOf(
        "auto" to CardFinish("靛蓝", Color(0xff5164c7), Color(0xff283892)),
        "rose" to CardFinish("朱红", Color(0xffce233f), Color(0xff8c102f)),
        "blue" to CardFinish("海蓝", Color(0xff3385fc), Color(0xff1651bd)),
        "green" to CardFinish("翡翠", Color(0xff28a87a), Color(0xff087044)),
        "midnight" to CardFinish("曜石", Color(0xff383944), Color(0xff0e0e12)),
        "orange" to CardFinish("琥珀", Color(0xffffaa55), Color(0xffbb4d11), ink = Color(0xff241404)),
        "silver" to CardFinish("银霜", Color(0xffd9f4ee), Color(0xffe5dffa), ink = Color(0xff282633)),
        "ivory" to CardFinish("象牙", Color(0xfffff0e7), Color(0xffeeedfc), ink = Color(0xff292431)),
        "visa" to
            CardFinish("Visa", Color(0xff344fef), Color(0xff0d217f), R.drawable.bank_visa_mark),
        "mastercard" to
            CardFinish(
                "Mastercard",
                Color(0xff3d3e4c),
                Color(0xff101119),
                R.drawable.bank_mastercard_mark,
            ),
    )

@Composable
internal fun Movement.finish(): CardFinish {
    if (closed) return cardFinishes.getValue("midnight")
    return cardFinishes[colorKey]
        ?: run {
            val tone =
                categoryTones(colorKey, MaterialTheme.colorScheme, LocalDarkAppearance.current)
                    .accent
            CardFinish("自选", lerp(tone, Color.Black, .25f), lerp(tone, Color.Black, .56f))
        }
}

@Composable
internal fun CardFinish.Mark(modifier: Modifier) {
    if (mark != 0) Image(androidx.compose.ui.res.painterResource(mark), name, modifier)
}

private val originalBankIcons =
    setOf(
        R.drawable.bank_icbc,
        R.drawable.bank_abc,
        R.drawable.bank_ccb,
        R.drawable.bank_boc,
        R.drawable.bank_cmb,
        R.drawable.bank_bocom,
        R.drawable.bank_psbc,
        R.drawable.bank_spdb,
        R.drawable.bank_cib,
        R.drawable.bank_citic,
        R.drawable.bank_cmbc,
        R.drawable.bank_ceb,
        R.drawable.bank_pab,
        R.drawable.bank_cgb,
        R.drawable.bank_alipay,
        R.drawable.bank_wechat,
        R.drawable.bank_visa,
        R.drawable.bank_mastercard,
    )
internal val brandGroups =
    linkedMapOf(
        "境内银行" to
            linkedMapOf(
                "工商银行" to R.drawable.bank_icbc,
                "农业银行" to R.drawable.bank_abc,
                "建设银行" to R.drawable.bank_ccb,
                "中国银行" to R.drawable.bank_boc,
                "招商银行" to R.drawable.bank_cmb,
                "交通银行" to R.drawable.bank_bocom,
                "邮储银行" to R.drawable.bank_psbc,
                "浦发银行" to R.drawable.bank_spdb,
                "兴业银行" to R.drawable.bank_cib,
                "中信银行" to R.drawable.bank_citic,
                "民生银行" to R.drawable.bank_cmbc,
                "光大银行" to R.drawable.bank_ceb,
                "平安银行" to R.drawable.bank_pab,
                "广发银行" to R.drawable.bank_cgb,
                "华夏银行" to R.drawable.acct_hxb_com_cn,
                "北京银行" to R.drawable.acct_bankofbeijing_com_cn,
                "宁波银行" to R.drawable.acct_nbcb_com_cn,
                "江苏银行" to R.drawable.acct_jsbchina_cn,
                "浙商银行" to R.drawable.acct_czbank_com,
                "南京银行" to R.drawable.acct_njcb_com_cn,
                "杭州银行" to R.drawable.acct_hzbank_com_cn,
                "渤海银行" to R.drawable.acct_cbhb_com_cn,
                "上海农商银行" to R.drawable.acct_srcb_com,
            ),
        "支付" to
            linkedMapOf(
                "支付宝" to R.drawable.bank_alipay,
                "微信支付" to R.drawable.bank_wechat,
                "Visa" to R.drawable.bank_visa,
                "Mastercard" to R.drawable.bank_mastercard,
                "PayPal" to R.drawable.acct_paypal_com,
                "Wise" to R.drawable.acct_wise_com,
                "Revolut" to R.drawable.acct_revolut_com,
                "Venmo" to R.drawable.acct_venmo_com,
                "Cash App" to R.drawable.acct_cash_app,
                "American Express" to R.drawable.acct_americanexpress_com,
                "Discover" to R.drawable.acct_discover_com,
                "Payoneer" to R.drawable.acct_payoneer_com,
                "Stripe" to R.drawable.acct_stripe_com,
                "支付宝香港" to R.drawable.acct_alipayhk_com,
                "银联" to R.drawable.acct_unionpayintl_com,
                "支付宝国际" to R.drawable.acct_alipayplus_com,
                "美团" to R.drawable.acct_meituan_com,
                "京东金融" to R.drawable.acct_jr_jd_com,
            ),
        "中国券商" to
            linkedMapOf(
                "中信证券" to R.drawable.acct_citics_com,
                "中信建投" to R.drawable.acct_csc108_com,
                "华泰证券" to R.drawable.acct_htsc_com_cn,
                "国信证券" to R.drawable.acct_guosen_com_cn,
                "东方财富" to R.drawable.acct_eastmoney_com,
                "同花顺" to R.drawable.acct_10jqka_com_cn,
                "雪球" to R.drawable.acct_xueqiu_com,
                "中国银河" to R.drawable.acct_chinastock_com_cn,
                "中金公司" to R.drawable.acct_cicc_com,
                "申万宏源" to R.drawable.acct_swhysc_com,
                "国金证券" to R.drawable.acct_gjzq_com_cn,
                "光大证券" to R.drawable.acct_ebscn_com,
                "兴业证券" to R.drawable.acct_xyzq_com_cn,
                "平安证券" to R.drawable.acct_stock_pingan_com,
                "东方证券" to R.drawable.acct_dfzq_com_cn,
                "中泰证券" to R.drawable.acct_zts_com_cn,
                "长江证券" to R.drawable.acct_95579_com,
                "华宝证券" to R.drawable.acct_cnhbstock_com,
                "财通证券" to R.drawable.acct_ctsec_com,
            ),
        "港美券商" to
            linkedMapOf(
                "富途牛牛" to R.drawable.acct_futunn_com,
                "老虎证券" to R.drawable.acct_itiger_com,
                "长桥证券" to R.drawable.acct_longbridge_com,
                "盈透证券 IBKR" to R.drawable.acct_interactivebrokers_com,
                "嘉信理财 Schwab" to R.drawable.acct_schwab_com,
                "富达 Fidelity" to R.drawable.acct_fidelity_com,
                "Robinhood" to R.drawable.acct_robinhood_com,
                "Webull" to R.drawable.acct_webull_com,
                "Vanguard" to R.drawable.acct_vanguard_com,
                "E*TRADE" to R.drawable.acct_etrade_com,
                "Moomoo" to R.drawable.acct_moomoo_com,
                "SoFi" to R.drawable.acct_sofi_com,
                "Firstrade" to R.drawable.acct_firstrade_com,
                "华盛通" to R.drawable.acct_vbkr_com,
                "耀才证券" to R.drawable.acct_bsgroup_com_hk,
                "TradeStation" to R.drawable.acct_tradestation_com,
                "tastytrade" to R.drawable.acct_tastytrade_com,
                "eToro" to R.drawable.acct_etoro_com,
                "Trading 212" to R.drawable.acct_trading212_com,
                "摩根士丹利" to R.drawable.acct_morganstanley_com,
                "美林证券" to R.drawable.acct_ml_com,
                "Interactive Investor" to R.drawable.acct_ii_co_uk,
            ),
        "数字资产" to
            linkedMapOf(
                "欧易 OKX" to R.drawable.acct_okx_com,
                "币安 Binance" to R.drawable.acct_binance_com,
                "Coinbase" to R.drawable.acct_coinbase_com,
                "Bybit" to R.drawable.acct_bybit_com,
                "Kraken" to R.drawable.acct_kraken_com,
                "Bitget" to R.drawable.acct_bitget_com,
                "Gate" to R.drawable.acct_gate_com,
                "KuCoin" to R.drawable.acct_kucoin_com,
                "火币 HTX" to R.drawable.acct_htx_com,
                "Crypto.com" to R.drawable.acct_crypto_com,
                "MetaMask" to R.drawable.acct_metamask_io,
                "Trust Wallet" to R.drawable.acct_trustwallet_com,
                "Phantom" to R.drawable.acct_phantom_com,
                "Ledger" to R.drawable.acct_ledger_com,
                "OneKey" to R.drawable.acct_onekey_so,
                "TokenPocket" to R.drawable.acct_tokenpocket_pro,
                "imToken" to R.drawable.acct_token_im,
                "MEXC" to R.drawable.acct_mexc_com,
                "Bitfinex" to R.drawable.acct_bitfinex_com,
                "Gemini Exchange" to R.drawable.acct_gemini_com,
                "Bitstamp" to R.drawable.acct_bitstamp_net,
                "Uniswap" to R.drawable.acct_uniswap_org,
                "BitMEX" to R.drawable.acct_bitmex_com,
                "冷钱包 Trezor" to R.drawable.acct_trezor_io,
            ),
        "境外银行" to
            linkedMapOf(
                "汇丰银行 HSBC" to R.drawable.acct_hsbc_com_hk,
                "恒生银行" to R.drawable.acct_hangseng_com,
                "中银香港" to R.drawable.acct_bochk_com,
                "渣打银行" to R.drawable.acct_sc_com,
                "众安银行 ZA" to R.drawable.acct_bank_za_group,
                "东亚银行" to R.drawable.acct_hkbea_com,
                "星展银行 DBS" to R.drawable.acct_dbs_com,
                "华侨银行 OCBC" to R.drawable.acct_ocbc_com,
                "大华银行 UOB" to R.drawable.acct_uob_com_sg,
                "美国银行 BofA" to R.drawable.acct_bankofamerica_com,
                "大通银行 Chase" to R.drawable.acct_chase_com,
                "花旗银行 Citi" to R.drawable.acct_citi_com,
                "富国银行 Wells Fargo" to R.drawable.acct_wellsfargo_com,
                "Capital One" to R.drawable.acct_capitalone_com,
                "US Bank" to R.drawable.acct_usbank_com,
                "高盛 Goldman Sachs" to R.drawable.acct_goldmansachs_com,
                "Barclays" to R.drawable.acct_barclays_co_uk,
                "TD Bank" to R.drawable.acct_td_com,
                "RBC" to R.drawable.acct_rbcroyalbank_com,
                "Monzo" to R.drawable.acct_monzo_com,
                "N26" to R.drawable.acct_n26_com,
                "Ally" to R.drawable.acct_ally_com,
                "华美银行" to R.drawable.acct_eastwestbank_com,
            ),
        "基金理财" to
            linkedMapOf(
                "天天基金" to R.drawable.acct_fund_eastmoney_com,
                "蚂蚁财富" to R.drawable.acct_antfortune_com,
                "且慢" to R.drawable.acct_qieman_com,
                "华夏基金" to R.drawable.acct_chinaamc_com,
                "易方达基金" to R.drawable.acct_efunds_com_cn,
                "南方基金" to R.drawable.acct_nffund_com,
                "博时基金" to R.drawable.acct_bosera_com,
                "嘉实基金" to R.drawable.acct_jsfund_cn,
                "广发基金" to R.drawable.acct_gffunds_com_cn,
            ),
    )
internal val banks = brandGroups.values.flatMap { it.entries }.associate { it.toPair() }

@Composable
internal fun AccountMark(a: Movement, dye: Color) {
    val data = a.badge
    val bitmap =
        remember(data) {
            if (data.startsWith("img:") && data.length <= 24000)
                runCatching {
                    val bytes = Base64.decode(data.drop(4), Base64.NO_WRAP)
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                    require(opts.outWidth in 1..128 && opts.outHeight in 1..128)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                }
                    .getOrNull()
            else null
        }
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(dye.copy(.16f)),
        contentAlignment = Alignment.Center,
    ) {
        when {
            bitmap != null ->
                Image(bitmap, "自选图标", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            data in banks ->
                Image(
                    androidx.compose.ui.res.painterResource(banks.getValue(data)),
                    data,
                    Modifier.fillMaxSize()
                        .background(Color.White)
                        .padding(if (banks.getValue(data) in originalBankIcons) 0.dp else 4.dp),
                    contentScale = ContentScale.Fit,
                )
            else -> Icon(icon(a.iconKey), null, Modifier.size(21.dp), tint = dye)
        }
    }
}
