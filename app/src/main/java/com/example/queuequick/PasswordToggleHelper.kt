package com.example.queuequick

import android.text.InputType
import android.widget.EditText
import android.widget.ImageView

object PasswordToggleHelper {

    fun attach(toggleButtonId: Int, passwordField: EditText, activity: android.app.Activity) {
        var visible = false
        activity.findViewById<ImageView?>(toggleButtonId)?.setOnClickListener {
            visible = !visible
            if (visible) {
                passwordField.inputType = InputType.TYPE_CLASS_TEXT or
                        InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            } else {
                passwordField.inputType = InputType.TYPE_CLASS_TEXT or
                        InputType.TYPE_TEXT_VARIATION_PASSWORD
            }
            passwordField.setSelection(passwordField.text.length)
        }
    }
}