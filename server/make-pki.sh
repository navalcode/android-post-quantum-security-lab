#!/bin/sh
set -eu

pki=${1:?Pass an empty directory for disposable lab certificates}
mkdir -p "$pki"
if [ -n "$(ls -A "$pki")" ]; then
    echo "Choose an empty PKI directory." >&2
    exit 2
fi
umask 077

openssl rand -hex 32 > "$pki/authority.pass"
openssl rand -hex 32 > "$pki/server.pass"
openssl req -new -x509 -days 1 -newkey ec -pkeyopt ec_paramgen_curve:prime256v1 \
    -passout "file:$pki/authority.pass" -keyout "$pki/authority.key" \
    -out "$pki/ca.pem" -subj '/CN=PQLab disposable local CA' \
    -addext 'basicConstraints=critical,CA:TRUE,pathlen:0' \
    -addext 'keyUsage=critical,keyCertSign,cRLSign'
cat > "$pki/leaf.ext" <<'EXT'
basicConstraints=critical,CA:FALSE
keyUsage=critical,digitalSignature
extendedKeyUsage=serverAuth
subjectAltName=DNS:localhost,IP:127.0.0.1,IP:10.0.2.2
EXT

openssl req -new -newkey ec -pkeyopt ec_paramgen_curve:prime256v1 \
    -passout "file:$pki/server.pass" -keyout "$pki/server.key" \
    -out "$pki/server.csr" -subj '/CN=PQLab local transport'
openssl x509 -req -days 1 -in "$pki/server.csr" -CA "$pki/ca.pem" \
    -CAkey "$pki/authority.key" -passin "file:$pki/authority.pass" \
    -CAcreateserial -out "$pki/server.pem" -extfile "$pki/leaf.ext"

if [ "${PQLAB_PQ_CERT:-0}" = "1" ]; then
    openssl rand -hex 32 > "$pki/pq.pass"
    openssl req -new -newkey ML-DSA-65 -passout "file:$pki/pq.pass" \
        -keyout "$pki/pq.key" -out "$pki/pq.csr" -subj '/CN=PQLab ML-DSA-65 leaf'
    openssl x509 -req -days 1 -in "$pki/pq.csr" -CA "$pki/ca.pem" \
        -CAkey "$pki/authority.key" -passin "file:$pki/authority.pass" \
        -CAcreateserial -out "$pki/pq.pem" -extfile "$pki/leaf.ext"
    rm "$pki/pq.csr"
fi
rm "$pki/authority.key" "$pki/authority.pass" "$pki/leaf.ext" "$pki/server.csr" "$pki/ca.srl"
