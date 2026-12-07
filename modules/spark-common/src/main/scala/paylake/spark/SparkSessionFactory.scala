package paylake.spark

import org.apache.spark.sql.SparkSession
import paylake.common.Config

/** One place to build a Delta-enabled SparkSession for every PayLake job. */
object SparkSessionFactory {

  def create(appName: String, master: String = Config.sparkMaster): SparkSession = {
    val spark = SparkSession
      .builder()
      .appName(appName)
      .master(master)
      .config("spark.sql.extensions", "io.delta.sql.DeltaSparkSessionExtension")
      .config("spark.sql.catalog.spark_catalog", "org.apache.spark.sql.delta.catalog.DeltaCatalog")
      // Local laptop: the default of 200 shuffle partitions is far too many.
      .config("spark.sql.shuffle.partitions", "8")
      .config("spark.sql.session.timeZone", "UTC")
      .getOrCreate()

    spark.sparkContext.setLogLevel("WARN")
    spark
  }
}
