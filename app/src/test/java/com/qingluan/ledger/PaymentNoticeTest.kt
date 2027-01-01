package com.qingluan.ledger

import org.junit.Assert.*
import org.junit.Test

class PaymentNoticeTest {
    private val wechat = "com.tencent.mm"
    private val alipay = "com.eg.android.AlipayGphone"

    @Test
    fun validRmb() {
        assertEquals(1150L, paymentCents(wechat, "微信支付", "支付成功，付款金额：￥11.50"))
        assertEquals(869901L, paymentCents(alipay, "付款成功", "已支付8,699.01元"))
    }

    @Test
    fun rejectUncertain() {
        for (text in
            listOf(
                "收到退款10元",
                "付款成功，余额为¥5",
                "已支付3元，优惠1元",
                "已支付1.234元",
                "已支付-9元",
                "已支付0元",
                "已支付9美元",
                "支付失败 5元",
                "已支付***",
                "已支付 ¥12.342",
            )) {
            assertNull(text, paymentCents(wechat, "微信支付", text))
        }
        assertNull(paymentCents("other", "微信支付", "已支付5元"))
        assertNull(paymentCents(wechat, "张三", "已支付5元"))
    }
}
