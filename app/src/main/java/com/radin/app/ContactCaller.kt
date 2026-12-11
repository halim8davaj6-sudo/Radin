package com.radin.app

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone

object ContactCaller {

    private val extraWords = setOf(
        "به", "با", "را", "رو", "زنگ", "بزن", "تماس", "بگیر", "شماره", "لطفا", "لطفاً"
    )

    fun call(context: Context, text: String): String {
        val words = clean(text).split(" ").filter { it.isNotBlank() && it !in extraWords }
        if (words.isEmpty()) return "به چه کسی زنگ بزنم؟"

        if (context.checkSelfPermission(Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            (context as Activity).requestPermissions(
                arrayOf(Manifest.permission.READ_CONTACTS), 2
            )
            return "اجازهٔ مخاطبین را بده و دوباره بگو"
        }

        val found = linkedMapOf<String, String>()
        context.contentResolver.query(
            Phone.CONTENT_URI,
            arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER),
            null, null, null
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val name = cursor.getString(0) ?: continue
                val number = cursor.getString(1) ?: continue
                if (words.all { clean(name).contains(it) }) found.putIfAbsent(name, number)
            }
        }

        val wanted = words.joinToString(" ")
        val exact = found.keys.firstOrNull { clean(it) == wanted }
        val name = exact ?: found.keys.singleOrNull()
        if (name == null) {
            return if (found.isEmpty()) "مخاطبی به اسم «$wanted» پیدا نکردم"
            else "چند مخاطب پیدا شد، اسم کامل را بگو: " +
                found.keys.take(5).joinToString("، ")
        }
        val uri = Uri.fromParts("tel", found.getValue(name), null)
        context.startActivity(Intent(Intent.ACTION_DIAL, uri))
        return "شماره‌گیر برای $name باز شد"
    }

    private fun clean(s: String): String =
        s.replace('ي', 'ی').replace('ك', 'ک').replace('\u200c', ' ').trim().lowercase()
}
