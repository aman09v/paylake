package paylake.quality

/**
 * Data-quality checks (Week 4-5).
 *
 * TODO:
 *   - Row counts: bronze >= silver + quarantine (nothing silently dropped).
 *   - Silver: event_id unique, payment_id / merchant_id / event_time non-null, amount_minor >= 0.
 *   - payments_current: exactly one row per payment_id.
 *   - Fail the job (non-zero exit) on any violated check so CI or an orchestrator can alert.
 *   - Failure drill: kill BronzeIngest mid-batch, restart it, then prove these checks still pass.
 */
object QualityChecks {
  def main(args: Array[String]): Unit =
    throw new NotImplementedError("Quality checks: see the TODO list in QualityChecks.scala")
}
