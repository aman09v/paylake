ThisBuild / organization := "dev.amanverma"
ThisBuild / scalaVersion := "2.13.14"
ThisBuild / version      := "0.1.0-SNAPSHOT"

val sparkVersion     = "3.5.3"
val deltaVersion     = "3.3.0" // Delta 3.3.x is built for Spark 3.5.x
val kafkaVersion     = "3.8.0"
val scalaTestVersion = "3.2.19"

// Spark 3.5 on JDK 17 needs these module opens (the same list Spark's own launcher passes).
val sparkJavaOptions = Seq(
  "--add-opens=java.base/java.lang=ALL-UNNAMED",
  "--add-opens=java.base/java.lang.invoke=ALL-UNNAMED",
  "--add-opens=java.base/java.lang.reflect=ALL-UNNAMED",
  "--add-opens=java.base/java.io=ALL-UNNAMED",
  "--add-opens=java.base/java.net=ALL-UNNAMED",
  "--add-opens=java.base/java.nio=ALL-UNNAMED",
  "--add-opens=java.base/java.util=ALL-UNNAMED",
  "--add-opens=java.base/java.util.concurrent=ALL-UNNAMED",
  "--add-opens=java.base/java.util.concurrent.atomic=ALL-UNNAMED",
  "--add-opens=java.base/sun.nio.ch=ALL-UNNAMED",
  "--add-opens=java.base/sun.nio.cs=ALL-UNNAMED",
  "--add-opens=java.base/sun.security.action=ALL-UNNAMED",
  "--add-opens=java.base/sun.util.calendar=ALL-UNNAMED"
)

lazy val commonSettings = Seq(
  scalacOptions ++= Seq("-deprecation", "-feature", "-unchecked", "-Xlint"),
  libraryDependencies += "org.scalatest" %% "scalatest" % scalaTestVersion % Test,
  // Run apps and tests in a separate JVM, from the repo root, so data/ always lands in one place.
  run / fork           := true,
  Test / fork          := true,
  run / baseDirectory  := (ThisBuild / baseDirectory).value,
  Test / baseDirectory := (ThisBuild / baseDirectory).value,
  javaOptions ++= sparkJavaOptions,
  outputStrategy := Some(StdoutOutput)
)

lazy val sparkDependencies = Seq(
  "org.apache.spark" %% "spark-sql"            % sparkVersion,
  "org.apache.spark" %% "spark-sql-kafka-0-10" % sparkVersion,
  "io.delta"         %% "delta-spark"          % deltaVersion
)

lazy val root = (project in file("."))
  .aggregate(common, generator, sparkCommon, ingest, transform, analytics, quality)
  .settings(name := "paylake", publish / skip := true)

/** Shared model and configuration. No Spark here, so the generator stays light. */
lazy val common = (project in file("modules/common"))
  .settings(commonSettings, name := "paylake-common")

/** Synthetic payment-event producer for Kafka. */
lazy val generator = (project in file("modules/generator"))
  .dependsOn(common)
  .settings(
    commonSettings,
    name := "paylake-generator",
    libraryDependencies += "org.apache.kafka" % "kafka-clients" % kafkaVersion
  )

/** SparkSession factory + helpers shared by every Spark job. */
lazy val sparkCommon = (project in file("modules/spark-common"))
  .dependsOn(common)
  .settings(commonSettings, name := "paylake-spark-common", libraryDependencies ++= sparkDependencies)

/** Bronze: Kafka -> raw Delta table (Structured Streaming). */
lazy val ingest = (project in file("modules/ingest"))
  .dependsOn(sparkCommon)
  .settings(commonSettings, name := "paylake-ingest")

/** Silver: parse, quarantine, dedupe, MERGE, SCD2. */
lazy val transform = (project in file("modules/transform"))
  .dependsOn(sparkCommon)
  .settings(commonSettings, name := "paylake-transform")

/** Gold: PSP health, velocity alerts, reconciliation. */
lazy val analytics = (project in file("modules/analytics"))
  .dependsOn(sparkCommon)
  .settings(commonSettings, name := "paylake-analytics")

/** Data-quality checks across layers. */
lazy val quality = (project in file("modules/quality"))
  .dependsOn(sparkCommon)
  .settings(commonSettings, name := "paylake-quality")
