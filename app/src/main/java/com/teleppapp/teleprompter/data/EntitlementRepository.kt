package com.teleppapp.teleprompter.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Mọi chỗ kiểm tra quyền Pro đi qua đây. MVP chưa có paywall/quảng cáo nên luôn `isPro = false`.
 * Giai đoạn sau: nguồn sự thật là Play Billing (queryPurchasesAsync + xác minh phía server).
 */
@Singleton
class EntitlementRepository @Inject constructor() {
    private val _isPro = MutableStateFlow(false)
    val isPro: StateFlow<Boolean> = _isPro
}
