#!/usr/bin/env bash
# Start every service jar of the fleet once, report "started" or the first failure line.
#   demo/smoke.sh <label>      logs go to demo/runs/<label>/<service>.log
set -u
cd "$(dirname "$0")"
label=$1; mkdir -p runs/$label
port=18080
for svc in catalog-service order-service report-service; do
  jar=fleet/$svc/target/$svc.jar
  log=runs/$label/$svc.log
  if [ ! -f "$jar" ]; then echo "$svc: no jar"; continue; fi
  "$JAVA_HOME/bin/java" -jar "$jar" --server.port=$port > "$log" 2>&1 &
  pid=$!
  for i in $(seq 1 60); do
    if grep -q "Started .* in" "$log"; then break; fi
    if ! kill -0 $pid 2>/dev/null; then break; fi
    sleep 1
  done
  if grep -q "Started .* in" "$log"; then
    code=$(curl -s -o /dev/null -w '%{http_code}' "http://localhost:$port/actuator/health" || true)
    echo "$svc: $(grep -o 'Started .* in [0-9.]* seconds' "$log" | head -1)"
    kill $pid 2>/dev/null; wait $pid 2>/dev/null
  else
    echo "$svc: FAILED  $(grep -m1 -E 'Exception|Error|APPLICATION FAILED' "$log" | cut -c1-220)"
    kill $pid 2>/dev/null; wait $pid 2>/dev/null
  fi
  port=$((port+1))
done
echo "jars: $(cd fleet && for s in catalog-service order-service report-service; do [ -f $s/target/$s.jar ] && "$JAVA_HOME/bin/jar" tf $s/target/$s.jar | grep -oE '(spring-boot|spring-security-core|spring-core)-[0-9][^/]*\.jar' | sort -u | tr '\n' ' '; echo -n '| '; done)"
