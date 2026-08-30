# order-service

A small Spring Boot service that exists to be watched by [pop](../pop). It is the target in
pop's demo: registered by URL, investigated through its actuator, and scraped by Prometheus.

It has no business logic worth reading. What it has is a set of endpoints that push the JVM
into the states pop's investigator looks for, so findings can be seen firing rather than
taken on trust.

## Running it

```bash
./mvnw spring-boot:run                                    # port 8081
# or, for a heap small enough that the leak endpoint bites:
./mvnw -q package -DskipTests
java -Xmx256m -jar target/order-service-0.0.1-SNAPSHOT.jar
```

## Registering it with pop

```bash
curl -s localhost:8080/api/v1/services -H 'Content-Type: application/json' \
  -d '{"name":"order-service","url":"http://localhost:8081"}'
```

## Making it misbehave

| Endpoint | Effect | The check it trips |
|---|---|---|
| `GET /load/leak?mb=200` | Retains N MiB and never frees it | JVM heap usage (fires at 75%) |
| `GET /load/release` | Frees it again, no restart needed | — |
| `GET /load/block?n=12&seconds=60` | Parks N threads on one monitor | Blocked threads (fires at 5) |
| `GET /load/threads?n=600` | Spawns N sleeping threads | Live threads (fires at 500) |
| `GET /load/slow?ms=1500` | A slow request | Mean request latency (fires at 500ms) |
| `GET /api/orders` | An ordinary, fast response | — |

With `-Xmx256m`, `?mb=200` reliably drives heap past 95%. Asking for much more than the heap
can hold wedges the JVM in GC thrash — which is itself a realistic incident, but the actuator
stops answering, so the metrics go dark and only the log file still shows the OOM.

## The one line that makes it observable

```yaml
management.endpoints.web.exposure.include: health,info,metrics,prometheus,logfile,loggers
```

Spring Boot exposes only `/health` over HTTP by default. Without `metrics` here, every check
pop runs returns 404 and the sweep reports "no anomalies" — indistinguishable from healthy.
`logfile` additionally requires `logging.file.name` to be set, or the endpoint does not exist.

## Prometheus

`pop/docker/prometheus/prometheus.yml` already scrapes `host.docker.internal:8081` and labels
it `service=order-service`, so no change is needed there — start this on 8081 and the metrics
half of an investigation has real data.
