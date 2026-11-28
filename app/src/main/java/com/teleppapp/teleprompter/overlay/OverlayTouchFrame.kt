package com.teleppapp.teleprompter.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.view.MotionEvent
import android.widget.FrameLayout
import kotlin.math.hypot

/** Nhận cử chỉ hai ngón trên cửa sổ nổi, tọa độ là tọa độ màn hình. */
interface PinchListener {
    fun beginPinch(centerX: Float, centerY: Float, span: Float)
    fun pinchTo(centerX: Float, centerY: Float, span: Float)
    fun endGesture()
}

/**
 * Khung bọc ComposeView. Một ngón: chuyển nguyên cho Compose (cuộn chữ, bấm nút).
 * Hai ngón trở lên: khung giữ cử chỉ, hủy thao tác đang dở bên Compose, rồi
 * kéo (theo trung điểm hai ngón) và phóng to/thu nhỏ (theo khoảng cách hai ngón) cả cửa sổ.
 *
 * Dùng tọa độ màn hình vì cửa sổ di chuyển trong lúc kéo: tọa độ trong view sẽ trôi theo.
 * getRawX(i) cần API 29, nên tự cộng độ lệch cửa sổ (rawX − x của ngón đầu) cho từng ngón.
 */
@SuppressLint("ViewConstructor")
class OverlayTouchFrame(context: Context, private val listener: PinchListener) : FrameLayout(context) {

    private var pinching = false

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_POINTER_DOWN -> if (!pinching && ev.pointerCount >= 2) {
                pinching = true
                // Compose đang xử lý ngón đầu (cuộn, nhấn nút): hủy để không bấm nhầm.
                val cancel = MotionEvent.obtain(ev).apply { action = MotionEvent.ACTION_CANCEL }
                super.dispatchTouchEvent(cancel)
                cancel.recycle()
                val (cx, cy, span) = measure(ev, skipIndex = -1)
                listener.beginPinch(cx, cy, span)
                return true
            }
        }
        if (!pinching) return super.dispatchTouchEvent(ev)

        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> if (ev.pointerCount >= 2) {
                val (cx, cy, span) = measure(ev, skipIndex = -1)
                listener.pinchTo(cx, cy, span)
            }
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_POINTER_UP -> {
                // Số ngón thay đổi: lấy mốc mới từ các ngón còn lại để cửa sổ không nhảy.
                val skip = if (ev.actionMasked == MotionEvent.ACTION_POINTER_UP) ev.actionIndex else -1
                val remaining = ev.pointerCount - if (skip >= 0) 1 else 0
                if (remaining >= 2) {
                    listener.endGesture()
                    val (cx, cy, span) = measure(ev, skip)
                    listener.beginPinch(cx, cy, span)
                } else if (skip >= 0) {
                    // Còn một ngón: kết thúc, ngón còn lại không làm gì tới khi nhấc lên.
                    listener.endGesture()
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> pinching = false
        }
        return true
    }

    /** Trung điểm (tọa độ màn hình) và khoảng cách trung bình tới trung điểm của các ngón. */
    private fun measure(ev: MotionEvent, skipIndex: Int): Triple<Float, Float, Float> {
        val offX = ev.rawX - ev.x
        val offY = ev.rawY - ev.y
        var sx = 0f; var sy = 0f; var n = 0
        for (i in 0 until ev.pointerCount) {
            if (i == skipIndex) continue
            sx += ev.getX(i); sy += ev.getY(i); n++
        }
        val cx = sx / n; val cy = sy / n
        var dev = 0f
        for (i in 0 until ev.pointerCount) {
            if (i == skipIndex) continue
            dev += hypot(ev.getX(i) - cx, ev.getY(i) - cy)
        }
        return Triple(cx + offX, cy + offY, dev / n)
    }
}
