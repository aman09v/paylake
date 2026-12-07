package paylake.transform

/**
 * Silver layer (Week 2 milestone). Build this yourself; it is the core of the interview story.
 *
 * TODO, in order:
 *  1. readStream from Delta `Config.Tables.bronzePaymentEvents`.
 *  2. Parse `raw_value` with an explicit schema (from_json). Never infer schemas in production.
 *     event_time -> timestamp, amount_minor -> long.
 *  3. Rows that fail parsing or validation (null keys, negative amounts, unknown status)
 *     -> `Config.Tables.silverQuarantine` with a `reason` column.
 *  4. withWatermark("event_time", "2 hours") + dropDuplicatesWithinWatermark("event_id") (Spark 3.5+).
 *     Be ready to explain the trade-off: a longer watermark catches later duplicates but keeps more state.
 *  5. Write clean events to `Config.Tables.silverPaymentEvents` (append).
 *  6. foreachBatch -> Delta MERGE into `Config.Tables.silverPaymentsCurrent` keyed on payment_id,
 *     updating only when the incoming event_time is newer (handles out-of-order events).
 *     Make it idempotent with the Delta writer options txnAppId / txnVersion (= batchId).
 *  7. Unit-test the parse + validate + dedupe logic on small DataFrames with a local SparkSession.
 */
object SilverPaymentEvents {
  def main(args: Array[String]): Unit =
    throw new NotImplementedError("Silver layer: see the TODO list in SilverPaymentEvents.scala")
}
