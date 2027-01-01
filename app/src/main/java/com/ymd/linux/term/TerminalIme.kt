package com.ymd.linux.term

import android.content.Context
import android.graphics.Color
import android.text.InputType
import android.view.KeyEvent
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputConnectionWrapper
import android.view.inputmethod.InputMethodManager
import android.widget.EditText

/**
 * 终端专用的"隐形输入框"：专门用来接收系统输入法（中文、英文、表情、退格、回车）。
 *
 * v0.0.1 用的是"对比输入框文字长度"的土办法，中文组合词、删除都会出错；
 * v0.0.4 直接接管 Android 输入法协议（InputConnection）：
 *  - commitText：输入法提交文字 → 原样写进终端
 *  - deleteSurroundingText：按退格 → 发送对应数量的 DEL（0x7f）
 *  - 回车/发送键 → 写入 \r
 * 输入框本身永远保持空内容、完全透明，只负责跟输入法打交道。
 */
class TerminalEditText(ctx: Context) : EditText(ctx) {

    var onText: ((String) -> Unit)? = null
    var onDelete: ((Int) -> Unit)? = null

    init {
        background = null
        setPadding(0, 0, 0, 0)
        isFocusable = true
        isFocusableInTouchMode = true
        isCursorVisible = false
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI or EditorInfo.IME_FLAG_NO_FULLSCREEN
        importantForAutofill = IMPORTANT_FOR_AUTOFILL_NO
        setTextColor(Color.TRANSPARENT)
        textSize = 1f
        showSoftInputOnFocus = true
    }

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection {
        outAttrs.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or
            InputType.TYPE_TEXT_FLAG_MULTI_LINE
        outAttrs.imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI or EditorInfo.IME_FLAG_NO_FULLSCREEN
        val base = super.onCreateInputConnection(outAttrs) ?: BaseInputConnection(this, false)
        return object : InputConnectionWrapper(base, true) {

            override fun commitText(text: CharSequence?, newCursorPosition: Int): Boolean {
                if (!text.isNullOrEmpty()) onText?.invoke(text.toString())
                return true
            }

            // 中文输入法的"正在拼写"阶段直接忽略，等它 commitText 时再一次性发给终端
            override fun setComposingText(text: CharSequence?, newCursorPosition: Int): Boolean = true
            override fun finishComposingText(): Boolean = true

            override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean {
                val n = beforeLength + afterLength
                if (n > 0) onDelete?.invoke(n)
                return true
            }

            override fun deleteSurroundingTextInCodePoints(beforeLength: Int, afterLength: Int): Boolean {
                val n = beforeLength + afterLength
                if (n > 0) onDelete?.invoke(n)
                return true
            }

            override fun sendKeyEvent(event: KeyEvent?): Boolean {
                if (event != null && event.action == KeyEvent.ACTION_DOWN) {
                    when (event.keyCode) {
                        KeyEvent.KEYCODE_DEL -> onDelete?.invoke(1)
                        KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> onText?.invoke("\r")
                        else -> {
                            val c = event.unicodeChar
                            if (c > 0) onText?.invoke(c.toChar().toString())
                        }
                    }
                }
                return true
            }

            override fun performEditorAction(actionCode: Int): Boolean {
                onText?.invoke("\r")
                return true
            }

            override fun getTextBeforeCursor(n: Int, flags: Int): CharSequence = ""
            override fun getTextAfterCursor(n: Int, flags: Int): CharSequence = ""
            override fun getSelectedText(flags: Int): CharSequence = ""
        }
    }

    /** 把输入法文字转成终端字节：换行统一成 \r */
    fun forwardText(s: String, session: TerminalSession) {
        session.write(s.replace("\r\n", "\r").replace("\n", "\r"))
    }
}

/** 唤起 / 收起系统输入法的工具 */
object ImeHelper {
    fun show(v: EditText?) {
        if (v == null) return
        v.requestFocus()
        v.postDelayed({
            try {
                val imm = v.context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                imm.showSoftInput(v, InputMethodManager.SHOW_IMPLICIT)
            } catch (_: Throwable) {
            }
        }, 80)
    }

    fun hide(v: EditText?) {
        if (v == null) return
        try {
            val imm = v.context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.hideSoftInputFromWindow(v.windowToken, 0)
        } catch (_: Throwable) {
        }
        v.clearFocus()
    }
}