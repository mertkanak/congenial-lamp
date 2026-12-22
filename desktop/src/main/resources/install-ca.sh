# Runs on a rooted Android emulator: sh install-ca.sh <pushed certificate> <subject hash file name>
# Adds a CA to the system store until the next reboot. The system image is not modified.
CERT="$1"
NAME="$2"
SYSTEM_DIR=/system/etc/security/cacerts
APEX_DIR=/apex/com.android.conscrypt/cacerts
COPY=/data/local/tmp/myproxy-cacerts

fail() { echo "MYPROXY_FAILED $1"; exit 1; }

if ! cmp -s "$CERT" "$SYSTEM_DIR/$NAME"; then
    rm -rf "$COPY"
    mkdir -m 700 "$COPY" || fail "could not create a work directory"
    # Android 14 and later read CAs from the Conscrypt module.
    if [ -d "$APEX_DIR" ]; then SOURCE="$APEX_DIR"; else SOURCE="$SYSTEM_DIR"; fi
    cp "$SOURCE"/* "$COPY/" || fail "could not copy the system certificates"
    cp "$CERT" "$COPY/$NAME" || fail "could not add the certificate"
    mount -t tmpfs tmpfs "$SYSTEM_DIR" || fail "could not mount over the certificate store"
    cp "$COPY"/* "$SYSTEM_DIR/" || fail "could not fill the certificate store"
    rm -rf "$COPY"
    chown 0:0 "$SYSTEM_DIR"/*
    chmod 755 "$SYSTEM_DIR"
    chmod 644 "$SYSTEM_DIR"/*
    chcon u:object_r:system_file:s0 "$SYSTEM_DIR" "$SYSTEM_DIR"/* 2>/dev/null
fi

ZYGOTES="$(pidof zygote zygote64)"
if [ -d "$APEX_DIR" ]; then
    # Each app has its own mount namespace, inherited from zygote. Cover zygote for apps
    # started from now on, and its children for the apps that are already running.
    PIDS="$ZYGOTES"
    for Z in $ZYGOTES; do
        for S in $(grep -l "^PPid:[[:space:]]*$Z\$" /proc/[0-9]*/status 2>/dev/null); do
            S="${S#/proc/}"
            PIDS="$PIDS ${S%/status}"
        done
    done
    for P in 1 $PIDS; do
        nsenter --mount="/proc/$P/ns/mnt" -- cmp -s "$CERT" "$APEX_DIR/$NAME" ||
            nsenter --mount="/proc/$P/ns/mnt" -- mount --bind "$SYSTEM_DIR" "$APEX_DIR" 2>/dev/null
    done
    READ_DIR="$APEX_DIR"
else
    READ_DIR="$SYSTEM_DIR"
fi

# Check what apps will see, not what this shell sees.
[ -n "$ZYGOTES" ] || fail "Android is still starting"
for Z in $ZYGOTES; do
    nsenter --mount="/proc/$Z/ns/mnt" -- cmp -s "$CERT" "$READ_DIR/$NAME" || fail "apps do not see the certificate"
done
echo MYPROXY_OK
