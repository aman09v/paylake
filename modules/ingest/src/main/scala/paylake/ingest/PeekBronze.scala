package paylake.ingest

import org.apache.spark.sql.functions.{col, count, countDistinct, get_json_object}

import paylake.common.Config
import paylake.spark.SparkSessionFactory

/**
 * Quick sanity check of the Bronze table: row count, duplicates and the hot-merchant skew.
 *
 *   sbt ingest/runMain paylake.ingest.PeekBronze
 */
object PeekBronze {

  def main(args: Array[String]): Unit = {
    val spark  = SparkSessionFactory.create("paylake-peek-bronze")
    val bronze = spark.read.format("delta").load(Config.Tables.bronzePaymentEvents)

    val withIds = bronze
      .withColumn("event_id", get_json_object(col("raw_value"), "$.event_id"))
      .withColumn("merchant_id", get_json_object(col("raw_value"), "$.merchant_id"))

    println("Rows vs distinct event ids (the gap = duplicates Silver must remove):")
    withIds.agg(count("*").as("rows"), countDistinct("event_id").as("distinct_events")).show(false)

    println("Top merchants by events (expect one merchant near 40% = skew):")
    withIds.groupBy("merchant_id").count().orderBy(col("count").desc).show(5, truncate = false)

    println("Rows per Kafka partition:")
    bronze.groupBy("partition").count().orderBy("partition").show(false)

    spark.stop()
  }
}
