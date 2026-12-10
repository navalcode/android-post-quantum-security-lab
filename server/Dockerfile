FROM alpine:3.25@sha256:69447917796609cfd4bc55d0e4989e311549510ca3c5ee4eb768e25dce5f78bc AS build
RUN apk add --no-cache build-base openssl-dev
WORKDIR /src
COPY diagnostics.c .
RUN cc -std=c17 -O2 -Wall -Wextra -Werror -o /diagnostics diagnostics.c -lssl -lcrypto

FROM alpine:3.25@sha256:69447917796609cfd4bc55d0e4989e311549510ca3c5ee4eb768e25dce5f78bc
RUN apk add --no-cache openssl
COPY --from=build /diagnostics /usr/local/bin/diagnostics
COPY make-pki.sh run-lab.sh /usr/local/bin/
USER 65534:65534
ENV PQLAB_BIND=0.0.0.0
EXPOSE 8443 8444 8445
ENTRYPOINT ["/usr/local/bin/run-lab.sh", "/run/pqlab"]
