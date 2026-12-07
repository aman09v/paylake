package paylake.generator

/**
 * Knobs for the synthetic traffic. The "dirty data" rates are what make the pipeline interesting:
 * duplicates, late events, out-of-order events and one hot merchant (data skew).
 */
final case class GeneratorSettings(
    paymentsPerSecond: Int = 20,
    maxPayments: Option[Long] = None,
    merchantCount: Int = 200,
    hotMerchantShare: Double = 0.40,
    failureRate: Double = 0.08,
    refundRate: Double = 0.03,
    duplicateRate: Double = 0.02,
    lateRate: Double = 0.03,
    outOfOrderRate: Double = 0.05,
    seed: Long = 42L
) {
  require(paymentsPerSecond > 0, "paymentsPerSecond must be > 0")
  require(merchantCount >= 2, "merchantCount must be >= 2")
}

object GeneratorSettings {

  private val usage = "Supported arguments: --pps=<payments per second> --max-payments=<n> --seed=<long>"

  def fromArgs(args: Array[String]): GeneratorSettings =
    args.foldLeft(GeneratorSettings()) {
      case (s, a) if a.startsWith("--pps=")          => s.copy(paymentsPerSecond = a.stripPrefix("--pps=").toInt)
      case (s, a) if a.startsWith("--max-payments=") => s.copy(maxPayments = Some(a.stripPrefix("--max-payments=").toLong))
      case (s, a) if a.startsWith("--seed=")         => s.copy(seed = a.stripPrefix("--seed=").toLong)
      case (_, a)                                    => throw new IllegalArgumentException(s"Unknown argument '$a'. $usage")
    }
}
