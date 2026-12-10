#!/usr/bin/env bash
# Backs up the shop database (and, with local image storage, the uploaded images).
#
#   backup.sh schedule   run daily at BACKUP_TIME (TZ), and once at start if the last good backup is >24h old
#   backup.sh now        one backup, then exit (docker compose run --rm backup now)
#
# Each run writes /backups/shop-<UTC stamp>.dump (pg_dump custom format), checked with pg_restore --list
# before it counts, plus uploads-<stamp>.tar.gz when /uploads has files. Files older than BACKUP_KEEP_DAYS
# are deleted locally. With BACKUP_S3_BUCKET set, each new file is also copied off the server; old copies
# there are never deleted by this script (use a bucket lifecycle rule), so its key only needs write access.
set -uo pipefail

: "${PGHOST:=db}" "${PGPORT:=5432}" "${PGDATABASE:=shop}" "${PGUSER:=shop}"
export PGHOST PGPORT PGDATABASE PGUSER
BACKUP_DIR=/backups
UPLOADS_DIR=/uploads
KEEP_DAYS="${BACKUP_KEEP_DAYS:-14}"
BACKUP_TIME="${BACKUP_TIME:-03:00}"
MARKER="$BACKUP_DIR/.last-success"

log() { echo "$(date -u +%FT%TZ) backup: $*"; }

ping() { # ping BACKUP_PING_URL on success, BACKUP_PING_URL/fail on failure (healthchecks.io style)
    [ -n "${BACKUP_PING_URL:-}" ] || return 0
    curl -fsS -m 10 --retry 3 -o /dev/null "$BACKUP_PING_URL$1" || log "could not reach BACKUP_PING_URL"
}

upload() {
    [ -n "${BACKUP_S3_BUCKET:-}" ] || return 0
    local args=(--only-show-errors)
    [ -n "${BACKUP_S3_ENDPOINT:-}" ] && args+=(--endpoint-url "$BACKUP_S3_ENDPOINT")
    AWS_ACCESS_KEY_ID="${BACKUP_S3_ACCESS_KEY:-}" AWS_SECRET_ACCESS_KEY="${BACKUP_S3_SECRET_KEY:-}" \
    AWS_DEFAULT_REGION="${BACKUP_S3_REGION:-us-east-1}" \
        aws s3 cp "${args[@]}" "$1" "s3://$BACKUP_S3_BUCKET/${BACKUP_S3_PREFIX:-shop-backups/}$(basename "$1")"
}

run_backup() {
    local stamp dump partial uploads_tar
    stamp=$(date -u +%Y%m%dT%H%M%SZ)
    dump="$BACKUP_DIR/shop-$stamp.dump"
    partial="$dump.partial"
    mkdir -p "$BACKUP_DIR"

    if ! pg_dump --format=custom --compress=6 --no-owner --file="$partial"; then
        log "pg_dump failed"; rm -f "$partial"; return 1
    fi
    if ! pg_restore --list "$partial" > /dev/null; then
        log "dump is not readable by pg_restore"; rm -f "$partial"; return 1
    fi
    mv "$partial" "$dump"
    log "database: $(basename "$dump") ($(du -h "$dump" | cut -f1))"

    if [ -d "$UPLOADS_DIR" ] && [ -n "$(ls -A "$UPLOADS_DIR" 2>/dev/null)" ]; then
        uploads_tar="$BACKUP_DIR/uploads-$stamp.tar.gz"
        if ! tar -czf "$uploads_tar.partial" -C "$UPLOADS_DIR" .; then
            log "archiving images failed"; rm -f "$uploads_tar.partial"; return 1
        fi
        mv "$uploads_tar.partial" "$uploads_tar"
        log "images: $(basename "$uploads_tar") ($(du -h "$uploads_tar" | cut -f1))"
    fi

    for f in "$dump" ${uploads_tar:+"$uploads_tar"}; do
        if ! upload "$f"; then
            log "off-site copy of $(basename "$f") failed (the local copy is kept)"; return 1
        fi
    done
    [ -n "${BACKUP_S3_BUCKET:-}" ] && log "copied to s3://$BACKUP_S3_BUCKET/${BACKUP_S3_PREFIX:-shop-backups/}"

    find "$BACKUP_DIR" -maxdepth 1 \( -name 'shop-*.dump' -o -name 'uploads-*.tar.gz' \) -mtime +"$KEEP_DAYS" \
        -print -delete | sed 's|^|  removed old |'
    date +%s > "$MARKER"
    return 0
}

backup_once() {
    if run_backup; then ping ""; else ping "/fail"; return 1; fi
}

seconds_until() { # seconds until the next HH:MM in TZ
    local now next
    now=$(date +%s)
    next=$(date -d "today $1" +%s)
    [ "$next" -le "$now" ] && next=$(date -d "tomorrow $1" +%s)
    echo $((next - now))
}

case "${1:-schedule}" in
    now)
        backup_once
        ;;
    schedule)
        date -d "today $BACKUP_TIME" > /dev/null 2>&1 || { log "BACKUP_TIME '$BACKUP_TIME' is not HH:MM"; exit 2; }
        log "daily at $BACKUP_TIME ${TZ:-UTC}, keeping $KEEP_DAYS days${BACKUP_S3_BUCKET:+, off-site to s3://$BACKUP_S3_BUCKET}"
        last=$(cat "$MARKER" 2>/dev/null || echo 0)
        if [ $(( $(date +%s) - last )) -gt 86400 ]; then
            log "no backup in the last 24 hours: backing up now"
            backup_once
        fi
        while true; do
            sleep "$(seconds_until "$BACKUP_TIME")"
            backup_once
            sleep 61 # never run twice in the same minute
        done
        ;;
    *)
        echo "usage: backup.sh [schedule|now]" >&2; exit 2
        ;;
esac
