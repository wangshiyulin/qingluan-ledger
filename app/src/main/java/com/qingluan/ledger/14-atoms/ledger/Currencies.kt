package com.qingluan.ledger

import java.util.Locale

data class CurrencyUnit(val code: String, val name: String, val digits: Int)

/**
 * Bundled ISO 4217 active list from SIX, published 2026-09-17 (178 distinct codes). Source:
 * https://www.six-group.com/dam/download/financial-information/data-center/iso-currrency/lists/list-one.xml
 * Names use the device locale where supported; the published English name is the fallback. No
 * network lookup. N.A. minor units (metals, fund and testing codes) explicitly use two decimal
 * places.
 */
object Currencies {
    val digitalCodes = listOf("USDT", "USDC", "BTC", "ETH", "SOL", "BNB")
    val all: List<CurrencyUnit> =
        listOf(
            unit("AED", "UAE Dirham", 2),
            unit("AFN", "Afghani", 2),
            unit("ALL", "Lek", 2),
            unit("AMD", "Armenian Dram", 2),
            unit("AOA", "Kwanza", 2),
            unit("ARS", "Argentine Peso", 2),
            unit("AUD", "Australian Dollar", 2),
            unit("AWG", "Aruban Florin", 2),
            unit("AZN", "Azerbaijan Manat", 2),
            unit("BAM", "Convertible Mark", 2),
            unit("BBD", "Barbados Dollar", 2),
            unit("BDT", "Taka", 2),
            unit("BHD", "Bahraini Dinar", 3),
            unit("BIF", "Burundi Franc", 0),
            unit("BMD", "Bermudian Dollar", 2),
            unit("BND", "Brunei Dollar", 2),
            unit("BOB", "Boliviano", 2),
            unit("BOV", "Mvdol", 2),
            unit("BRL", "Brazilian Real", 2),
            unit("BSD", "Bahamian Dollar", 2),
            unit("BTN", "Ngultrum", 2),
            unit("BWP", "Pula", 2),
            unit("BYN", "Belarusian Ruble", 2),
            unit("BZD", "Belize Dollar", 2),
            unit("CAD", "Canadian Dollar", 2),
            unit("CDF", "Congolese Franc", 2),
            unit("CHE", "WIR Euro", 2),
            unit("CHF", "Swiss Franc", 2),
            unit("CHW", "WIR Franc", 2),
            unit("CLF", "Unidad de Fomento", 4),
            unit("CLP", "Chilean Peso", 0),
            unit("CNY", "Yuan Renminbi", 2),
            unit("COP", "Colombian Peso", 2),
            unit("COU", "Unidad de Valor Real", 2),
            unit("CRC", "Costa Rican Colon", 2),
            unit("CUP", "Cuban Peso", 2),
            unit("CVE", "Cabo Verde Escudo", 2),
            unit("CZK", "Czech Koruna", 2),
            unit("DJF", "Djibouti Franc", 0),
            unit("DKK", "Danish Krone", 2),
            unit("DOP", "Dominican Peso", 2),
            unit("DZD", "Algerian Dinar", 2),
            unit("EGP", "Egyptian Pound", 2),
            unit("ERN", "Nakfa", 2),
            unit("ETB", "Ethiopian Birr", 2),
            unit("EUR", "Euro", 2),
            unit("FJD", "Fiji Dollar", 2),
            unit("FKP", "Falkland Islands Pound", 2),
            unit("GBP", "Pound Sterling", 2),
            unit("GEL", "Lari", 2),
            unit("GHS", "Ghana Cedi", 2),
            unit("GIP", "Gibraltar Pound", 2),
            unit("GMD", "Dalasi", 2),
            unit("GNF", "Guinean Franc", 0),
            unit("GTQ", "Quetzal", 2),
            unit("GYD", "Guyana Dollar", 2),
            unit("HKD", "Hong Kong Dollar", 2),
            unit("HNL", "Lempira", 2),
            unit("HTG", "Gourde", 2),
            unit("HUF", "Forint", 2),
            unit("IDR", "Rupiah", 2),
            unit("ILS", "New Israeli Sheqel", 2),
            unit("INR", "Indian Rupee", 2),
            unit("IQD", "Iraqi Dinar", 3),
            unit("IRR", "Iranian Rial", 2),
            unit("ISK", "Iceland Krona", 0),
            unit("JMD", "Jamaican Dollar", 2),
            unit("JOD", "Jordanian Dinar", 3),
            unit("JPY", "Yen", 0),
            unit("KES", "Kenyan Shilling", 2),
            unit("KGS", "Som", 2),
            unit("KHR", "Riel", 2),
            unit("KMF", "Comorian Franc ", 0),
            unit("KPW", "North Korean Won", 2),
            unit("KRW", "Won", 0),
            unit("KWD", "Kuwaiti Dinar", 3),
            unit("KYD", "Cayman Islands Dollar", 2),
            unit("KZT", "Tenge", 2),
            unit("LAK", "Lao Kip", 2),
            unit("LBP", "Lebanese Pound", 2),
            unit("LKR", "Sri Lanka Rupee", 2),
            unit("LRD", "Liberian Dollar", 2),
            unit("LSL", "Loti", 2),
            unit("LYD", "Libyan Dinar", 3),
            unit("MAD", "Moroccan Dirham", 2),
            unit("MDL", "Moldovan Leu", 2),
            unit("MGA", "Malagasy Ariary", 2),
            unit("MKD", "Denar", 2),
            unit("MMK", "Kyat", 2),
            unit("MNT", "Tugrik", 2),
            unit("MOP", "Pataca", 2),
            unit("MRU", "Ouguiya", 2),
            unit("MUR", "Mauritius Rupee", 2),
            unit("MVR", "Rufiyaa", 2),
            unit("MWK", "Malawi Kwacha", 2),
            unit("MXN", "Mexican Peso", 2),
            unit("MXV", "Mexican Unidad de Inversion (UDI)", 2),
            unit("MYR", "Malaysian Ringgit", 2),
            unit("MZN", "Mozambique Metical", 2),
            unit("NAD", "Namibia Dollar", 2),
            unit("NGN", "Naira", 2),
            unit("NIO", "Cordoba Oro", 2),
            unit("NOK", "Norwegian Krone", 2),
            unit("NPR", "Nepalese Rupee", 2),
            unit("NZD", "New Zealand Dollar", 2),
            unit("OMR", "Rial Omani", 3),
            unit("PAB", "Balboa", 2),
            unit("PEN", "Sol", 2),
            unit("PGK", "Kina", 2),
            unit("PHP", "Philippine Peso", 2),
            unit("PKR", "Pakistan Rupee", 2),
            unit("PLN", "Zloty", 2),
            unit("PYG", "Guarani", 0),
            unit("QAR", "Qatari Rial", 2),
            unit("RON", "Romanian Leu", 2),
            unit("RSD", "Serbian Dinar", 2),
            unit("RUB", "Russian Ruble", 2),
            unit("RWF", "Rwanda Franc", 0),
            unit("SAR", "Saudi Riyal", 2),
            unit("SBD", "Solomon Islands Dollar", 2),
            unit("SCR", "Seychelles Rupee", 2),
            unit("SDG", "Sudanese Pound", 2),
            unit("SEK", "Swedish Krona", 2),
            unit("SGD", "Singapore Dollar", 2),
            unit("SHP", "Saint Helena Pound", 2),
            unit("SLE", "Leone", 2),
            unit("SOS", "Somali Shilling", 2),
            unit("SRD", "Surinam Dollar", 2),
            unit("SSP", "South Sudanese Pound", 2),
            unit("STN", "Dobra", 2),
            unit("SVC", "El Salvador Colon", 2),
            unit("SYP", "Syrian Pound", 2),
            unit("SZL", "Lilangeni", 2),
            unit("THB", "Baht", 2),
            unit("TJS", "Somoni", 2),
            unit("TMT", "Turkmenistan New Manat", 2),
            unit("TND", "Tunisian Dinar", 3),
            unit("TOP", "Pa’anga", 2),
            unit("TRY", "Turkish Lira", 2),
            unit("TTD", "Trinidad and Tobago Dollar", 2),
            unit("TWD", "New Taiwan Dollar", 2),
            unit("TZS", "Tanzanian Shilling", 2),
            unit("UAH", "Hryvnia", 2),
            unit("UGX", "Uganda Shilling", 0),
            unit("USD", "US Dollar", 2),
            unit("USN", "US Dollar (Next day)", 2),
            unit("UYI", "Uruguay Peso en Unidades Indexadas (UI)", 0),
            unit("UYU", "Peso Uruguayo", 2),
            unit("UYW", "Unidad Previsional", 4),
            unit("UZS", "Uzbekistan Sum", 2),
            unit("VED", "Bolívar Soberano", 2),
            unit("VES", "Bolívar Soberano", 2),
            unit("VND", "Dong", 0),
            unit("VUV", "Vatu", 0),
            unit("WST", "Tala", 2),
            unit("XAD", "Arab Accounting Dinar", 2),
            unit("XAF", "CFA Franc BEAC", 0),
            unit("XAG", "Silver", 2),
            unit("XAU", "Gold", 2),
            unit("XBA", "Bond Markets Unit European Composite Unit (EURCO)", 2),
            unit("XBB", "Bond Markets Unit European Monetary Unit (E.M.U.-6)", 2),
            unit("XBC", "Bond Markets Unit European Unit of Account 9 (E.U.A.-9)", 2),
            unit("XBD", "Bond Markets Unit European Unit of Account 17 (E.U.A.-17)", 2),
            unit("XCD", "East Caribbean Dollar", 2),
            unit("XCG", "Caribbean Guilder", 2),
            unit("XDR", "SDR (Special Drawing Right)", 2),
            unit("XOF", "CFA Franc BCEAO", 0),
            unit("XPD", "Palladium", 2),
            unit("XPF", "CFP Franc", 0),
            unit("XPT", "Platinum", 2),
            unit("XSU", "Sucre", 2),
            unit("XTS", "Codes specifically reserved for testing purposes", 2),
            unit("XUA", "ADB Unit of Account", 2),
            unit("XXX", "The codes assigned for transactions where no currency is involved", 2),
            unit("YER", "Yemeni Rial", 2),
            unit("ZAR", "Rand", 2),
            unit("ZMW", "Zambian Kwacha", 2),
            unit("ZWG", "Zimbabwe Gold", 2),
            CurrencyUnit("USDT", "泰达币", 6),
            CurrencyUnit("USDC", "美元稳定币", 6),
            CurrencyUnit("BTC", "比特币", 8),
            CurrencyUnit("ETH", "以太币", 8),
            CurrencyUnit("SOL", "索拉纳", 8),
            CurrencyUnit("BNB", "币安币", 8),
        )

    private val byCode = all.associateBy { it.code }

    fun get(code: String): CurrencyUnit = requireNotNull(byCode[code]) { "不支持的币种：$code" }

    fun contains(code: String): Boolean = code in byCode

    private fun unit(code: String, fallbackName: String, digits: Int): CurrencyUnit {
        val name =
            try {
                java.util.Currency.getInstance(code)
                    .getDisplayName(Locale.getDefault())
                    .takeUnless { it == code || it.isBlank() } ?: fallbackName
            } catch (_: IllegalArgumentException) {
                fallbackName
            }
        return CurrencyUnit(code, name, digits)
    }
}

/** Unicode region indicators rendered by the system font; no bundled flag artwork. */
private val currencyRegions =
    mapOf(
        "EUR" to "EU",
        "BOV" to "BO",
        "CHE" to "CH",
        "CHW" to "CH",
        "CLF" to "CL",
        "COU" to "CO",
        "MXV" to "MX",
        "USN" to "US",
        "UYI" to "UY",
        "UYW" to "UY",
    )
private val isoRegions = Locale.getISOCountries().toSet()

fun currencyFlag(code: String): String? {
    // X-prefixed codes include shared currencies, precious metals and accounting units.
    if (code in Currencies.digitalCodes) return null
    if (code.length != 3 || code.any { it !in 'A'..'Z' } || code.startsWith("X")) return null
    val region = currencyRegions[code] ?: code.take(2).takeIf { it in isoRegions } ?: return null
    return buildString { region.forEach { appendCodePoint(0x1F1E6 + (it - 'A')) } }
}

/** Display only: persistence, exports and network signatures keep the unadorned ISO code. */
fun currencyLabel(code: String): String = "${currencyFlag(code) ?: "🌐"} $code"
