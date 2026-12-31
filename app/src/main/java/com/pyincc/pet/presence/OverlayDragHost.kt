package com.pyincc.pet.presence

import android.content.Context
import android.view.MotionEvent
import android.widget.FrameLayout
import kotlin.math.abs

/**
 * Khung bọc Pet ngoài Home để chạm giữ rồi kéo Pet đi chỗ khác (chủ dự án 14/12/2026:
 * "chạm giữ có thể dịch chuyển pet, nhiều khi pet nằm vướng chỗ").
 * Renderer báo chạm giữ thì gọi [arm]; lần kéo kế tiếp dời cả cửa sổ, không xoay Pet.
 * Kéo khi chưa chạm giữ thì vẫn để renderer xử lý (Pet 3D xoay, Pet 2D quay mặt).
 * Dùng dispatchTouchEvent vì WebView có thể chặn onInterceptTouchEvent của khung cha.
 */
internal class OverlayDragHost(context: Context) : FrameLayout(context) {
    var onDragBy: (dx: Int, dy: Int) -> Unit = { _, _ -> }
    var onDragEnd: (moved: Boolean) -> Unit = {}

    private var armed = false
    private var dragging = false
    private var moved = false
    private var lastX = 0f
    private var lastY = 0f

    /** Gọi trên main thread khi renderer nhận chạm giữ. */
    fun arm() {
        armed = true
        dragging = false
        moved = false
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                armed = false; dragging = false; moved = false
                lastX = ev.rawX; lastY = ev.rawY
            }
            MotionEvent.ACTION_MOVE -> {
                if (dragging) {
                    val dx = ev.rawX - lastX
                    val dy = ev.rawY - lastY
                    lastX = ev.rawX; lastY = ev.rawY
                    if (abs(dx) >= 1f || abs(dy) >= 1f) {
                        moved = true
                        onDragBy(dx.toInt(), dy.toInt())
                    }
                    return true
                }
                if (armed) {
                    dragging = true
                    lastX = ev.rawX; lastY = ev.rawY
                    // Renderer thôi theo ngón tay: không xoay, không tính là chạm.
                    val cancel = MotionEvent.obtain(ev).apply { action = MotionEvent.ACTION_CANCEL }
                    super.dispatchTouchEvent(cancel)
                    cancel.recycle()
                    return true
                }
                lastX = ev.rawX; lastY = ev.rawY
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (dragging) {
                    dragging = false; armed = false
                    onDragEnd(moved)
                    return true
                }
                if (armed) {
                    armed = false
                    val handled = super.dispatchTouchEvent(ev)
                    onDragEnd(false)
                    return handled
                }
            }
        }
        return super.dispatchTouchEvent(ev)
    }
}
