package paylake.analytics

/**
 * Gold layer (Weeks 3-4 milestones).
 *
 * TODO: PspHealthHourly (streaming)
 *   - 1-hour tumbling windows on event_time with a 2-hour watermark.
 *   - attempts, successes, success_rate, top failure codes per psp x country -> `Config.Tables.goldPspHealthHourly`.
 *
 * TODO: VelocityAlerts (streaming)
 *   - sliding window(event_time, "10 minutes", "1 minute") count per card_token; alert when count > N
 *     -> `Config.Tables.goldVelocityAlerts`.
 *
 * TODO: Reconciliation (daily batch)
 *   - Add settlement files to the generator (CSV per PSP per day under data/landing/settlements/).
 *   - Full outer join of CAPTURED payments vs settlements on payment_id:
 *     MISSING_IN_PSP, MISSING_IN_LEDGER, AMOUNT_MISMATCH, DUPLICATE_SETTLEMENT -> `Config.Tables.goldReconBreaks`.
 *   - Skew experiment: the hot merchant has ~40% of rows. Time it with AQE off, AQE on, then manual salting,
 *     and record the Spark UI task-time spread in the README.
 */
object GoldJobs {
  def main(args: Array[String]): Unit =
    throw new NotImplementedError("Gold layer: see the TODO list in GoldJobs.scala")
}
