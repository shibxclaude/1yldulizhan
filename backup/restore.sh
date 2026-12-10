#!/usr/bin/env bash
# Restores a backup made by backup.sh. Replaces the current database contents.
#
#   docker compose stop app
#   docker compose run --rm --entrypoint restore.sh backup /backups/shop-<stamp>.dump [/backups/uploads-<stamp>.tar.gz] --yes
#   docker compose start app
#
# Refuses while anything else is connected to the database (stop the app first) and without --yes.
set -euo pipefail

: "${PGHOST:=db}" "${PGPORT:=5432}" "${PGDATABASE:=shop}" "${PGUSER:=shop}"
export PGHOST PGPORT PGDATABASE PGUSER

dump="" images="" yes=""
for arg in "$@"; do
    case "$arg" in
        --yes) yes=1 ;;
        *.dump) dump="$arg" ;;
        *.tar.gz) images="$arg" ;;
        *) echo "unknown argument: $arg" >&2; exit 2 ;;
    esac
done
[ -n "$dump" ] || { echo "usage: restore.sh /backups/shop-<stamp>.dump [/backups/uploads-<stamp>.tar.gz] --yes" >&2; exit 2; }
[ -f "$dump" ] || { echo "no such file: $dump" >&2; exit 2; }
pg_restore --list "$dump" > /dev/null || { echo "$dump is not a readable pg_dump archive" >&2; exit 2; }

others=$(psql -XtAc "select count(*) from pg_stat_activity where datname = current_database() and pid <> pg_backend_pid()")
if [ "$others" != "0" ]; then
    echo "$others other connection(s) to $PGDATABASE: stop the app first (docker compose stop app)" >&2
    exit 1
fi
if [ -z "$yes" ]; then
    echo "This replaces everything in database $PGDATABASE on $PGHOST with $dump${images:+ and the images with $images}."
    echo "Run again with --yes to do it."
    exit 1
fi

echo "restoring $dump into $PGDATABASE ..."
# One transaction: if anything fails, the database is left exactly as it was.
pg_restore --clean --if-exists --no-owner --single-transaction --exit-on-error --dbname="$PGDATABASE" "$dump"
echo "database restored: $(psql -XtAc 'select count(*) from orders') orders, $(psql -XtAc 'select count(*) from products') products"

if [ -n "$images" ]; then
    [ -d /uploads ] || { echo "/uploads is not mounted" >&2; exit 1; }
    tar -xzf "$images" -C /uploads
    echo "images restored into /uploads"
fi
