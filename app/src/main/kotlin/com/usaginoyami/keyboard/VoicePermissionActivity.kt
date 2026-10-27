package com.usaginoyami.keyboard

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Bundle

/**
 * Um teclado não pode pedir permissão sozinho: esta tela transparente pede o microfone
 * e some. O resultado volta para o teclado por [onResult].
 */
class VoicePermissionActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            finishWith(true)
        } else if (savedInstanceState == null) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        finishWith(grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED)
    }

    private fun finishWith(granted: Boolean) {
        onResult?.invoke(granted)
        finish()
    }

    companion object {
        @Volatile var onResult: ((Boolean) -> Unit)? = null
    }
}
