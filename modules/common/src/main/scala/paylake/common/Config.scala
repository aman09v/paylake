package paylake.common

/**
 * Runtime configuration. Defaults work with `docker compose up`; override with environment variables.
 */
object Config {
  val kafkaBootstrap: String = sys.env.getOrElse("PAYLAKE_KAFKA_BOOTSTRAP", "localhost:9092")
  val paymentsTopic: String  = sys.env.getOrElse("PAYLAKE_TOPIC", "payments.events")
  val sparkMaster: String    = sys.env.getOrElse("PAYLAKE_SPARK_MASTER", "local[*]")

  /** Root folder of the local lakehouse (relative to the repo root). */
  val lakeRoot: String = sys.env.getOrElse("PAYLAKE_LAKE_ROOT", "data/lake")

  def table(layer: String, name: String): String = s"$lakeRoot/$layer/$name"
  def checkpoint(name: String): String           = s"$lakeRoot/_checkpoints/$name"

  object Tables {
    val bronzePaymentEvents: String = table("bronze", "payment_events")
    val silverPaymentEvents: String = table("silver", "payment_events")
    val silverQuarantine: String    = table("silver", "quarantine")
    val silverPaymentsCurrent: String = table("silver", "payments_current")
    val silverMerchantsScd2: String = table("silver", "merchants_scd2")
    val goldPspHealthHourly: String = table("gold", "psp_health_hourly")
    val goldVelocityAlerts: String  = table("gold", "velocity_alerts")
    val goldReconBreaks: String     = table("gold", "recon_breaks")
  }
}
