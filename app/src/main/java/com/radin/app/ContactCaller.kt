package com.radin.app

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone

object ContactCaller {

    private val extraWords = setOf(
        "به", "با", "را", "رو", "برای", "زنگ", "بزن", "تماس", "بگیر", "شماره",
        "لطفا", "لطفاً", "آقا", "آقای", "خانم", "و"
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

        val numbers = linkedMapOf<String, String>()
        val scores = mutableMapOf<String, Int>()
        context.contentResolver.query(
            Phone.CONTENT_URI,
            arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER),
            null, null, null
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val name = cursor.getString(0) ?: continue
                val number = cursor.getString(1) ?: continue
                val full = clean(name)
                val parts = full.split(" ")
                var score = 0
                for (w in words) {
                    if (w in parts) score += 2
                    else if (w.length >= 3 && full.contains(w)) score += 1
                }
                if (score > 0) {
                    numbers.putIfAbsent(name, number)
                    scores[name] = score
                }
            }
        }

        val best = scores.values.maxOrNull()
            ?: return "مخاطبی به اسم «${words.joinToString(" ")}» پیدا نکردم"
        val names = numbers.keys.filter { scores[it] == best }

        if (names.size == 1) {
            dial(context, numbers.getValue(names[0]))
            return "شماره‌گیر برای ${names[0]} باز شد"
        }
        AlertDialog.Builder(context)
            .setTitle("کدام مخاطب؟")
            .setItems(names.toTypedArray()) { _, i -> dial(context, numbers.getValue(names[i])) }
            .setNegativeButton("لغو", null)
            .show()
        return "چند مخاطب پیدا شد، یکی را انتخاب کن"
    }

    private fun dial(context: Context, number: String) {
        context.startActivity(
            Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null))
        )
    }

    private fun clean(s: String): String =
        s.replace('ي', 'ی').replace('ك', 'ک').replace('\u200c', ' ').trim().lowercase()
}
