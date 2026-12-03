FROM alpine:3.24@sha256:f59abe656b692d901e184be3445e084786602108599d2a51d229c0f5a48c71bf AS build
RUN apk add --no-cache build-base openssl-dev
WORKDIR /src
COPY diagnostics.c .
RUN cc -std=c17 -O2 -Wall -Wextra -Werror -o /diagnostics diagnostics.c -lssl -lcrypto

FROM alpine:3.24@sha256:f59abe656b692d901e184be3445e084786602108599d2a51d229c0f5a48c71bf
RUN apk add --no-cache openssl
COPY --from=build /diagnostics /usr/local/bin/diagnostics
COPY make-pki.sh run-lab.sh /usr/local/bin/
USER 65534:65534
ENV PQLAB_BIND=0.0.0.0
EXPOSE 8443 8444 8445
ENTRYPOINT ["/usr/local/bin/run-lab.sh", "/run/pqlab"]
