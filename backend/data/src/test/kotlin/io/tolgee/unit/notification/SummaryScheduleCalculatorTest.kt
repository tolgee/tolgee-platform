package io.tolgee.unit.notification

import io.tolgee.model.notifications.SummaryFrequency
import io.tolgee.service.notification.summary.SummaryScheduleCalculator
import io.tolgee.testing.assert
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.ZoneId
import java.util.Date

class SummaryScheduleCalculatorTest {
  private val prague = ZoneId.of("Europe/Prague")

  @Test
  fun `daily summary stays at 8 local time over the DST change`() {
    next(SummaryFrequency.DAILY, prague, "2027-03-27T07:00:00Z").assert.isEqualTo(date("2027-03-28T06:00:00Z"))
    next(SummaryFrequency.DAILY, prague, "2027-10-30T06:00:00Z").assert.isEqualTo(date("2027-10-31T07:00:00Z"))
  }

  @Test
  fun `three times a day goes to the next slot`() {
    next(SummaryFrequency.THREE_TIMES_A_DAY, ZoneId.of("UTC"), "2027-03-01T08:00:00Z")
      .assert
      .isEqualTo(date("2027-03-01T12:00:00Z"))
    next(SummaryFrequency.THREE_TIMES_A_DAY, ZoneId.of("UTC"), "2027-03-01T16:30:00Z")
      .assert
      .isEqualTo(date("2027-03-02T08:00:00Z"))
  }

  @Test
  fun `weekly summary rolls over to the next Monday in the person's zone`() {
    next(
      SummaryFrequency.WEEKLY,
      ZoneId.of("UTC"),
      "2027-03-01T08:00:00Z",
    ).assert.isEqualTo(date("2027-03-08T08:00:00Z"))
    next(SummaryFrequency.WEEKLY, ZoneId.of("Asia/Tokyo"), "2027-03-07T12:00:00Z")
      .assert
      .isEqualTo(date("2027-03-07T23:00:00Z"))
  }

  @Test
  fun `off has no next time`() {
    next(SummaryFrequency.OFF, prague, "2027-03-01T08:00:00Z").assert.isNull()
  }

  private fun next(
    frequency: SummaryFrequency,
    zone: ZoneId,
    after: String,
  ) = SummaryScheduleCalculator.next(frequency, zone, date(after))

  private fun date(iso: String) = Date.from(Instant.parse(iso))
}
