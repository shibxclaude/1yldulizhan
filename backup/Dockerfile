# Database (and local image) backups for docker compose. Same PostgreSQL major version as the db service,
# so pg_dump / pg_restore always match the server.
FROM postgres:19
RUN apt-get update \
 && apt-get install -y --no-install-recommends awscli curl ca-certificates \
 && rm -rf /var/lib/apt/lists/*
COPY backup.sh restore.sh /usr/local/bin/
RUN chmod 755 /usr/local/bin/backup.sh /usr/local/bin/restore.sh
ENTRYPOINT ["backup.sh"]
CMD ["schedule"]
