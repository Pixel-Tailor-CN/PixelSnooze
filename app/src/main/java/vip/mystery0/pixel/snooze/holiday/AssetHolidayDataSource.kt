package vip.mystery0.pixel.snooze.holiday

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.time.LocalDate

class AssetHolidayDataSource(
    private val context: Context,
    private val assetName: String = "holiday.json"
) : HolidayDataSource {
    override fun loadCalendar(): HolidayCalendar {
        return context.assets.open(assetName).use(::parse)
    }

    companion object {
        fun parse(inputStream: InputStream): HolidayCalendar {
            val json = JSONArray(inputStream.bufferedReader().use { it.readText() })
            return parse(json)
        }

        fun parse(text: String): HolidayCalendar {
            return parse(JSONArray(text))
        }

        private fun parse(json: JSONArray): HolidayCalendar {
            return HolidayCalendar(
                years = buildList {
                    for (index in 0 until json.length()) {
                        val yearJson = json.getJSONObject(index)
                        add(
                            HolidayYear(
                                year = yearJson.getInt("year"),
                                holidays = yearJson.dateSet("holidays"),
                                workdays = yearJson.dateSet("workdays"),
                            )
                        )
                    }
                }.sortedBy { it.year },
            )
        }
    }
}

private fun JSONObject.dateSet(key: String): Set<LocalDate> {
    if (!has(key) || isNull(key)) return emptySet()
    val dates = getJSONArray(key)
    return buildSet {
        for (index in 0 until dates.length()) {
            add(LocalDate.parse(dates.getString(index)))
        }
    }
}
