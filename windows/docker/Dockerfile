# A throwaway place to try setup and the service, without touching this PC.
# Wine isn't Windows: see README.md for what this does and doesn't prove.
FROM debian:trixie-slim
RUN apt-get update && apt-get install -y --no-install-recommends wine wine64 xvfb xauth xdotool socat procps ca-certificates \
 && rm -rf /var/lib/apt/lists/*
ENV WINEDEBUG=-all WINEPREFIX=/pc WINEARCH=win64
RUN xvfb-run -a wineboot --init && wineserver -w
