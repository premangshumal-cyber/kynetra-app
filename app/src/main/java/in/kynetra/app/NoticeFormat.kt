package `in`.kynetra.app

import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

internal object NoticeFormat {
 fun days(closes: String, today: LocalDate = LocalDate.now(ZoneId.of("Asia/Kolkata"))): Long? =
  runCatching { ChronoUnit.DAYS.between(today, LocalDate.parse(closes)) }.getOrNull()
 fun deadline(status: String, closes: String, today: LocalDate = LocalDate.now(ZoneId.of("Asia/Kolkata"))): String {
  val days = days(closes, today)
  return when {
   status == "archived" || (days != null && days < 0) -> "Closed"
   status == "upcoming" -> "Upcoming"
   days == null -> "Deadline not stated"
   days == 0L -> "Closes today"
   days == 1L -> "1 day left"
   else -> "$days days left"
  }
 }
}
