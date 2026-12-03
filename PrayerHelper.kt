package com.tarkiz.app

import com.batoulapps.adhan.CalculationMethod
import com.batoulapps.adhan.Coordinates
import com.batoulapps.adhan.Madhab
import com.batoulapps.adhan.PrayerTimes
import com.batoulapps.adhan.data.DateComponents
import java.util.Calendar
import java.util.Date

object PrayerHelper {
    // ডিফল্ট লোকেশন: যশোর। পরে সেটিংসে পরিবর্তনযোগ্য করা যাবে।
    private const val LAT = 23.1667
    private const val LON = 89.2167

    fun today(): List<Pair<String, Int>> {
        val params = CalculationMethod.KARACHI.parameters
        params.madhab = Madhab.HANAFI
        val t = PrayerTimes(Coordinates(LAT, LON), DateComponents.from(Date()), params)
        return listOf(
            "ফজর" to minutes(t.fajr),
            "যোহর" to minutes(t.dhuhr),
            "আসর" to minutes(t.asr),
            "মাগরিব" to minutes(t.maghrib),
            "এশা" to minutes(t.isha)
        )
    }

    private fun minutes(d: Date): Int {
        val c = Calendar.getInstance()
        c.time = d
        return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
    }
}
