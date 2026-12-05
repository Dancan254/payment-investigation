FROM ubuntu:24.04

RUN apt-get update \
    && apt-get install -y --no-install-recommends asterisk \
    && rm -rf /var/lib/apt/lists/* \
    && mkdir -p /var/lib/asterisk/recordings /var/run/asterisk /var/log/asterisk \
    && chown -R asterisk:asterisk /var/lib/asterisk /var/run/asterisk /var/log/asterisk \
    && chmod 0777 /var/lib/asterisk/recordings

COPY *.conf /etc/asterisk/

USER asterisk
EXPOSE 5060/udp 10000-10010/udp
CMD ["asterisk", "-f"]
