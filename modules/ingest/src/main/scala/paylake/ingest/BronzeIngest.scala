package paylake.ingest

import org.apache.spark.sql.functions.{col, current_timestamp, to_date}
import org.apache.spark.sql.streaming.Trigger

import paylake.common.Config
import paylake.spark.SparkSessionFactory

/**
 * Bronze layer: Kafka `payments.events` -> append-only Delta table, stored exactly as received.
 *
 * Why keep the raw JSON? Bronze is the replayable source of truth. If the Silver parsing logic has a bug,
 * we fix it and rebuild Silver from Bronze without going back to Kafka (whose retention is limited).
 *
 * Exactly-once: Kafka offsets are tracked in the checkpoint and the Delta sink commits each micro-batch
 * transactionally, so a restart neither loses nor duplicates rows in this table.
 *
 *   sbt ingest/run
 */
object BronzeIngest {

  def main(args: Array[String]): Unit = {
    val spark = SparkSessionFactory.create("paylake-bronze-ingest")

    val kafka = spark.readStream
      .format("kafka")
      .option("kafka.bootstrap.servers", Config.kafkaBootstrap)
      .option("subscribe", Config.paymentsTopic)
      .option("startingOffsets", "earliest")
      .option("maxOffsetsPerTrigger", "10000") // back-pressure: cap each micro-batch
      .load()

    val bronze = kafka.select(
      col("key").cast("string").as("kafka_key"),
      col("value").cast("string").as("raw_value"),
      col("topic"),
      col("partition"),
      col("offset"),
      col("timestamp").as("kafka_timestamp"),
      current_timestamp().as("ingest_time"),
      to_date(current_timestamp()).as("ingest_date")
    )

    val query = bronze.writeStream
      .format("delta")
      .outputMode("append")
      .option("checkpointLocation", Config.checkpoint("bronze_payment_events"))
      .partitionBy("ingest_date")
      .trigger(Trigger.ProcessingTime("10 seconds"))
      .queryName("bronze_payment_events")
      .start(Config.Tables.bronzePaymentEvents)

    println(s"Bronze ingest running: ${Config.paymentsTopic} -> ${Config.Tables.bronzePaymentEvents}")
    query.awaitTermination()
  }
}
