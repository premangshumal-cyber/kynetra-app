package `in`.kynetra.app
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
class NoticeFormatTest {
 @Test fun inclusiveDeadlinesAndStaleNotices() {
  val today = LocalDate.parse("2026-12-09")
  assertEquals("Closes today", NoticeFormat.deadline("open", "2026-12-09", today))
  assertEquals("1 day left", NoticeFormat.deadline("open", "2026-12-10", today))
  assertEquals("Closed", NoticeFormat.deadline("open", "2026-12-08", today))
  assertEquals("Closed", NoticeFormat.deadline("archived", "2027-01-01", today))
  assertEquals("Upcoming", NoticeFormat.deadline("upcoming", "2027-01-01", today))
  assertEquals("Deadline not stated", NoticeFormat.deadline("open", "", today))
 }
}
