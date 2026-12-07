package paylake.common

import java.time.Instant

/** Lifecycle states a payment moves through. Kept as plain strings so they map 1:1 to the JSON/Delta columns. */
object PaymentStatus {
  val Authorized = "AUTHORIZED"
  val Captured   = "CAPTURED"
  val Failed     = "FAILED"
  val Refunded   = "REFUNDED"

  val all: Seq[String] = Seq(Authorized, Captured, Failed, Refunded)
}

/** A payment service provider (PSP) and the market it serves. */
final case class Psp(code: String, country: String, currency: String, method: String)

object Psp {
  // Processors similar to the ones integrated on Disney's Mercury platform.
  val all: Vector[Psp] = Vector(
    Psp("PIX", "BR", "BRL", "INSTANT_TRANSFER"),
    Psp("GCASH", "PH", "PHP", "WALLET"),
    Psp("KLARNA", "SE", "SEK", "BNPL"),
    Psp("KAKAOPAY", "KR", "KRW", "WALLET"),
    Psp("NAVERPAY", "KR", "KRW", "WALLET"),
    Psp("NEQUI", "CO", "COP", "WALLET"),
    Psp("BOKU", "GB", "GBP", "CARRIER_BILLING"),
    Psp("MERCADOPAGO", "AR", "ARS", "WALLET"),
    Psp("PAYPAL", "US", "USD", "WALLET")
  )
}

/**
 * One event in a payment's lifecycle, as published to Kafka.
 *
 * Design notes (good interview talking points):
 *  - amountMinor is a Long in minor units (cents/paise). Never use Double for money.
 *  - cardToken is a token, never a card number, to keep the pipeline out of PCI scope.
 *  - eventId is unique per event; paymentId groups all events of one payment and is the Kafka key,
 *    so every event of a payment lands on the same partition and keeps its order there.
 */
final case class PaymentEvent(
    eventId: String,
    paymentId: String,
    merchantId: String,
    psp: String,
    method: String,
    country: String,
    currency: String,
    amountMinor: Long,
    status: String,
    failureCode: Option[String],
    cardToken: String,
    eventTime: Instant
)
