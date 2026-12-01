#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
test -s keystore.p12
test -s src/main/resources/keystore.p12
test -s /root/secrets/elehbermarket.env
test -s /root/secrets/firebase-adminsdk.json
./mvnw clean install
version="elehbermarket:$(git rev-parse --short HEAD)"
docker build -t "$version" -t elehbermarket .
mkdir -p /root/elehbermarket-data/uploads
previous="elehbermarket-previous-$(date -u +%Y%m%dT%H%M%SZ)"
if docker inspect elehbermarket >/dev/null 2>&1; then
 docker stop --time 30 elehbermarket >/dev/null
 docker rename elehbermarket "$previous"
else
 previous=""
fi
rollback() {
 docker rm -f elehbermarket >/dev/null 2>&1 || true
 if [ -n "$previous" ]; then docker rename "$previous" elehbermarket; docker start elehbermarket; fi
}
if ! docker run --network=host --name elehbermarket --restart=unless-stopped \
 --memory=1g --memory-swap=1536m --log-opt max-size=10m --log-opt max-file=3 \
 --env-file /root/secrets/elehbermarket.env \
 -v /root/elehbermarket-data/uploads:/app/uploads \
 -v /root/secrets/firebase-adminsdk.json:/run/secrets/firebase-adminsdk.json:ro -d "$version"; then
 rollback; exit 1
fi
for attempt in $(seq 1 90); do
 health="$(docker inspect --format '{{if .State.Health}}{{.State.Health.Status}}{{end}}' elehbermarket)"
 if [ "$health" = healthy ]; then
  if [ -n "$previous" ]; then docker rm "$previous" >/dev/null; fi
  printf 'Deployment healthy: %s\n' "$version"
  exit 0
 fi
 if [ "$health" = unhealthy ] || [ "$(docker inspect --format '{{.RestartCount}}' elehbermarket)" != 0 ]; then break; fi
 if [ "$(docker inspect --format '{{.State.Running}}' elehbermarket)" != true ]; then break; fi
 sleep 3
done
docker logs --tail 60 elehbermarket
rollback
exit 1
