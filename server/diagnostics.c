#define _POSIX_C_SOURCE 200809L
#include <arpa/inet.h>
#include <errno.h>
#include <openssl/err.h>
#include <openssl/ssl.h>
#include <signal.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/socket.h>
#include <sys/time.h>
#include <unistd.h>

static void send_response(SSL *tls) {
    char request[4096] = {0};
    size_t used = 0;
    while (used < sizeof(request) - 1 && strstr(request, "\r\n\r\n") == NULL) {
        size_t received = 0;
        if (!SSL_read_ex(tls, request + used, sizeof(request) - 1 - used, &received)) return;
        used += received;
        request[used] = '\0';
    }
    const long group_id = SSL_get_negotiated_group(tls);
    const char *group = group_id > 0 ? SSL_group_to_name(tls, (int)group_id) : NULL;
    if (group == NULL) return;
    printf("tls=%s cipher=%s negotiated_group=%s\n",
           SSL_get_version(tls), SSL_get_cipher(tls), group);
    fflush(stdout);

    const char route[] = "GET /diagnostics HTTP/1.1\r\n";
    const int diagnostics =
        strncmp(request, route, sizeof(route) - 1) == 0 &&
        strstr(request, "\r\n\r\n") != NULL;
    char body[512];
    const int length = diagnostics
        ? snprintf(body, sizeof(body),
                   "{\"schema\":1,\"group\":\"%s\",\"tls\":\"%s\","
                   "\"cipher\":\"%s\",\"implementation\":\"%s\"}\n",
                   group, SSL_get_version(tls), SSL_get_cipher(tls), OpenSSL_version(OPENSSL_VERSION))
        : snprintf(body, sizeof(body), "{\"error\":\"route_not_found\"}\n");
    if (length < 0 || (size_t)length >= sizeof(body)) return;

    char response[1024];
    const int response_length = snprintf(
        response, sizeof(response),
        "HTTP/1.1 %s\r\nContent-Type: application/json\r\nContent-Length: %d\r\n"
        "Cache-Control: no-store\r\nConnection: close\r\n\r\n%s",
        diagnostics ? "200 OK" : "404 Not Found", length, body
    );
    size_t written = 0;
    if (response_length > 0 && (size_t)response_length < sizeof(response)) {
        SSL_write_ex(tls, response, (size_t)response_length, &written);
    }
}

static int read_passphrase(char *buffer, int size, int rwflag, void *filename) {
    (void)rwflag;
    FILE *file = fopen(filename, "r");
    if (file == NULL) return 0;
    const char *result = fgets(buffer, size, file);
    fclose(file);
    return result == NULL ? 0 : (int)strcspn(buffer, "\r\n");
}

int main(int argc, char **argv) {
    if (argc != 7) {
        fprintf(stderr, "Usage: diagnostics bind-ip port group cert key passphrase-file\n");
        return 2;
    }
    const long port = strtol(argv[2], NULL, 10);
    if (port < 1024 || port > 65535) return 2;

    signal(SIGPIPE, SIG_IGN);
    SSL_CTX *context = SSL_CTX_new(TLS_server_method());
    if (context == NULL) return 1;
    SSL_CTX_set_default_passwd_cb(context, read_passphrase);
    SSL_CTX_set_default_passwd_cb_userdata(context, argv[6]);
    SSL_CTX_set_options(context, SSL_OP_NO_TICKET);
    SSL_CTX_set_num_tickets(context, 0);
    if (!SSL_CTX_set_min_proto_version(context, TLS1_3_VERSION) ||
        !SSL_CTX_set_max_proto_version(context, TLS1_3_VERSION) ||
        !SSL_CTX_set1_groups_list(context, argv[3]) ||
        SSL_CTX_use_certificate_chain_file(context, argv[4]) != 1 ||
        SSL_CTX_use_PrivateKey_file(context, argv[5], SSL_FILETYPE_PEM) != 1 ||
        !SSL_CTX_check_private_key(context)) {
        ERR_print_errors_fp(stderr);
        SSL_CTX_free(context);
        return 1;
    }

    const int listener = socket(AF_INET, SOCK_STREAM, 0);
    const int reuse = 1;
    struct sockaddr_in address = {.sin_family = AF_INET, .sin_port = htons((unsigned short)port)};
    if (listener < 0 || inet_pton(AF_INET, argv[1], &address.sin_addr) != 1 ||
        setsockopt(listener, SOL_SOCKET, SO_REUSEADDR, &reuse, sizeof(reuse)) < 0 ||
        bind(listener, (struct sockaddr *)&address, sizeof(address)) < 0 ||
        listen(listener, 8) < 0) {
        perror("listen");
        if (listener >= 0) close(listener);
        SSL_CTX_free(context);
        return 1;
    }
    printf("port=%ld configured_group=%s\n", port, argv[3]);
    fflush(stdout);

    const struct timeval timeout = {.tv_sec = 2, .tv_usec = 0};
    for (;;) {
        const int connection = accept(listener, NULL, NULL);
        if (connection < 0) {
            if (errno == EINTR) continue;
            perror("accept");
            break;
        }
        if (setsockopt(connection, SOL_SOCKET, SO_RCVTIMEO, &timeout, sizeof(timeout)) == 0 &&
            setsockopt(connection, SOL_SOCKET, SO_SNDTIMEO, &timeout, sizeof(timeout)) == 0) {
            SSL *tls = SSL_new(context);
            if (tls != NULL) {
                if (SSL_set_fd(tls, connection) == 1 && SSL_accept(tls) == 1) {
                    send_response(tls);
                    SSL_shutdown(tls);
                }
                SSL_free(tls);
            }
        }
        close(connection);
        ERR_clear_error();
    }
    close(listener);
    SSL_CTX_free(context);
    return 1;
}
