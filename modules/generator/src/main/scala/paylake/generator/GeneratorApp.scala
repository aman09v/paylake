package paylake.generator

import java.time.{Duration, Instant}
import java.util.Properties
import java.util.concurrent.atomic.AtomicBoolean

import scala.util.Random

import org.apache.kafka.clients.producer.{KafkaProducer, ProducerConfig, ProducerRecord}
import org.apache.kafka.common.serialization.StringSerializer

import paylake.common.Config

/**
 * Streams synthetic payment events into Kafka.
 *
 *   sbt "generator/run --pps=20"                     # run until Ctrl+C
 *   sbt "generator/run --pps=50 --max-payments=5000" # stop after 5000 payments
 */
object GeneratorApp {

  def main(args: Array[String]): Unit = {
    val settings = GeneratorSettings.fromArgs(args)
    val factory  = new EventFactory(new Random(settings.seed), settings)
    val producer = new KafkaProducer[String, String](producerProps())
    val closed   = new AtomicBoolean(false)

    def close(): Unit =
      if (closed.compareAndSet(false, true)) {
        producer.flush()
        producer.close(Duration.ofSeconds(5))
      }

    sys.addShutdownHook(close())

    println(
      s"PayLake generator -> ${Config.kafkaBootstrap} topic=${Config.paymentsTopic} " +
        s"pps=${settings.paymentsPerSecond} hotMerchant=${factory.hotMerchant} (${(settings.hotMerchantShare * 100).toInt}% of traffic)"
    )

    val intervalNanos = 1000000000L / settings.paymentsPerSecond
    var payments      = 0L
    var events        = 0L

    try {
      while (settings.maxPayments.forall(payments < _)) {
        val started = System.nanoTime()

        factory.dirty(factory.paymentLifecycle(Instant.now())).foreach { e =>
          // Key = paymentId: all events of a payment go to the same partition, in order.
          producer.send(new ProducerRecord[String, String](Config.paymentsTopic, e.paymentId, Json.encode(e)))
          events += 1
        }
        payments += 1
        if (payments % 500 == 0) println(s"payments=$payments events=$events")

        val sleepNanos = intervalNanos - (System.nanoTime() - started)
        if (sleepNanos > 0) Thread.sleep(sleepNanos / 1000000L, (sleepNanos % 1000000L).toInt)
      }
      println(s"Done: payments=$payments events=$events")
    } finally close()
  }

  private def producerProps(): Properties = {
    val p = new Properties()
    p.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, Config.kafkaBootstrap)
    p.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, classOf[StringSerializer].getName)
    p.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, classOf[StringSerializer].getName)
    p.put(ProducerConfig.ACKS_CONFIG, "all")
    // Broker-side de-duplication of producer retries. Note: our *deliberate* duplicates are separate
    // send() calls, so they still reach the topic, which is the point of the exercise.
    p.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, "true")
    p.put(ProducerConfig.LINGER_MS_CONFIG, "20")
    p
  }
}
