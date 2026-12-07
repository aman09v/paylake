# PayLake: real-time payment reconciliation lakehouse

A Scala pipeline on **Kafka → Spark Structured Streaming → Delta Lake** that ingests payment events from
many payment service providers (PSPs), cleans and de-duplicates them, tracks the latest state of every
payment, reconciles against PSP settlement files, and flags anomalies.

The input data is deliberately messy, like real payment traffic: **duplicates, late events, out-of-order
events, and one merchant with ~40% of all traffic (data skew)**.

> Status: **work in progress**. The generator and Bronze ingestion work; Silver and Gold are next (see Roadmap).

## Architecture

```
 Event generator (Scala) ──► Kafka: payments.events ──► BRONZE  bronze.payment_events   (raw, append-only)
   dupes / late /             key = payment_id              │
   out-of-order / skew        3 partitions                  ▼
                                                        SILVER  silver.payment_events   (typed, deduped)
                                                                silver.quarantine       (bad rows + reason)
                                                                silver.payments_current (MERGE: latest state)
                                                                silver.merchants_scd2   (SCD Type 2)
                                                            │
                                                            ▼
                                                        GOLD    gold.psp_health_hourly  (success rate per PSP)
                                                                gold.velocity_alerts    (card velocity)
                                                                gold.recon_breaks       (ledger vs settlements)
```

## Tech stack

| Area | Choice |
|---|---|
| Language | Scala 2.13, sbt multi-module |
| Processing | Apache Spark 3.5.3 (Structured Streaming + batch) |
| Storage | Delta Lake 3.3.0 on the local filesystem (`data/lake/`) |
| Messaging | Apache Kafka 3.8 in KRaft mode (Docker) |
| Tests | ScalaTest 3.2 |
| Platform (planned) | Databricks Free Edition: Unity Catalog, Auto Loader, Lakeflow Declarative Pipelines, Jobs |

## Modules

| Module | What it does |
|---|---|
| `common` | Event model + configuration (no Spark dependency) |
| `generator` | Produces synthetic, deliberately dirty payment events to Kafka |
| `spark-common` | Delta-enabled `SparkSessionFactory` |
| `ingest` | **Bronze**: Kafka → Delta (`BronzeIngest`), plus `PeekBronze` sanity check |
| `transform` | **Silver** (TODO): parse, quarantine, dedupe, MERGE, SCD2 |
| `analytics` | **Gold** (TODO): PSP health, velocity alerts, reconciliation |
| `quality` | Data-quality checks (TODO) |

## Run it locally

Prerequisites: **JDK 17**, **sbt**, **Docker**.

```bash
# 1. Start Kafka (KRaft) and create the topic
docker compose up -d
docker compose logs kafka-init        # should describe topic payments.events with 3 partitions

# 2. Terminal A: stream payment events into Kafka
sbt "generator/run --pps=20"

# 3. Terminal B: ingest Kafka -> Bronze Delta table
sbt ingest/run

# 4. After a minute, check what landed (stop ingest first, or run in a third terminal)
sbt "ingest/runMain paylake.ingest.PeekBronze"

# Tests
sbt test

# Clean up
docker compose down -v && rm -rf data/
```

Config can be overridden with environment variables: `PAYLAKE_KAFKA_BOOTSTRAP`, `PAYLAKE_TOPIC`,
`PAYLAKE_LAKE_ROOT`, `PAYLAKE_SPARK_MASTER`.

## Design decisions

- **Kafka key = `payment_id`**: all events of one payment land on the same partition, so their relative
  order is preserved there. Ordering across payments is not needed.
- **Money as `amount_minor: Long`**: integer minor units. Floating point is never used for money.
- **`card_token`, never card numbers**: keeps the pipeline out of PCI scope.
- **Idempotent producer** (`enable.idempotence=true`, `acks=all`): broker-side protection against retry
  duplicates. The generator's *deliberate* duplicates are separate sends, so Silver must still de-duplicate.
- **Bronze stores raw JSON**: Silver can always be rebuilt from Bronze if parsing logic changes.
- **Checkpoint + Delta sink**: a restarted Bronze stream neither loses nor duplicates rows.

## Roadmap

**Core pipeline (Scala, open-source Spark + Delta, runs locally)**

- [x] Project skeleton, Docker Compose (Kafka KRaft), generator with dirty data, unit tests
- [x] Bronze: Kafka → Delta with checkpointing
- [ ] Silver: explicit schema, quarantine, `dropDuplicatesWithinWatermark`, MERGE `payments_current`, SCD2 merchants
- [ ] Gold (batch): reconciliation vs settlement files + **skew experiment** (AQE off / on / salting)
- [ ] Quality checks + **failure drill** (kill mid-batch, prove no duplicates or lost rows)

**Databricks track (PySpark + SQL on Databricks Free Edition)**

The same medallion design deployed on the Databricks platform. Databricks in the cloud cannot reach the
local Kafka, so the generator writes JSON files that are landed in a Unity Catalog Volume.

- [ ] Generator `--sink=files` mode: JSON batch files (plus daily settlement CSVs)
- [ ] Unity Catalog: catalog `paylake`, schemas `bronze` / `silver` / `gold`, Volume `landing`
- [ ] Auto Loader (`cloudFiles`) → bronze streaming table
- [ ] Lakeflow Declarative Pipeline (formerly Delta Live Tables): silver with data-quality **expectations**
      and a CDC flow for `payments_current`
- [ ] Gold materialized views + Databricks SQL dashboard (PSP success rate, reconciliation breaks)
- [ ] Scheduled Job; Unity Catalog lineage screenshots added to this README
- [ ] Optional: Databricks Asset Bundle so the pipeline is deployed from Git

**Later**

- [ ] Gold (streaming, Scala): PSP health hourly, card velocity alerts
- [ ] `OPTIMIZE` / Z-ORDER layout experiment
- [ ] GitHub Actions CI, demo GIF
- [ ] Stretch: Spring Boot `payment-api` publishing via the outbox pattern

## Results

_Experiment numbers (runtime, task-time spread, files scanned) will be recorded here as each milestone lands._
