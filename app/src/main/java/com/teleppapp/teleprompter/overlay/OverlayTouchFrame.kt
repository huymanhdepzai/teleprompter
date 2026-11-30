package com.teleppapp.teleprompter.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.FrameLayout
import kotlin.math.hypot

/** Nhận cử chỉ kéo một ngón và hai ngón trên cửa sổ nổi, tọa độ là tọa độ màn hình. */
interface WindowGestureListener {
    /** Một ngón vừa kéo đi [dx], [dy]: cửa sổ có được nhận cú kéo này không. */
    fun canDragWindow(dx: Float, dy: Float): Boolean
    fun beginMove(rawX: Float, rawY: Float)
    fun moveTo(rawX: Float, rawY: Float)
    /** Ngón đang đặt vào góc đổi kích thước (Compose báo ngay lúc chạm xuống). */
    val isResizing: Boolean
    fun beginResize(rawX: Float, rawY: Float)
    fun resizeTo(rawX: Float, rawY: Float)
    fun beginPinch(centerX: Float, centerY: Float, span: Float)
    fun pinchTo(centerX: Float, centerY: Float, span: Float)
    fun endGesture()
}

/**
 * Khung bọc ComposeView. Một ngón: chạm thì chuyển cho Compose (bấm nút, chạm đúp);
 * kéo quá ngưỡng thì khung giữ cử chỉ và di chuyển cả cửa sổ, bắt đầu từ bất kỳ đâu.
 * Hai ngón trở lên: khung giữ cử chỉ, hủy thao tác đang dở bên Compose, rồi
 * kéo (theo trung điểm hai ngón) và phóng to/thu nhỏ (theo khoảng cách hai ngón) cả cửa sổ.
 *
 * Dùng tọa độ màn hình vì cửa sổ di chuyển trong lúc kéo: tọa độ trong view sẽ trôi theo.
 * getRawX(i) cần API 29, nên tự cộng độ lệch cửa sổ (rawX − x của ngón đầu) cho từng ngón.
 */
@SuppressLint("ViewConstructor")
class OverlayTouchFrame(context: Context, private val listener: WindowGestureListener) : FrameLayout(context) {

    private var pinching = false
    private var dragging = false
    private var resizingWindow = false
    /** Cú chạm này không còn xét kéo cửa sổ nữa (đang đổi kích thước, hoặc nội dung tự cuộn). */
    private var dragDecided = false
    private var downRawX = 0f
    private var downRawY = 0f
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

    /** Hủy thao tác đang dở bên Compose (nhấn nút, chạm đúp) để không bấm nhầm. */
    private fun cancelChildren(ev: MotionEvent) {
        val cancel = MotionEvent.obtain(ev).apply { action = MotionEvent.ACTION_CANCEL }
        super.dispatchTouchEvent(cancel)
        cancel.recycle()
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_POINTER_DOWN -> if (!pinching && ev.pointerCount >= 2) {
                pinching = true
                if (dragging || resizingWindow) {
                    dragging = false
                    resizingWindow = false
                    listener.endGesture()
                } else {
                    cancelChildren(ev)
                }
                val (cx, cy, span) = measure(ev, skipIndex = -1)
                listener.beginPinch(cx, cy, span)
                return true
            }
        }
        if (!pinching) return oneFinger(ev)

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

    private fun oneFinger(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                dragging = false
                resizingWindow = false
                dragDecided = false
                downRawX = ev.rawX
                downRawY = ev.rawY
                super.dispatchTouchEvent(ev)
                return true   // giữ chuỗi cử chỉ kể cả khi chạm vào chỗ không có gì
            }
            MotionEvent.ACTION_MOVE -> {
                if (dragging) {
                    listener.moveTo(ev.rawX, ev.rawY)
                    return true
                }
                if (resizingWindow) {
                    listener.resizeTo(ev.rawX, ev.rawY)
                    return true
                }
                // Đổi kích thước: khung tự theo ngón tay. Để Compose theo thì nó hủy cú kéo ngay khi cửa sổ đổi cỡ.
                if (!dragDecided && listener.isResizing) {
                    dragDecided = true
                    resizingWindow = true
                    cancelChildren(ev)
                    listener.beginResize(downRawX, downRawY)
                    listener.resizeTo(ev.rawX, ev.rawY)
                    return true
                }
                val dx = ev.rawX - downRawX
                val dy = ev.rawY - downRawY
                if (!dragDecided && hypot(dx, dy) > touchSlop) {
                    dragDecided = true
                    if (listener.canDragWindow(dx, dy)) {
                        dragging = true
                        cancelChildren(ev)
                        // Lấy mốc tại chỗ hiện tại để cửa sổ không giật một đoạn bằng ngưỡng kéo.
                        listener.beginMove(ev.rawX, ev.rawY)
                        return true
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> if (dragging || resizingWindow) {
                dragging = false
                resizingWindow = false
                listener.endGesture()
                return true
            }
        }
        return super.dispatchTouchEvent(ev)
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
