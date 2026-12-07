package paylake.generator

import java.time.{Duration, Instant}
import java.util.UUID

import scala.util.Random

import paylake.common.{PaymentEvent, PaymentStatus, Psp}

/**
 * Builds synthetic payment events. Pure apart from the injected Random, so tests can use a fixed seed.
 */
final class EventFactory(rnd: Random, settings: GeneratorSettings) {

  private val merchants: Vector[String] = (1 to settings.merchantCount).map(i => f"M$i%05d").toVector

  /** The merchant that receives `hotMerchantShare` of all traffic: our skew source. */
  val hotMerchant: String = merchants.head

  private val failureCodes: Vector[String] =
    Vector("INSUFFICIENT_FUNDS", "DO_NOT_HONOR", "EXPIRED_CARD", "PSP_TIMEOUT", "RISK_REJECTED")

  def pickMerchant(): String =
    if (rnd.nextDouble() < settings.hotMerchantShare) hotMerchant
    else merchants(1 + rnd.nextInt(merchants.size - 1))

  /** All events of one payment, in true event-time order: FAILED, or AUTHORIZED -> CAPTURED (-> REFUNDED). */
  def paymentLifecycle(now: Instant): Vector[PaymentEvent] = {
    val psp       = Psp.all(rnd.nextInt(Psp.all.size))
    val paymentId = uuid()
    val merchant  = pickMerchant()
    val amount    = 100L + rnd.nextInt(500000).toLong
    val cardToken = "tok_" + uuid().replace("-", "").take(16)

    def event(status: String, at: Instant, failure: Option[String] = None): PaymentEvent =
      PaymentEvent(
        eventId = uuid(),
        paymentId = paymentId,
        merchantId = merchant,
        psp = psp.code,
        method = psp.method,
        country = psp.country,
        currency = psp.currency,
        amountMinor = amount,
        status = status,
        failureCode = failure,
        cardToken = cardToken,
        eventTime = at
      )

    if (rnd.nextDouble() < settings.failureRate) {
      Vector(event(PaymentStatus.Failed, now, Some(failureCodes(rnd.nextInt(failureCodes.size)))))
    } else {
      val authorized = event(PaymentStatus.Authorized, now)
      val captured   = event(PaymentStatus.Captured, now.plusMillis(200L + rnd.nextInt(3000)))
      if (rnd.nextDouble() < settings.refundRate)
        Vector(authorized, captured, event(PaymentStatus.Refunded, captured.eventTime.plusSeconds(1L + rnd.nextInt(30))))
      else
        Vector(authorized, captured)
    }
  }

  /**
   * Make the events look like real production traffic before sending:
   *  - late:         the whole payment arrives 5-90 minutes after it happened (event time shifted back)
   *  - out of order: events of one payment are sent newest-first
   *  - duplicates:   an event is sent twice (exact copy, same eventId), like a producer retry
   */
  def dirty(events: Vector[PaymentEvent]): Vector[PaymentEvent] = {
    val late =
      if (rnd.nextDouble() < settings.lateRate) {
        val lag = Duration.ofMinutes(5L + rnd.nextInt(86))
        events.map(e => e.copy(eventTime = e.eventTime.minus(lag)))
      } else events

    val ordered = if (late.size > 1 && rnd.nextDouble() < settings.outOfOrderRate) late.reverse else late

    ordered.flatMap(e => if (rnd.nextDouble() < settings.duplicateRate) Vector(e, e) else Vector(e))
  }

  private def uuid(): String = new UUID(rnd.nextLong(), rnd.nextLong()).toString
}
