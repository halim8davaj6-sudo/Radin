package com.radin.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract.Contacts
import org.json.JSONArray

object OfflineGrammar {

    private const val WORDS =
        "سلام ساعت چند است الان تاریخ امروز چندم چه روز چراغ قوه فلش روشن خاموش کن " +
        "تایمر آلارم بیدارم زنگ بزن تماس بگیر شماره به با را رو برای " +
        "دقیقه ثانیه نیم ربع و صبح ظهر بعد از عصر شب باز برنامه " +
        "تلگرام واتساپ اینستاگرام کروم یوتیوب نقشه دوربین تنظیمات گالری ماشین حساب " +
        "صفر یک دو سه چهار پنج شش هفت هشت نه ده یازده دوازده سیزده چهارده " +
        "پانزده شانزده هفده هجده نوزده بیست سی چهل پنجاه"

    private val persian = Regex("[آ-ی]+")

    fun build(context: Context): String {
        val words = WORDS.split(" ").filter { it.isNotBlank() }.toMutableSet()
        if (context.checkSelfPermission(Manifest.permission.READ_CONTACTS)
            == PackageManager.PERMISSION_GRANTED
        ) {
            context.contentResolver.query(
                Contacts.CONTENT_URI, arrayOf(Contacts.DISPLAY_NAME), null, null, null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val name = cursor.getString(0) ?: continue
                    val clean = name.replace('ي', 'ی').replace('ك', 'ک')
                    persian.findAll(clean).forEach { words.add(it.value) }
                }
            }
        }
        // کل فهرست به صورت یک عبارت، تا کلمه‌ها با هر ترتیبی شنیده شوند
        return JSONArray(listOf(words.joinToString(" "))).toString()
    }
}
