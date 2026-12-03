#!/bin/sh
set -eu

pki=${1:?Pass a disposable PKI directory}
bind=${PQLAB_BIND:-127.0.0.1}
server=${PQLAB_SERVER:-diagnostics}
host_port=${PQLAB_CLASSICAL_PORT:-8443}
hybrid_port=${PQLAB_HYBRID_PORT:-8444}
pq_port=${PQLAB_PQ_CERT_PORT:-8445}
scripts=$(CDPATH='' cd -- "$(dirname -- "$0")" && pwd)
"$scripts/make-pki.sh" "$pki"
pids=
trap 'for pid in $pids; do kill "$pid" 2>/dev/null || true; done' EXIT
trap 'exit 143' TERM
trap 'exit 130' INT

"$server" "$bind" "$host_port" X25519 "$pki/server.pem" "$pki/server.key" "$pki/server.pass" &
pids="$!"
"$server" "$bind" "$hybrid_port" X25519MLKEM768 "$pki/server.pem" "$pki/server.key" "$pki/server.pass" &
pids="$pids $!"
if [ "${PQLAB_PQ_CERT:-0}" = "1" ]; then
    "$server" "$bind" "$pq_port" X25519MLKEM768 "$pki/pq.pem" "$pki/pq.key" "$pki/pq.pass" &
    pids="$pids $!"
fi
while true; do
    for pid in $pids; do
        if ! kill -0 "$pid" 2>/dev/null; then
            echo "A TLS laboratory listener exited." >&2
            exit 1
        fi
    done
    sleep 1
done
