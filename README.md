# PayLake

**A real-time payments data pipeline built with Scala, Kafka, Spark and Delta Lake.**

PayLake takes a live stream of payment events and turns it into tables a business can trust:
payment success rates per provider, suspicious card activity, and mismatches between our own records
and the providers' settlement reports.

The test data is messy on purpose, the way real payment traffic is: duplicate events, events that
arrive late or out of order, and one merchant that sends 40% of all traffic.

> **Status: in progress.** Steps 1 and 2 below are built. Steps 3 and 4 are next.

## How it works

```
Event generator  ──►  Kafka  ──►  Bronze  ──►  Silver  ──►  Gold
(fake payments)                   (raw)        (clean)      (reports)
```

| Step | Layer | What happens | Status |
|---|---|---|---|
| 1 | Generator → Kafka | Creates realistic payment events (PIX, PayPal, Klarna and others) and publishes them to Kafka | ✅ Built |
| 2 | Bronze | Spark Structured Streaming saves every event exactly as received, so nothing is lost | ✅ Built |
| 3 | Silver | Checks each event, sets bad rows aside, removes duplicates, keeps the latest state of each payment | 🚧 Next |
| 4 | Gold | Builds reports: provider success rate, card velocity alerts, reconciliation breaks | 🚧 Planned |

## Tech stack

- Scala 2.13 with sbt
- Apache Spark 3.5 (Structured Streaming)
- Delta Lake 3.3
- Apache Kafka 3.8, running in Docker
- ScalaTest

## Run it locally

You need **JDK 17**, **sbt** and **Docker**.

```bash
# 1. Start Kafka and create the topic (the first run downloads the Kafka image)
docker compose up -d

# 2. Terminal 1: send 20 payments per second to Kafka
sbt "generator/run --pps=20"

# 3. Terminal 2: stream Kafka into the Bronze Delta table
sbt "ingest/runMain paylake.ingest.BronzeIngest"

# 4. After a minute: see what landed in Bronze
sbt "ingest/runMain paylake.ingest.PeekBronze"
```

Run the tests with `sbt test`. Stop Kafka with `docker compose down -v`.
The Delta tables are written to the `data/` folder.

## Design choices

- **Each payment's events stay in order.** Kafka messages are keyed by payment ID, so every event of
  one payment goes to the same partition, in order.
- **Money is never a floating-point number.** Amounts are stored as whole minor units (for example, cents)
  in a `Long`, so there are no rounding errors.
- **No card numbers.** The pipeline only sees card tokens, which keeps it out of PCI scope.
- **Raw data is kept.** Bronze stores the original JSON, so Silver can be rebuilt whenever the
  cleaning logic changes.
- **Restarts are safe.** Spark checkpoints plus the Delta sink mean a restarted stream neither loses
  nor duplicates data.

## Project layout

| Folder | Purpose |
|---|---|
| `modules/common` | Event model and settings |
| `modules/generator` | Payment event generator |
| `modules/spark-common` | Shared Spark setup with Delta Lake |
| `modules/ingest` | Bronze layer |
| `modules/transform` | Silver layer (next) |
| `modules/analytics` | Gold layer (planned) |
| `modules/quality` | Data-quality checks (planned) |

## Roadmap

- [x] Event generator with messy data, plus unit tests
- [x] Bronze: Kafka → Delta Lake with checkpointing
- [ ] Silver: clean and de-duplicate events, keep the latest payment state (Delta `MERGE`), track
      merchant history (SCD Type 2)
- [ ] Gold: reconcile against provider settlement files, plus a data-skew experiment
      (Spark AQE vs. salting)
- [ ] Failure test: stop the job mid-run and prove no data is lost or duplicated
- [ ] Databricks version: the same pipeline on Databricks with Unity Catalog, Auto Loader,
      Lakeflow Declarative Pipelines and a SQL dashboard
- [ ] GitHub Actions CI
