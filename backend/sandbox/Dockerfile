FROM alpine:3.23.3@sha256:25109184c71bdad752c8312a8623239686a9a2071e8825f20acb8f2198c3f659

RUN apk add --no-cache git \
    && addgroup -S -g 10001 agent \
    && adduser -S -D -H -u 10001 -G agent agent

WORKDIR /workspace
USER 10001:10001
