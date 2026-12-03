FROM alpine:3.23@sha256:469c9ea410b9215eaee7976ba6c0639039b444be8e5d638f7abbada189971eb2 AS build
RUN apk add --no-cache build-base openssl-dev
WORKDIR /src
COPY diagnostics.c .
RUN cc -std=c17 -O2 -Wall -Wextra -Werror -o /diagnostics diagnostics.c -lssl -lcrypto

FROM alpine:3.23@sha256:469c9ea410b9215eaee7976ba6c0639039b444be8e5d638f7abbada189971eb2
RUN apk add --no-cache openssl
COPY --from=build /diagnostics /usr/local/bin/diagnostics
COPY make-pki.sh run-lab.sh /usr/local/bin/
USER 65534:65534
ENV PQLAB_BIND=0.0.0.0
EXPOSE 8443 8444 8445
ENTRYPOINT ["/usr/local/bin/run-lab.sh", "/run/pqlab"]
