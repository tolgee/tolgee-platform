package io.tolgee.model.notifications

/** The webapp's WorkEmailFrequencyRow hint texts show these times. */
enum class SummaryFrequency(
  val cron: String?,
) {
  HOURLY("0 0 * * * *"),
  THREE_TIMES_A_DAY("0 0 8,12,16 * * *"),
  DAILY("0 0 8 * * *"),
  WEEKLY("0 0 8 * * MON"),
  OFF(null),
  ;

  companion object {
    val DEFAULT = OFF
  }
}
