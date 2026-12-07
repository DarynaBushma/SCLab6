# Лабораторна робота №6: Спостережуваність (OpenTelemetry, Jaeger, Prometheus, Grafana)

Мікросервісний застосунок (`user-service` та `expense-service`) інструментований стеком спостережуваності за стандартом **CNCF OpenTelemetry**:
1. **Distributed Tracing (W3C Trace Context + Jaeger):**
   * Поширення `traceparent` по HTTP (`HttpTraceAndMdcFilter`) та через gRPC Metadata (`GrpcTelemetry`).
   * Експорт спанів по OTLP gRPC на `otel-collector:4317` → `jaeger:4317`.
   * Єдине дерево спанів у **Jaeger UI** (`http://localhost:16686`) від `expense-service` до `user-service`.
2. **Кастомні метрики (OTel Metrics → Collector → Prometheus):**
   * `user_registrations_total`, `user_logins_total` (`outcome=success|failure`)
   * `expense_records_created_total` (`channel=rest|jsonrpc`), `expense_records_rejected_total` (`reason=...`)
   * `expense_amount` (Histogram), `grpc_auth_validation_duration_ms` (Histogram)
3. **Кореляційне JSON-логування (Logback + LogstashEncoder):**
   * Структурований JSON-вивід у `stdout` із полями `service`, `trace_id`, `span_id` (автоматично з OpenTelemetry MDC).
4. **Grafana Dashboard Provisioning:**
   * Автоматичне підключення datasource (Prometheus, Jaeger) та імпорт дашборду `monitoring/grafana/dashboards/expense-observability-dashboard.json` через `monitoring/grafana/provisioning/dashboards/dashboards.yaml`.

## Інструкція щодо локального запуску через Docker Compose
1. Клонуйте репозиторій:
   ```bash
   git clone https://github.com/DarynaBushma/SCLab6.git
   cd SCLab6
   ```
2. Запустіть мікросервіси та стек спостережуваності:
   ```bash
   docker compose up -d --build
   ```
   * **Expense Service API:** `http://localhost:8080`
   * **User Service API:** `http://localhost:8081` (`gRPC :9091`, усередині Compose — `user-service:9090`)
   * **Jaeger UI:** `http://localhost:16686`
   * **Prometheus UI:** `http://localhost:9090`
   * **Grafana UI:** `http://localhost:3000` (логін/пароль: `admin` / `admin`)
3. Перевірка лінтера та тестів:
   ```bash
   ./mvnw checkstyle:check test
   ```

## Колекція Bruno OpenCollection
`bruno_collection/` містить YAML-запити для перевірки REST, JSON-RPC 2.0 (Single & Batch) та gRPC (`localhost:9091`) із генерацією трас і метрик у стеку спостережуваності.
